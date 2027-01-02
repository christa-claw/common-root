#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2027 Christa Claw
"""
02c_diarize_speakers.py — split videos' audio by voice, for the extractors.

For each video of an answer or dialogue channel (`key.style = response` or
`dialogue` in channels.properties, or the channels named with --channels):
download the audio track, split it by voice with FluidAudio, keep the timing
file under transcripts/speakers/<channel>/<video_id>.json, delete the audio.
Then find each channel's host voice (speakers.py). 02b uses both to give the
model the host's words and the answered material as separate blocks.

About 280x real time on an M4: an hour of audio diarizes in ~15 s; the
download is the slow part. Needs no Ollama, so it can run in the day; it stops
at --until (default 21:30) so it is out of the way of the 22:00 nightly job,
which also talks to YouTube.

Tools (outside the repo, in $COMMONROOT_TOOLS, default the "tools" folder beside
the repo; see COMMANDS.md):
  FLUIDAUDIO_CLI  default <tools>/bin/fluidaudiocli
  YTDLP           default <tools>/ytdlp-venv/bin/yt-dlp
                  (a current yt-dlp with its challenge solver; an older system
                  copy gets its media downloads refused by YouTube)

Usage:
  python3 02c_diarize_speakers.py --dry-run                 # what would be done
  python3 02c_diarize_speakers.py --limit 5
  python3 02c_diarize_speakers.py --channels "Belle Liu"
  python3 02c_diarize_speakers.py --hosts-only              # recompute host voices
"""
import argparse
import datetime
import glob
import importlib
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
ea = importlib.import_module("02_extract_arguments")
import ledger
import speakers

TOOLS = os.environ.get("COMMONROOT_TOOLS",
                       os.path.join(os.path.dirname(os.path.dirname(ledger.TRANSCRIPTS_DIR)), "tools"))
FLUIDAUDIO = os.environ.get("FLUIDAUDIO_CLI", os.path.join(TOOLS, "bin", "fluidaudiocli"))
YTDLP = os.environ.get("YTDLP", os.path.join(TOOLS, "ytdlp-venv", "bin", "yt-dlp"))
VIDEO_ID_RE = re.compile(r"\[([A-Za-z0-9_-]{11})\]")
VOICE_STYLES = ("response", "dialogue")
# yt-dlp messages that mean the video itself is gone; anything else (403, 429,
# network) is treated as YouTube pushing back and stops the whole run.
PERMANENT = ("private video", "video unavailable", "has been removed", "members-only",
             "this video is not available", "account associated with this video has been terminated")

# When YouTube pushes back (a 403/429 or its "confirm you're not a bot" check),
# the run stops and no run asks again for COOLDOWN_DAYS: repeated requests from
# this machine would only make it worse, and the nightly transcript fetch comes
# from the same address. Getting past the check with a signed-in browser's
# cookies is deliberately NOT done.
COOLDOWN_FILE = os.path.join(speakers.SPEAKERS_DIR, ".youtube_pushback")
# The transcript fetcher's marker: a refusal there is the same address too.
FETCH_PUSHBACK_FILE = os.path.join(ledger.TRANSCRIPTS_DIR, ".youtube_pushback")
COOLDOWN_DAYS = 3

_STOP = False


def cooling_down():
    """(True, message) while a YouTube push-back, from this labelling or from
    the transcript fetcher, is less than COOLDOWN_DAYS old."""
    latest = None
    for p in (COOLDOWN_FILE, FETCH_PUSHBACK_FILE):
        try:
            with open(p, encoding="utf-8") as f:
                since = datetime.datetime.fromisoformat(json.load(f)["at"])
        except (OSError, ValueError, KeyError):
            continue
        latest = since if latest is None or since > latest else latest
    if latest is None:
        return False, ""
    until = latest + datetime.timedelta(days=COOLDOWN_DAYS)
    if datetime.datetime.now() < until:
        return True, f"YouTube pushed back at {latest:%Y-%m-%d %H:%M}; not asking again before {until:%Y-%m-%d %H:%M}"
    return False, ""


def record_pushback(reason):
    os.makedirs(speakers.SPEAKERS_DIR, exist_ok=True)
    with open(COOLDOWN_FILE, "w", encoding="utf-8") as f:
        json.dump({"at": datetime.datetime.now().isoformat(timespec="seconds"), "reason": reason}, f)


def _request_stop(signum, frame):
    global _STOP
    _STOP = True
    print("\nStop requested — finishing the current video.", flush=True)


def voice_channels():
    return sorted(c for c, s in ea.CHANNEL_STYLE.items() if s.strip().lower() in VOICE_STYLES)


def videos_of(channel):
    """(video_id, vtt path) for a channel, newest first, one per id."""
    cdir = os.path.join(ledger.TRANSCRIPTS_DIR, channel)
    seen, out = set(), []
    for v in sorted(glob.glob(os.path.join(cdir, "**", "*.vtt"), recursive=True), reverse=True):
        m = VIDEO_ID_RE.search(os.path.basename(v))
        if m and m.group(1) not in seen:
            seen.add(m.group(1))
            out.append((m.group(1), v))
    return out


