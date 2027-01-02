#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
yt-dlp transcript downloader for Religious Texts Platform.
Reads channel config from channels.properties and downloads transcripts
for /videos, /streams, and/or /shorts per channel.

Usage:
    python3 scripts/channels/01_fetch_transcripts.py                    # process all channels
    python3 scripts/channels/01_fetch_transcripts.py --channel shamsi   # process one channel by key
    python3 scripts/channels/01_fetch_transcripts.py --dry-run          # show what would run
    python3 scripts/channels/01_fetch_transcripts.py --info-only        # backfill .info.json (no VTTs)
"""

import argparse
import configparser
import datetime
import json
import os
import re
import subprocess
import sys
from pathlib import Path

SCRIPT_DIR      = Path(__file__).resolve().parents[2]
CHANNELS_FILE   = SCRIPT_DIR / "channels.properties"
TRANSCRIPTS_DIR = SCRIPT_DIR / "transcripts"
ARCHIVE_FILE    = TRANSCRIPTS_DIR / "downloaded.txt"
SKIP_FILE       = TRANSCRIPTS_DIR / "unavailable.txt"

# YouTube IDs are 11 chars; in our filenames they sit in a [..] token before the
# extension, e.g. "20230924_Lesson 13 ... [UtUVJSv65Dk].en.vtt".
VIDEO_ID_RE     = re.compile(r"\[([A-Za-z0-9_-]{11})\]")

# A failed download NEVER enters the download-archive, so a members-only video
# (which fails after ~5 metadata calls x a 2s sleep each) is re-attempted on
# EVERY run — the dominant recurring cost. We learn such ids into SKIP_FILE and
# subtract them from new_ids. Only PERMANENT reasons are recorded; transient
# failures (429 throttling, bot-check) must stay retryable and are NOT matched.
YT_ERROR_RE       = re.compile(r"ERROR:\s*\[youtube\]\s*([A-Za-z0-9_-]{11}):\s*(.*)")
PERMANENT_REASONS = (
    "members",                                  # "...available to this channel's members..."
    "join this youtube channel",
    "private video",
    "video has been removed",
    "video is no longer available",
    "video is unavailable",
    "account associated with this video has been terminated",
    "confirm your age",      # age-gated: needs a signed-in cookie we deliberately don't pass
                             # (77 such ids were retried every night until 2026-12-15).
                             # Retry with --retry-unavailable if cookies are ever added.
)

DEFAULT_TYPES = ["videos", "streams"]

# The yt-dlp to run. A current one matters: an outdated yt-dlp gets refused by
# YouTube far more ("Sign in to confirm you're not a bot", 403 on media). A
# system-wide copy may belong to another account and need sudo to upgrade, so a
# current copy with its challenge solver lives in the tools folder beside the
# repo ($COMMONROOT_TOOLS, default ../tools; COMMANDS.md); $YTDLP overrides both.
_TOOLS_DIR = Path(os.environ.get("COMMONROOT_TOOLS", SCRIPT_DIR.parent / "tools"))
_TOOLS_YTDLP = str(_TOOLS_DIR / "ytdlp-venv" / "bin" / "yt-dlp")
YTDLP = os.environ.get("YTDLP") or (_TOOLS_YTDLP if os.access(_TOOLS_YTDLP, os.X_OK) else "yt-dlp")

# New videos fetched per channel tab per run, newest first. A new channel's whole
# back-catalogue in one burst is what gets this address refused by YouTube
# (CC London, 2027-01-01); the rest follows on later nights.
MAX_NEW_PER_TAB = int(os.environ.get("FETCH_MAX_NEW", "30"))

# YouTube pushing back on this address. Once it starts, every request after it
# fails too, so the run stops instead of asking for each remaining video (which
# only deepens the block). Not worked around with a signed-in browser's cookies.
BLOCKED_RE = re.compile(r"confirm you.re not a bot|HTTP Error 429|Too Many Requests", re.I)

# Cool-down after a push-back: no fetch asks YouTube again for COOLDOWN_HOURS,
# whether started by hand or by the nightly job, because every attempt while
# the block holds tends to extend it. The audio labelling (02c) writes its own
# marker from the same address; each honours the other's.
PUSHBACK_FILE       = TRANSCRIPTS_DIR / ".youtube_pushback"
AUDIO_PUSHBACK_FILE = TRANSCRIPTS_DIR / "speakers" / ".youtube_pushback"
COOLDOWN_HOURS      = float(os.environ.get("FETCH_COOLDOWN_HOURS", "24"))


def cooling_down():
    """(True, message) while a YouTube push-back from this address, by this
    fetcher or by the audio labelling, is less than COOLDOWN_HOURS old."""
    latest = None
    for f in (PUSHBACK_FILE, AUDIO_PUSHBACK_FILE):
        try:
            with open(f, encoding="utf-8") as fh:
                at = datetime.datetime.fromisoformat(json.load(fh)["at"])
        except (OSError, ValueError, KeyError):
            continue
        latest = at if latest is None or at > latest else latest
    if latest is None:
        return False, ""
    until = latest + datetime.timedelta(hours=COOLDOWN_HOURS)
    if datetime.datetime.now() < until:
        return True, (f"YouTube refused this address at {latest:%Y-%m-%d %H:%M}; "
                      f"not asking again before {until:%Y-%m-%d %H:%M}")
    return False, ""


def record_pushback(url):
    with open(PUSHBACK_FILE, "w", encoding="utf-8") as fh:
        json.dump({"at": datetime.datetime.now().isoformat(timespec="seconds"),
                   "where": url}, fh)

YTDLP_BASE = [
    YTDLP,
    "--write-auto-sub",
    "--skip-download",
    "--sub-lang", "en",
    "--write-info-json",
    # 4 s between requests and subtitles, 3-10 s between videos: the pacing of
    # June 2026, halved on 2026-06-14 and restored 2027-01-02 when YouTube began
    # refusing this address after a couple of videos.
    "--sleep-requests", "4",
    "--sleep-subtitles", "4",
    "--min-sleep-interval", "3",
    "--max-sleep-interval", "10",
    "--ignore-errors",
    "--no-warnings",
    "--download-archive", str(ARCHIVE_FILE),
]

YTDLP_INFO_ONLY = [
    YTDLP,
    "--skip-download",
    "--no-write-subs",
    "--write-info-json",
    "--sleep-requests", "4",
    "--min-sleep-interval", "3",
    "--max-sleep-interval", "10",
    "--ignore-errors",
    "--no-warnings",
    # No --download-archive so it processes all entries regardless
]


def handled_ids():
    """The set of YouTube ids we've already handled, derived from the [videoid]
    token in filenames on disk (.info.json written for every processed video,
    .vtt for each with subtitles). YouTube ids are globally unique and videos are
    immutable, so a handled id never needs touching again."""
    # A video counts as handled when it has subtitles on disk, or an .info.json
    # that says it HAS no English captions. An .info.json without subtitles whose
    # video does have English captions is a subtitle download that failed midway
    # (YouTube refused it after the metadata was saved; all 9 such CC London
    # videos on 2027-01-01) and is retried, not treated as done forever.
    vtt_ids, info_files = set(), {}
    for f in TRANSCRIPTS_DIR.rglob("*.vtt"):
        matches = VIDEO_ID_RE.findall(f.name)
        if matches:
            vtt_ids.add(matches[-1])      # the id token is the last [..] in the name
    for f in TRANSCRIPTS_DIR.rglob("*.info.json"):
        matches = VIDEO_ID_RE.findall(f.name)
        if matches:
            info_files[matches[-1]] = f
    ids = set(vtt_ids)
    for vid, f in info_files.items():
        if vid not in vtt_ids and not has_english_captions(f):
            ids.add(vid)
    return ids


def has_english_captions(info_path):
    """Whether a saved .info.json lists English subtitles or auto-captions."""
    try:
        with open(info_path, encoding="utf-8") as fh:
            info = json.load(fh)
    except (OSError, ValueError):
        return False          # unreadable: keep treating it as handled
    langs = list((info.get("automatic_captions") or {})) + list((info.get("subtitles") or {}))
    return any(k == "en" or k.startswith("en-") for k in langs)


def write_archive(ids):
    """Persist the handled-set in yt-dlp's download-archive format, as a BACKSTOP:
    even if the flat-playlist diff below lets one through, the archive still stops
    a re-download."""
    ARCHIVE_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(ARCHIVE_FILE, "w") as fh:
        for vid in sorted(ids):
            fh.write(f"youtube {vid}\n")
    print(f"Archive: {len(ids)} already-handled videos recorded in {ARCHIVE_FILE.name}\n")


def load_skip():
    """Ids we've learned are permanently un-fetchable (members-only, private,
    removed). Format: one id per line, optional '  # reason' trailer."""
    ids = set()
    if SKIP_FILE.exists():
        for line in SKIP_FILE.read_text().splitlines():
            line = line.strip()
            if line and not line.startswith("#"):
                ids.add(line.split()[0])
    return ids


def append_skip(entries):
    """entries: list of (id, reason). Append the not-yet-recorded ones."""
    if not entries:
        return
    SKIP_FILE.parent.mkdir(parents=True, exist_ok=True)
    existing = load_skip()
    added = 0
    with open(SKIP_FILE, "a") as fh:
        for vid, reason in entries:
            if vid not in existing:
                fh.write(f"{vid}  # {reason[:80]}\n")
                existing.add(vid)
                added += 1
    if added:
        print(f"  🚫  learned {added} permanently-unavailable id(s) "
              f"→ won't retry (see {SKIP_FILE.name})")


def run_capturing(cmd):
    """Run yt-dlp, stream its output live (progress still shows), and collect any
    (id, reason) that failed for a PERMANENT reason so callers can skip-list them.
    Stops yt-dlp at the first sign of YouTube pushing back (BLOCKED_RE).
    Returns (returncode, [(id, reason), ...], blocked)."""
    permanent, blocked = [], False
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, bufsize=1)
    for line in proc.stdout:
        sys.stdout.write(line)
        if BLOCKED_RE.search(line):
            blocked = True
            proc.terminate()
            break
        m = YT_ERROR_RE.search(line)
        if m:
            vid, reason = m.group(1), m.group(2).strip()
            if any(p in reason.lower() for p in PERMANENT_REASONS):
                permanent.append((vid, reason))
    proc.wait()
    return proc.returncode, permanent, blocked


def channel_video_ids(url):
    """FAST enumeration of a channel/tab's video ids via --flat-playlist: ids
    only, no per-video metadata extraction and no throttle sleeps. This is the
    cheap listing pass — a few playlist-page requests instead of one metadata
    fetch per video — so a 4k-video channel lists in seconds. Returns [] on a
    listing error (safe: the run simply fetches nothing and retries next time,
    rather than mass re-downloading)."""
    cmd = [YTDLP, "--flat-playlist", "--print", "id",
           "--no-warnings", "--ignore-errors", url]
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0 and not res.stdout.strip():
        print(f"     (flat listing failed for {url} — skipping this pass)")
        return []
    return [ln.strip() for ln in res.stdout.splitlines() if ln.strip()]


def load_channels():
    config = configparser.ConfigParser()
    config.read(CHANNELS_FILE)

    if "channels" not in config:
        print(f"ERROR: No [channels] section in {CHANNELS_FILE}")
        sys.exit(1)

    channels = {}
    for key, value in config["channels"].items():
        if "." in key:
            continue
        base_url   = value.strip().rstrip("/")
        types_key  = f"{key}.types"
        folder_key = f"{key}.folder"

        types = DEFAULT_TYPES
        if types_key in config["channels"]:
            types = [t.strip() for t in config["channels"][types_key].split(",")]

        folder = config["channels"].get(folder_key, None)

        channels[key] = {"url": base_url, "types": types, "folder": folder}

    return channels


def fetch(channel_key, base_url, content_type, folder=None, dry_run=False,
          info_only=False, handled=None, skip=None):
    """Returns True when YouTube pushed back and the whole run should stop."""
    """Fetch transcripts for a channel + content type.

    Fast path: flat-list the tab's ids, drop everything already in `handled`, and
    run the expensive subtitle download ONLY for the new ids (fed as a batch of
    watch URLs). Known videos are bypassed completely — no per-video yt-dlp work,
    no throttle sleeps — which is the whole speed win over letting yt-dlp re-walk
    the channel each run.
    """
    url = f"{base_url}/{content_type}"

    if folder:
        output_template = str(
            TRANSCRIPTS_DIR / folder / content_type /
            "%(upload_date)s_%(title)s [%(id)s].%(ext)s"
        )
    else:
        output_template = str(
            TRANSCRIPTS_DIR / "%(channel)s" / content_type /
            "%(upload_date)s_%(title)s [%(id)s].%(ext)s"
        )

    # info-only intentionally reprocesses everything (no archive, no diff).
    if info_only:
        cmd = YTDLP_INFO_ONLY + ["--output", output_template, url]
        print(f"  ▶  {url} (info only)")
        if dry_run:
            print(f"     DRY RUN: {' '.join(cmd)}")
            return
        result = subprocess.run(cmd)
        print(f"  {'✅  Done' if result.returncode == 0 else f'❌  Failed (exit {result.returncode})'}: {url}")
        return

    handled = handled or set()
    skip = skip or set()
    listed = channel_video_ids(url)
    new_ids = [v for v in listed if v not in handled and v not in skip]
    skipped = sum(1 for v in listed if v in skip)
    later = max(0, len(new_ids) - MAX_NEW_PER_TAB)
    new_ids = new_ids[:MAX_NEW_PER_TAB]
    print(f"  ▶  {url}: {len(listed)} listed, {len(new_ids) + later} new"
          + (f", {skipped} skip-listed (unavailable)" if skipped else "")
          + (f"; fetching the newest {len(new_ids)}, {later} left for later runs" if later else ""))

    if dry_run:
        if new_ids:
            preview = ", ".join(new_ids[:5]) + (" …" if len(new_ids) > 5 else "")
            print(f"     DRY RUN: would fetch {len(new_ids)} new video(s): {preview}")
        return
    if not new_ids:
        print("  ⏭  nothing new — bypassed")
        return

    # Only the new ids get the expensive path — as explicit watch URLs via a batch
    # file, so yt-dlp never touches the already-handled back-catalogue.
    import tempfile
    tf = tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False)
    try:
        for v in new_ids:
            tf.write(f"https://www.youtube.com/watch?v={v}\n")
        tf.close()
        cmd = YTDLP_BASE + ["--output", output_template, "-a", tf.name]
        returncode, permanent, blocked = run_capturing(cmd)
        if blocked:
            record_pushback(url)
        # Record permanently-unavailable ids so future runs never re-attempt them.
        append_skip(permanent)
        skip.update(vid for vid, _ in permanent)
        if returncode == 0:
            print(f"  ✅  Done: {len(new_ids)} new from {url}")
        else:
            # A members-only/private id in the batch makes yt-dlp exit non-zero
            # even though the good videos downloaded — not a real failure if every
            # error was permanent and now skip-listed.
            note = " (all errors were permanent → skip-listed)" if permanent else ""
            print(f"  ❌  yt-dlp exit {returncode}: {url}{note}")
        return blocked
    finally:
        os.unlink(tf.name)


def main():
    parser = argparse.ArgumentParser(description="Fetch YouTube transcripts for Religious Texts Platform")
    parser.add_argument("--channel", help="Process only this channel key")
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--types", help="Override content types (comma-separated)")
    parser.add_argument("--info-only", action="store_true",
                        help="Fetch only .info.json files — use to backfill video URLs")
    parser.add_argument("--ignore-cooldown", action="store_true",
                        help="fetch even though YouTube refused this address less than "
                             "FETCH_COOLDOWN_HOURS ago (see .youtube_pushback)")
    parser.add_argument("--retry-unavailable", action="store_true",
                        help="Ignore the learned skip-list for this run (e.g. after "
                             "gaining channel membership) so those ids are re-attempted")
    args = parser.parse_args()

    cooling, why = cooling_down()
    if cooling and not args.dry_run and not args.ignore_cooldown:
        print(f"Skipped: {why}. (--ignore-cooldown, or delete {PUSHBACK_FILE.name}, to override)")
        return

    channels = load_channels()

    if args.channel:
        if args.channel not in channels:
            print(f"ERROR: Channel '{args.channel}' not found in {CHANNELS_FILE}")
            print(f"Available: {', '.join(channels.keys())}")
            sys.exit(1)
        channels = {args.channel: channels[args.channel]}

    if args.types:
        override_types = [t.strip() for t in args.types.split(",")]
        for ch in channels.values():
            ch["types"] = override_types

    # The handled-set (from filenames on disk) drives the fast bypass. Compute it
    # once for the whole run; also persist it as the yt-dlp archive backstop
    # (except for --info-only, which reprocesses everything).
    handled = set() if args.info_only else handled_ids()
    if not args.dry_run and not args.info_only:
        write_archive(handled)
    elif not args.info_only:
        print(f"{len(handled)} already-handled videos on disk (bypass set)\n")

    # Learned skip-list of permanently-unavailable ids (members-only, private,
    # removed). --retry-unavailable ignores it for this run; --info-only doesn't
    # download subtitles so it's irrelevant there.
    skip = set()
    if not args.info_only and not args.retry_unavailable:
        skip = load_skip()
        if skip:
            print(f"Skip-list: {len(skip)} permanently-unavailable videos will be "
                  f"bypassed (from {SKIP_FILE.name})\n")
    elif args.retry_unavailable:
        print("--retry-unavailable: ignoring skip-list this run\n")

    print(f"Processing {len(channels)} channel(s)...\n")

    for key, cfg in channels.items():
        print(f"[{key}] {cfg['url']} → {cfg['types']}"
              + (f" (folder: {cfg['folder']})" if cfg['folder'] else ""))
        for content_type in cfg["types"]:
            if fetch(key, cfg["url"], content_type,
                     folder=cfg["folder"],
                     dry_run=args.dry_run,
                     info_only=args.info_only,
                     handled=handled,
                     skip=skip):
                print("\n  ⛔  YouTube is refusing this address ('confirm you're not a bot' / 429). "
                      "Stopping the run; the remaining videos are fetched on a later run.")
                print("Done (stopped early).")
                return
        print()

    print("Done.")


if __name__ == "__main__":
    main()
