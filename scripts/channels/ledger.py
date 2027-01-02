#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
ledger.py — read and write the argument ledger, one file per channel.

Why it is split
---------------
The ledger used to be a single file, transcripts/arguments.json. On 2026-12-25
it reached 100.26 MB and GitHub refused the push (hard limit 100 MB per file),
which blocked every later push of main. It now lives in transcripts/arguments/,
one JSON array per transcript folder (the first component of source_file), so
no single file comes near the limit and a nightly commit only touches the
channels that changed.

The rest of the pipeline still sees ONE flat list: load() concatenates the
shards, save() splits the list back out. Entry order is kept within a channel;
across channels the order is by shard file name.

A path ending in ".json" still means a single flat file, so pilot runs
(02b --output, stamp_argument_ids --file) and old backups keep working.

    import ledger
    ledger.claim("my_script")        # a script that WRITES: claim before loading
    entries = ledger.load()          # transcripts/arguments/*.json, flattened
    ledger.save(entries)             # writes only the shards whose content changed

One writer at a time
--------------------
Every writer loads the whole ledger, works, and saves its whole copy back. Two
at once lose entries: on 2027-01-01 a first-pass extractor started at 17:25,
while 02b --revoice was running, saved its older copy at 17:53 and wiped 73
re-voiced Alpha & Omega cards. So a writer calls claim() BEFORE it loads; a
second writer is refused with the name, pid and start time of the one holding
it. The claim is an flock, which the OS drops when the process ends, so a crash
or kill never leaves a stale lock. Read-only tools and dry runs do not claim.
"""
import datetime
import fcntl
import json
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TRANSCRIPTS_DIR = os.path.join(REPO, "transcripts")
LEDGER_DIR = os.path.join(TRANSCRIPTS_DIR, "arguments")
LEGACY_FILE = os.path.join(TRANSCRIPTS_DIR, "arguments.json")

# Entries whose source_file has no folder part (none today) land here.
FALLBACK_SHARD = "_unsorted"

# Outside transcripts/arguments/ on purpose: the nightly job reads "anything
# changed in transcripts/arguments" as new content to commit.
LOCK_FILE = os.path.join(TRANSCRIPTS_DIR, ".ledger.lock")
_claim = None


def holder():
    """Who holds the ledger right now ("02b … (pid N) since HH:MM"), or None."""
    try:
        f = open(LOCK_FILE, "a+")
    except OSError:
        return None
    try:
        fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        f.seek(0)
        who = f.read().strip() or "another writer"
        f.close()
        return who
    fcntl.flock(f, fcntl.LOCK_UN)
    f.close()
    return None


def claim(who=None, path=None):
    """Claim the ledger for this process, or exit (status 75) naming the holder.

    Call it BEFORE load() in any script that will save(). Held until the process
    ends. A pilot writing to a single .json file (``path``) does not touch the
    live ledger and claims nothing."""
    global _claim
    if _claim is not None or (path and _is_single_file(path)):
        return
    os.makedirs(TRANSCRIPTS_DIR, exist_ok=True)
    f = open(LOCK_FILE, "a+")
    try:
        fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        f.seek(0)
        held = f.read().strip() or "another writer"
        f.close()
        sys.stderr.write(f"Ledger is claimed by {held}. Nothing was changed; "
                         f"run this again when that has finished.\n")
        sys.exit(75)   # EX_TEMPFAIL: try again later
    name = who or " ".join([os.path.basename(sys.argv[0])] + sys.argv[1:])[:120]
    f.seek(0)
    f.truncate()
    f.write(f"{name} (pid {os.getpid()}) since "
            f"{datetime.datetime.now():%Y-%m-%d %H:%M}\n")
    f.flush()
    _claim = f


def is_channel_dir(name):
    """False for folders under transcripts/ that are NOT a channel's transcripts.

    Every extractor walks os.listdir(transcripts/) and treats each folder as a
    channel, so the ledger's own folder (and its backups) must be skipped.
    """
    return not (name.startswith(".") or name == "__pycache__"
                or name == "arguments" or name.startswith("arguments.bak"))


def shard_name(entry):
    """Shard file stem for an entry: slug of its transcript folder.

    The folder (first component of source_file) rather than the "channel"
    field, because skip and sentinel entries carry no channel at all.
    """
    src = entry.get("source_file") or ""
    folder = src.split("/", 1)[0] if "/" in src else (entry.get("channel") or "")
    slug = re.sub(r"[^a-z0-9]+", "-", folder.lower()).strip("-")
    return slug or FALLBACK_SHARD


def default_path():
    """The live ledger: the shard directory, or the legacy file if not yet split."""
    if os.path.isdir(LEDGER_DIR):
        return LEDGER_DIR
    if os.path.isfile(LEGACY_FILE):
        return LEGACY_FILE
    return LEDGER_DIR


def exists(path=None):
    path = path or default_path()
    if os.path.isdir(path):
        return any(n.endswith(".json") for n in os.listdir(path))
    return os.path.isfile(path)


def _is_single_file(path):
    return path.endswith(".json") and not os.path.isdir(path)


def shard_files(path=None):
    """Sorted shard paths in a ledger directory."""
    path = path or default_path()
    return [os.path.join(path, n) for n in sorted(os.listdir(path))
            if n.endswith(".json") and not n.startswith(".")]


def load(path=None):
    """Return the whole ledger as one list ([] if there is none)."""
    path = path or default_path()
    if _is_single_file(path):
        if not os.path.exists(path):
            return []
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    if not os.path.isdir(path):
        return []
    entries = []
    for p in shard_files(path):
        with open(p, encoding="utf-8") as f:
            entries.extend(json.load(f))
    return entries


def _dumps(entries):
    return json.dumps(entries, ensure_ascii=False, indent=1) + "\n"


def _write_atomic(path, text):
    tmp = path + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(text)
    os.replace(tmp, path)


def save(entries, path=None):
    """Write the ledger. Returns the list of files written or removed.

    Directory: one file per shard, each replaced atomically and only when its
    content changed; shards that no longer hold any entry are removed (e.g.
    after drop_channel.py). A kill between two shard writes leaves every shard
    internally consistent — each holds a disjoint set of entries.
    """
    path = path or LEDGER_DIR
    if _is_single_file(path):
        _write_atomic(path, _dumps(entries))
        return [path]

    os.makedirs(path, exist_ok=True)
    groups = {}
    for e in entries:
        groups.setdefault(shard_name(e), []).append(e)

    touched = []
    for name, group in groups.items():
        p = os.path.join(path, name + ".json")
        text = _dumps(group)
        if os.path.exists(p):
            with open(p, encoding="utf-8") as f:
                if f.read() == text:
                    continue
        _write_atomic(p, text)
        touched.append(p)

    for p in shard_files(path):
        if os.path.basename(p)[:-len(".json")] not in groups:
            os.remove(p)
            touched.append(p)
    return touched


def backup(dest_dir, path=None):
    """Copy the live ledger's files into dest_dir (created). Returns dest_dir."""
    import shutil
    path = path or default_path()
    os.makedirs(dest_dir, exist_ok=True)
    if _is_single_file(path):
        shutil.copy2(path, dest_dir)
    else:
        for p in shard_files(path):
            shutil.copy2(p, dest_dir)
    return dest_dir


if __name__ == "__main__":
    # python3 scripts/channels/ledger.py            -> summary of the live ledger
    # python3 scripts/channels/ledger.py --split    -> convert arguments.json into shards
    import sys
    if "--split" in sys.argv:
        if not os.path.isfile(LEGACY_FILE):
            sys.exit(f"no {LEGACY_FILE} to split")
        data = load(LEGACY_FILE)
        save(data, LEDGER_DIR)
        back = load(LEDGER_DIR)
        key = lambda e: json.dumps(e, sort_keys=True, ensure_ascii=False)
        if sorted(map(key, data)) != sorted(map(key, back)):
            sys.exit("MISMATCH: shards do not hold the same entries; arguments.json kept")
        os.remove(LEGACY_FILE)
        print(f"split {len(data)} entries into {len(shard_files(LEDGER_DIR))} shards; "
              f"removed {LEGACY_FILE}")
    else:
        p = default_path()
        d = load(p)
        print(f"{p}: {len(d)} entries, {sum(1 for e in d if e.get('useful'))} useful")
        if os.path.isdir(p):
            big = max(shard_files(p), key=os.path.getsize)
            print(f"largest shard: {os.path.basename(big)} "
                  f"({os.path.getsize(big) / 1e6:.1f} MB)")
