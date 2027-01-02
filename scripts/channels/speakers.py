#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2027 Christa Claw
"""
speakers.py — who is speaking when, from the audio.

YouTube captions carry no speaker labels, so on an answer show (Alpha & Omega
playing an opponent's clip) or a street conversation (Belle Liu, Elijah Johnson)
the extractor summarised whoever was talking as the channel's speaker. Those
formats account for all 47 summaries tombstoned for misattribution. Telling the
model in words did not fix it; neither did asking it whose view it summarised.

02c_diarize_speakers.py splits each video's audio by voice (FluidAudio, the
Apple-silicon build of pyannote Community-1) and keeps only a small timing file
per video here, under transcripts/speakers/<channel>/<video_id>.json. The audio
is deleted straight away.

The HOST of a channel is found without anyone choosing a sample: it is the voice
that recurs across the channel's videos, while opponents, callers and passers-by
change from video to video. (Picking the voice that talks most fails on street
conversations: in the Belle Liu pilot clip the man she answered talked more.)
In the pilot, James White's voice matched across two shows at cosine 0.93,
every other pair at 0.44 or less.

02b then gives the model the host's words and the answered material as two
SEPARATE blocks (inline [HOST]/[OTHER] tags were ignored by the model; separate
blocks fixed all five reversed windows in the pilot, 2027-01-01).
"""
import json
import math
import os
import random
import re

import ledger

SPEAKERS_DIR = os.path.join(ledger.TRANSCRIPTS_DIR, "speakers")
HOST_FILE = "_host.json"

SAME_VOICE = 0.70        # cosine at or above which two embeddings are one voice
HOST_MATCH = 0.60        # a video's speaker closest to the host ref must reach this
MIN_SECONDS = 60         # a voice must speak this long in a video to be a host candidate
CANDIDATES_PER_VIDEO = 3
SAMPLE_VIDEOS = 60       # videos sampled to find the recurring voice
MIN_VIDEOS = 3
LABEL_EVERY = 300        # repeat a voice label every ~N chars of one voice

VOICE_TAG_RE = re.compile(r"\[(HOST|OTHER)\]")


def channel_dir(channel):
    return os.path.join(SPEAKERS_DIR, ledger.shard_name({"source_file": channel + "/x"}))


def path_for(channel, video_id):
    return os.path.join(channel_dir(channel), f"{video_id}.json")


def load(channel, video_id):
    """The stored diarization for a video, or None (missing, or a failed one)."""
    try:
        with open(path_for(channel, video_id), encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, ValueError):
        return None
    return data if data.get("segments") else None


def save(channel, video_id, data):
    os.makedirs(channel_dir(channel), exist_ok=True)
    p = path_for(channel, video_id)
    with open(p + ".tmp", "w", encoding="utf-8") as f:
        json.dump(data, f, separators=(",", ":"))
    os.replace(p + ".tmp", p)


def compact(raw, video_id):
    """FluidAudio's --output JSON -> the small stored form: segments as
    [start, end, speaker] and one embedding plus total seconds per speaker."""
    segs, speakers = [], {}
    for s in raw.get("segments", []):
        a, b, who = float(s["startTimeSeconds"]), float(s["endTimeSeconds"]), s["speakerId"]
        segs.append([round(a, 2), round(b, 2), who])
        sp = speakers.setdefault(who, {"seconds": 0.0, "embedding": None})
        sp["seconds"] = round(sp["seconds"] + (b - a), 1)
        if sp["embedding"] is None and s.get("embedding"):
            sp["embedding"] = [round(x, 5) for x in s["embedding"]]
    return {"video_id": video_id, "duration_s": round(float(raw.get("durationSeconds", 0)), 1),
            "segments": segs, "speakers": speakers, "tool": "fluidaudio offline threshold=0.6"}


def cos(a, b):
    dot = sum(x * y for x, y in zip(a, b))
    na = math.sqrt(sum(x * x for x in a))
    nb = math.sqrt(sum(y * y for y in b))
    return dot / (na * nb) if na and nb else 0.0


def _candidates(data):
    sp = [(k, v) for k, v in data.get("speakers", {}).items()
          if v.get("embedding") and v.get("seconds", 0) >= MIN_SECONDS]
    sp.sort(key=lambda kv: -kv[1]["seconds"])
    return sp[:CANDIDATES_PER_VIDEO]


HOST_SHARE = 0.15        # a voice in at least this share of sampled videos is a host
MAX_HOSTS = 4


