#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
Restore the printed "God" in the English Qurans in BaseX, in place, without
re-running 03_ingest_quran.py (a full re-ingest would drop the later stamps and
patches the Quran documents carry):
  quran-en-pickthall.xml  Pickthall 1930, from quran_pickthall_1930_corrections.tsv
  quran-en-yusufali.xml   Yusuf Ali 1934, every "Allah" of the feed is his "God"
These are the same steps 03_ingest_quran.py applies on a fresh ingest
(apply_pickthall_1930, apply_yusufali_1934). For each ayah a step changes, this
script fetches the alquran.cloud text, applies the step to get the printed
reading, and in the live document:
  - replaces the verse text when it still equals the alquran.cloud text,
  - leaves it alone when it already equals the printed reading,
  - reports it (and writes nothing) when it is neither.
Re-running is safe. The write is a curl PUT of the whole document (never
RestTemplate). Local BaseX only.

Usage:  python3 scripts/bibles/fix_quran_god.py [--dry-run] [pickthall|yusufali ...]
"""
import copy
import html
import importlib.util
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
BASEX = "http://localhost:8984/rest/religioustext"
AUTH = "admin:admin"

spec = importlib.util.spec_from_file_location("ingest_quran", os.path.join(HERE, "03_ingest_quran.py"))
iq = importlib.util.module_from_spec(spec)
spec.loader.exec_module(iq)


EDITIONS = {
    "pickthall": ("en.pickthall", "quran-en-pickthall.xml", iq.apply_pickthall_1930),
    "yusufali": ("en.yusufali", "quran-en-yusufali.xml", iq.apply_yusufali_1934),
}


def main():
    dry = "--dry-run" in sys.argv
    names = [a for a in sys.argv[1:] if not a.startswith("--")] or list(EDITIONS)
    for name in names:
        print(f"== {name}")
        fix(*EDITIONS[name], dry)


def fix(edition, DOC, apply, dry):
    source = iq.fetch_edition(edition)
    fixed = copy.deepcopy(source)
    apply(fixed)
    before = {(s["number"], a["numberInSurah"]): a["text"] for s in source for a in s["ayahs"]}
    after = {(s["number"], a["numberInSurah"]): a["text"] for s in fixed for a in s["ayahs"]}
    todo = {k: (before[k], after[k]) for k in before if before[k] != after[k]}

    r = subprocess.run(["curl", "-sf", "-u", AUTH, f"{BASEX}/{DOC}"], capture_output=True, text=True)
    if r.returncode != 0 or "<text " not in r.stdout:
        raise SystemExit(f"Could not read {DOC} from BaseX (rc={r.returncode})")
    xml = r.stdout

    changed = already = 0
    problems = []
    out, pos, surah = [], 0, None
    token = re.compile(r'<book [^>]*?\bcode="(\d+)"|(<verse [^>]*?\bnumber="(\d+)"[^>]*>)(.*?)</verse>', re.S)
    for m in token.finditer(xml):
        if m.group(1):
            surah = int(m.group(1))
            continue
        key = (surah, int(m.group(3)))
        if key not in todo:
            continue
        old, new = todo[key]
        live = html.unescape(m.group(4))
        if live == new:
            already += 1
        elif live == old:
            out.append(xml[pos:m.start(4)])
            out.append(html.escape(new, quote=False))
            pos = m.end(4)
            changed += 1
        else:
            problems.append(f"{key[0]}:{key[1]}: live text differs from both readings: {live[:120]}")
    out.append(xml[pos:])
    seen = changed + already + len(problems)

    print(f"{len(todo)} ayat to correct: {changed} to change, {already} already as printed, "
          f"{len(problems)} mismatched, {len(todo) - seen} not found")
    for p in problems:
        print("  " + p)
    if problems or seen != len(todo):
        raise SystemExit("Nothing written.")
    if dry or changed == 0:
        print("Dry run: nothing written." if dry else "Nothing to write.")
        return

    body = "".join(out)
    if not body.lstrip().startswith("<?xml"):
        body = '<?xml version="1.0" encoding="UTF-8"?>\n' + body
    with tempfile.NamedTemporaryFile("w", suffix=".xml", encoding="utf-8", delete=False) as f:
        f.write(body)
        tmp = f.name
    try:
        r = subprocess.run(
            ["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-u", AUTH,
             "-X", "PUT", "-H", "Content-Type: application/xml",
             "--data-binary", f"@{tmp}", f"{BASEX}/{DOC}"],
            capture_output=True, text=True, timeout=180)
    finally:
        os.unlink(tmp)
    print(f"PUT {DOC}: HTTP {r.stdout.strip()}")
    if not r.stdout.strip().startswith("2"):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