def past(until):
    if not until:
        return False
    hh, mm = (int(x) for x in until.split(":"))
    now = datetime.datetime.now()
    return (now.hour, now.minute) >= (hh, mm)


def diarize(video_id, tmp):
    """Download + diarize one video. Returns (data, None), (None, 'permanent:…')
    or (None, 'transient:…')."""
    wav = os.path.join(tmp, f"{video_id}.wav")
    out = os.path.join(tmp, f"{video_id}.json")
    dl = subprocess.run(
        [YTDLP, "-q", "--no-warnings", "--no-progress", "-f", "bestaudio", "-x",
         "--audio-format", "wav", "--postprocessor-args", "ffmpeg:-ac 1 -ar 16000",
         "-o", os.path.join(tmp, "%(id)s.%(ext)s"),
         f"https://www.youtube.com/watch?v={video_id}"],
        capture_output=True, text=True, timeout=1800)
    if dl.returncode != 0 or not os.path.exists(wav):
        msg = (dl.stderr or dl.stdout or "download failed").strip().splitlines()[-1:]
        msg = msg[0] if msg else "download failed"
        kind = "permanent" if any(p in msg.lower() for p in PERMANENT) else "transient"
        return None, f"{kind}: {msg[:200]}"
    try:
        run = subprocess.run([FLUIDAUDIO, "process", wav, "--mode", "offline",
                              "--threshold", "0.6", "--output", out],
                             capture_output=True, text=True, timeout=3600)
        if run.returncode != 0 or not os.path.exists(out):
            return None, f"permanent: diarization failed: {(run.stderr or '')[-200:]}"
        with open(out, encoding="utf-8") as f:
            return speakers.compact(json.load(f), video_id), None
    finally:
        for p in (wav, out):
            if os.path.exists(p):
                os.remove(p)


def main():
    ap = argparse.ArgumentParser(description="Split videos' audio by voice.")
    ap.add_argument("--channels", help="comma-separated channel folders (default: response/dialogue channels)")
    ap.add_argument("--limit", type=int, default=0, help="stop after N videos diarized")
    ap.add_argument("--until", default="21:30", help="stop at this local time (HH:MM; '' for none)")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--hosts-only", action="store_true", help="only recompute host voices")
    args = ap.parse_args()
    signal.signal(signal.SIGTERM, _request_stop)
    signal.signal(signal.SIGINT, _request_stop)

    channels = ([c.strip() for c in args.channels.split(",")] if args.channels else voice_channels())
    if not channels:
        sys.exit("No channels: set key.style = response or dialogue, or pass --channels.")
    for tool in (FLUIDAUDIO, YTDLP):
        if not args.hosts_only and not os.access(tool, os.X_OK):
            sys.exit(f"Missing tool: {tool} (see COMMANDS.md, speaker labels)")

    done_n, stop_reason = 0, None
    cooling, why = cooling_down()
    if cooling and not args.hosts_only and not args.dry_run:
        print(f"Skipped: {why} (delete {COOLDOWN_FILE} to override).")
        return
    tmp = tempfile.mkdtemp(prefix="diarize-")
    try:
        for channel in channels:
            if args.hosts_only or stop_reason:
                break
            todo = [(v, p) for v, p in videos_of(channel)
                    if not os.path.exists(speakers.path_for(channel, v))]
            print(f"\n{channel}: {len(todo)} to diarize", flush=True)
            if args.dry_run:
                continue
            for vid, _ in todo:
                if _STOP or past(args.until) or (args.limit and done_n >= args.limit):
                    stop_reason = "stop requested" if _STOP else (
                        f"--until {args.until}" if past(args.until) else f"--limit {args.limit}")
                    break
                data, err = diarize(vid, tmp)
                if err and err.startswith("transient"):
                    stop_reason = f"YouTube pushed back on {vid}: {err}"
                    record_pushback(stop_reason)
                    break
                if err:
                    speakers.save(channel, vid, {"video_id": vid, "error": err, "segments": []})
                    print(f"  {vid}  skipped — {err}", flush=True)
                    continue
                speakers.save(channel, vid, data)
                done_n += 1
                print(f"  {vid}  {data['duration_s'] / 60:5.1f} min  {len(data['speakers'])} voices",
                      flush=True)
    finally:
        shutil.rmtree(tmp, ignore_errors=True)

    if not args.dry_run:
        for channel in channels:
            info = speakers.save_host(channel)
            state = (f"{len(info['hosts'])} host voice(s), in "
                     + ", ".join(f"{h['videos_matched']}" for h in info["hosts"])
                     + f" of {info['videos']} videos"
                     if info["hosts"] else f"no recurring host voice yet ({info['videos']} videos)")
            print(f"{channel}: {state}")
    print(f"\nDiarized {done_n} videos." + (f" Stopped: {stop_reason}." if stop_reason else ""))


if __name__ == "__main__":
    main()