def find_hosts(channel):
    """Every host voice of a channel: each voice that recurs across at least
    HOST_SHARE of its diarized videos. A channel can have several (Alpha &
    Omega: James White and his co-hosts); opponents, callers and passers-by
    change from video to video and fall below the bar.

    Returns (hosts, videos) where hosts is a list of
    {"embedding", "videos_matched"}, strongest first (empty when there are too
    few videos or no recurring voice)."""
    d = channel_dir(channel)
    try:
        names = [n for n in os.listdir(d) if n.endswith(".json") and n != HOST_FILE]
    except OSError:
        return [], 0
    videos = []
    for n in names:
        data = load(channel, n[:-5])
        if data:
            c = _candidates(data)
            if c:
                videos.append(c)
    if len(videos) < MIN_VIDEOS:
        return [], len(videos)
    rng = random.Random(0)
    sample = rng.sample(videos, min(SAMPLE_VIDEOS, len(videos)))
    bar = max(2, int(HOST_SHARE * (len(sample) - 1)) + 1)
    cands = []
    for i, vid in enumerate(sample):
        for _, v in vid:
            support = sum(1 for j, other in enumerate(sample) if j != i
                          and any(cos(v["embedding"], o["embedding"]) >= SAME_VOICE for _, o in other))
            cands.append((support, v["seconds"], v["embedding"]))
    cands.sort(key=lambda t: (-t[0], -t[1]))
    seeds = []
    for support, _, emb in cands:
        if support < bar or len(seeds) >= MAX_HOSTS:
            break
        if all(cos(emb, s) < SAME_VOICE for s in seeds):
            seeds.append(emb)
    hosts = []
    for seed in seeds:
        # Average the best match in every video into one steadier reference.
        acc, matched = [0.0] * len(seed), 0
        for vid in videos:
            s, emb = max(((cos(seed, v["embedding"]), v["embedding"]) for _, v in vid),
                         key=lambda t: t[0])
            if s >= SAME_VOICE:
                matched += 1
                n = math.sqrt(sum(x * x for x in emb)) or 1.0
                acc = [a + x / n for a, x in zip(acc, emb)]
        if matched:
            hosts.append({"embedding": [round(a / matched, 5) for a in acc],
                          "videos_matched": matched})
    return hosts, len(videos)


def find_host(channel):
    """The single strongest host voice (kept for callers that want one).
    Returns (embedding, videos_matched, videos) or (None, 0, videos)."""
    hosts, total = find_hosts(channel)
    if not hosts:
        return None, 0, total
    return hosts[0]["embedding"], hosts[0]["videos_matched"], total


def save_host(channel):
    """Recompute and store the channel's host voices. Returns the summary."""
    hosts, total = find_hosts(channel)
    info = {"hosts": hosts, "videos": total}
    os.makedirs(channel_dir(channel), exist_ok=True)
    with open(os.path.join(channel_dir(channel), HOST_FILE), "w", encoding="utf-8") as f:
        json.dump(info, f, separators=(",", ":"))
    return info


_HOST_CACHE = {}


def host_refs(channel):
    """The stored host reference embeddings (a list, possibly empty)."""
    if channel not in _HOST_CACHE:
        try:
            with open(os.path.join(channel_dir(channel), HOST_FILE), encoding="utf-8") as f:
                info = json.load(f)
        except (OSError, ValueError):
            info = {}
        refs = [h["embedding"] for h in info.get("hosts", []) if h.get("embedding")]
        if not refs and info.get("embedding"):      # a file from before co-hosts
            refs = [info["embedding"]]
        _HOST_CACHE[channel] = refs
    return _HOST_CACHE[channel]


def host_speakers(data, refs):
    """The speakerIds in ``data`` that are a host (one per host voice at most),
    as a set; empty when no voice is close to any host."""
    found = set()
    if not data or not refs:
        return found
    for ref in refs:
        best, who = 0.0, None
        for k, v in data.get("speakers", {}).items():
            if v.get("embedding"):
                s = cos(ref, v["embedding"])
                if s > best:
                    best, who = s, k
        if best >= HOST_MATCH:
            found.add(who)
    return found


def _speaker_at(segs, t0, t1):
    best, who = 0.0, None
    for a, b, k in segs:
        if b < t0:
            continue
        if a > t1:
            break
        o = min(t1, b) - max(t0, a)
        if o > best:
            best, who = o, k
    return who


def labelled_cues(cues, data, hosts):
    """Caption cues with [HOST] / [OTHER] put in front wherever the voice changes,
    and again every LABEL_EVERY chars, so any excerpt starts near a label.
    ``hosts`` is the set of the video's host speakerIds (co-hosts are hosts)."""
    segs = sorted(data["segments"])
    out, last, since = [], None, 0
    for i, (start, text) in enumerate(cues):
        end = cues[i + 1][0] if i + 1 < len(cues) else start + 5
        who = _speaker_at(segs, start, end)
        tag = None if who is None else ("HOST" if who in hosts else "OTHER")
        if tag and (tag != last or since > LABEL_EVERY):
            text = f"[{tag}] {text}"
            last, since = tag, 0
        since += len(text)
        out.append((start, text))
    return out


def split_text(text):
    """A labelled excerpt -> (host_text, other_text). Text before the first
    label counts as the host's, the usual case for the opening of a window."""
    host, other, cur = [], [], "HOST"
    for part in VOICE_TAG_RE.split(text):
        if part in ("HOST", "OTHER"):
            cur = part
        elif part.strip():
            (other if cur == "OTHER" else host).append(part.strip())
    return " … ".join(host), " … ".join(other)
