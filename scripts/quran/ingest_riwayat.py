#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
# -*- coding: utf-8 -*-
"""Ingest the King Fahd Complex's eight riwayat into BaseX, one document each.

Source: the Complex's Uthmanic Script zips in sources/qiraat/ (a .doc text and an
.otf font each). Their use is governed by docs/kfgqpc-notice-2026-12-08.md: the
text goes in UNALTERED (no normalising, no mark substitution), each document is
named as the Complex's edition, and any one of them must be removable on request.
That is why every riwaya is its own document with its own id, listed in RIWAYAT.

Reading the .doc: macOS textutil, which parses the Word file properly. (Reading it
as raw UTF-16LE, as the August audit did, lets binary leak into the text; it
corrupted 19:3.) The text is a run of surah headings ("surah X" on a line of its
own), each followed by the basmala and the verses, every verse ended by its number
in Arabic-Indic digits. A verse is the text between one number and the next, so
the unnumbered basmala lands at the front of verse 1, as it does in Q-AR.

Verse counts: each riwaya numbers verses by its own regional count, so the totals
differ and are checked: Kufan 6236, Medinan 6214, Meccan 6220. The two Abu 'Amr
files (al-Duri, al-Susi) number 6218 and agree surah by surah; their count is not
the Basran 6204 (Al-Kahf 105, Ta Ha 134 are Medinan figures) and is not named
here until the Complex's own colophon is read; it is recorded as the Complex's. A
number is accepted only if it continues 1, 2, 3 ... in its surah; anything else
(a stray digit, the glyph appendix after An-Nas) is counted and reported.

Usage:  python3 scripts/quran/ingest_riwayat.py [--dry-run] [ID ...]
        python3 scripts/quran/ingest_riwayat.py --remove ID ...

Withdrawal, if the Complex asks (all three, in this order):
  1. prod .env: add the id to CORPUS_WITHDRAWN, restart the app. It is gone from the
     site, the app's API and search at once (CorpusWithdrawal).
  2. prod: run scripts/publish/reindex_search.py, which purges it from the index.
  3. the Mac: --remove ID deletes it from local BaseX, so the next weekly corpus
     publish ships an image without it. Remove it from RIWAYAT too, or a re-run
     of this script brings it back.
        (macOS only, for textutil; BaseX on :8984; writes with curl, never
        RestTemplate)
"""
import os
import re
import subprocess
import sys
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "scripts", "bibles"))
quran = __import__("03_ingest_quran")          # REVELATION_ORDER, SURAH_NAMES, put_doc

SRC = os.path.join(ROOT, "sources", "qiraat")
SOURCE = "King Fahd Glorious Qur'an Printing Complex (qurancomplex.gov.sa), Uthmanic Script"
# Shown on the reader under each column. Notice and withdrawal terms are in
# docs/kfgqpc-notice-2026-12-08.md; the Complex was asked for its preferred wording.
LICENSE = ("The King Fahd Glorious Qur'an Printing Complex's edition, shown unaltered "
           "in the Complex's own font; not sold or offered for download")

# (doc id, abbreviation, zip, reader, transmitter, count system, expected verses)
RIWAYAT = [
    ("quran-ar-kfgqpc-hafs",   "Q-HAFS",   "UthmanicHafs1-Ex1-Ver12-browser.zip", "ʿĀṣim",     "Ḥafṣ",      "Kufan",   6236),
    ("quran-ar-kfgqpc-shouba", "Q-SHOUBA", "UthmanicShouba1 Ver05.zip",           "ʿĀṣim",     "Shuʿba",    "Kufan",   6236),
    ("quran-ar-kfgqpc-warsh",  "Q-WARSH",  "UthmanicWarsh1 Ver5.zip",             "Nāfiʿ",     "Warsh",     "Medinan", 6214),
    ("quran-ar-kfgqpc-qaloon", "Q-QALOON", "UthmanicQaloon1 Ver5.zip",            "Nāfiʿ",     "Qālūn",     "Medinan", 6214),
    ("quran-ar-kfgqpc-bazzi",  "Q-BAZZI",  "UthmanicBazzi1-Ver06.zip",            "Ibn Kathīr", "al-Bazzī", "Meccan",  6220),
    ("quran-ar-kfgqpc-qumbul", "Q-QUMBUL", "UthmanicQumbul1-Ver05.zip",           "Ibn Kathīr", "Qunbul",   "Meccan",  6220),
    ("quran-ar-kfgqpc-doori",  "Q-DOORI",  "UthmanicDoori1-Ver05.zip",            "Abū ʿAmr",  "al-Dūrī",   "as numbered by the Complex", 6218),
    ("quran-ar-kfgqpc-soosi",  "Q-SOOSI",  "UthmanicSoosi1 Ver5.zip",             "Abū ʿAmr",  "al-Sūsī",   "as numbered by the Complex", 6218),
]

HEAD = re.compile("(?m)(?:^|(?<=[\\u0660-\\u06690-9]))[ \\t\\f\\u200f\\u2028]*"
                  "(\u0633\u064f\u0648\u0631\u064e\u0629\u064f[^\\n\\u2028\\u0660-\\u0669]*)[\\n\\u2028]")
NUM = re.compile("[\\u06600-9\\u0661-\\u0669]+")   # Arabic-Indic, ASCII, or mixed (Meccan 4:160 is "16\u0660")
AR2ASCII = {0x0660 + i: 0x30 + i for i in range(10)}
SPACE = re.compile("[ \\t\\f\\u00a0\\u200e\\u200f\\u2028\\u2029]+")


FONTS = os.path.join(SRC, "fonts")          # served by EditionFontController; never in git


def copy_font(zip_path, doc_id):
    """The riwaya's regular font, byte for byte, as fonts/{doc id}.otf."""
    with zipfile.ZipFile(zip_path) as z:
        font = sorted(n for n in z.namelist() if n.lower().endswith(".otf"))[0]   # not the "1B" bold
        os.makedirs(FONTS, exist_ok=True)
        with open(os.path.join(FONTS, doc_id + ".otf"), "wb") as f:
            f.write(z.read(font))


def read_doc(zip_path, workdir):
    """The .doc in the zip, converted to UTF-8 text by textutil; also the font name."""
    with zipfile.ZipFile(zip_path) as z:
        doc = next(n for n in z.namelist() if n.lower().endswith(".doc"))
        font = sorted(n for n in z.namelist() if n.lower().endswith(".otf"))[0]
        src = os.path.join(workdir, "in.doc")
        with open(src, "wb") as f:
            f.write(z.read(doc))
    out = os.path.join(workdir, "out.txt")
    subprocess.run(["textutil", "-convert", "txt", "-encoding", "UTF-8",
                    "-output", out, src], check=True)
    with open(out, encoding="utf-8") as f:
        return f.read(), os.path.basename(font)


def parse(text):
    """[(surah heading, [(n, verse text) ...]) x 114], and the numerals skipped.

    A skipped numeral is a mark, not text: it is taken out of the verse it falls in
    and reported as "surah:verse=numeral" (e.g. the Meccan files repeat 22 in Al-Jinn
    at the point where the Kufan count ends a verse and the Meccan does not).
    """
    heads = list(HEAD.finditer(text))
    if len(heads) != 114:
        raise ValueError("expected 114 surah headings, found %d" % len(heads))
    surahs, skipped = [], []
    for k, h in enumerate(heads):
        end = heads[k + 1].start(1) if k + 1 < len(heads) else len(text)
        body = text[h.end():end]
        if k + 1 == len(heads):            # after An-Nas: a Word page field and the colophon
            cut = re.search("[A-Za-z]", body)
            body = body[:cut.start()] if cut else body
        verses, expect, pos, parts = [], 1, 0, []
        for m in NUM.finditer(body):
            if int(m.group().translate(AR2ASCII)) != expect:
                skipped.append("%d:%d=%s" % (k + 1, expect, m.group()))
                parts.append(body[pos:m.start()])
                pos = m.end()
                continue
            parts.append(body[pos:m.start()])
            verse = SPACE.sub(" ", re.sub("[\n\u2028\u2029]", " ", "".join(parts))).strip()
            verses.append((expect, verse))
            pos, expect, parts = m.end(), expect + 1, []
        tail = "".join(parts) + body[pos:]
        if tail.strip() and k + 1 < len(heads):
            raise ValueError("surah %d: text after its last verse number: %r" % (k + 1, tail.strip()[:40]))
        surahs.append((SPACE.sub(" ", h.group(1)).strip(), verses))
    return surahs, skipped


def build_xml(doc_id, abbr, reader, transmitter, system, font, surahs):
    ns, esc, esct = quran.NS, quran.esc_attr, quran.esc_text
    chrono, seq = {}, 0
    for s in quran.REVELATION_ORDER:
        for n, _ in surahs[s - 1][1]:
            seq += 1
            chrono[(s, n)] = seq
    total = sum(len(v) for _, v in surahs)
    name = "Quran - %s from %s, King Fahd Complex (Arabic)" % (transmitter, reader)
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           f'<text xmlns="{ns}" id="{esc(doc_id)}" type="quran" lang="ar"'
           f' translation="{esc(name)}" abbreviation="{esc(abbr)}" direction="rtl"'
           f' license="{esc(LICENSE)}" source="{esc(SOURCE)}"'
           f' riwaya="{esc(transmitter)}" qiraa="{esc(reader)}" verseCount="{esc(system)}"'
           f' font="{esc(font)}" totalVerses="{total}">']
    canon = 0
    for s, (heading, verses) in enumerate(surahs, start=1):
        ename = quran.SURAH_NAMES[s]
        out.append(f'  <book name="{esc(ename)}" code="{s}" canonicalOrder="{s}" arabicName="{esc(heading)}">')
        out.append(f'    <chapter number="1" title="{esc(heading)}">')
        for n, t in verses:
            canon += 1
            out.append(f'      <verse number="{n}" bookName="{esc(ename)}" chapterNumber="1"'
                       f' globalCanonicalSeq="{canon}" globalChronologicalSeq="{chrono[(s, n)]}">'
                       f'{esct(t)}</verse>')
        out.append('    </chapter>')
        out.append('  </book>')
    out.append('</text>')
    return "\n".join(out)


def remove(theIds):
    """Delete documents from local BaseX (curl, as every BaseX write here)."""
    known = {r[0] for r in RIWAYAT}
    for doc_id in theIds:
        if doc_id not in known:
            print("  %s: not one of the riwayat, refused" % doc_id)
            continue
        r = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-u", quran.AUTH,
                            "-X", "DELETE", "%s/%s.xml" % (quran.BASEX, doc_id)],
                           capture_output=True, text=True, timeout=60)
        print("  DELETE %s: HTTP %s" % (doc_id, r.stdout.strip()))
        font = os.path.join(FONTS, doc_id + ".otf")
        if os.path.exists(font):
            os.unlink(font)
    return 0


def main(argv):
    if "--remove" in argv:
        return remove([a for a in argv if not a.startswith("--")])
    dry = "--dry-run" in argv
    only = {a for a in argv if not a.startswith("--")}
    bad = 0
    for doc_id, abbr, zname, reader, transmitter, system, expected in RIWAYAT:
        if only and doc_id not in only and abbr not in only:
            continue
        with tempfile.TemporaryDirectory() as work:
            text, font = read_doc(os.path.join(SRC, zname), work)
        surahs, skipped = parse(text)
        total = sum(len(v) for _, v in surahs)
        empty = sum(1 for _, v in surahs for _, t in v if not t)
        stray = sum(1 for _, v in surahs for _, t in v if re.search(r"[^؀-ۿݐ-ݿࢠ-ࣿ‍ ]", t))
        ok = total == expected and not empty and not stray
        bad += not ok
        print("%-24s %-9s %5d verses (%s %d)%s; %d numerals skipped %s; %d empty; %d with non-Arabic"
              % (doc_id, transmitter, total, system, expected, "" if total == expected else " MISMATCH",
                 len(skipped), " ".join(skipped), empty, stray))
        if ok and not dry:
            code = quran.put_doc(doc_id, build_xml(doc_id, abbr, reader, transmitter, system, font, surahs))
            print("  PUT %s: HTTP %s" % (doc_id, code))
            copy_font(os.path.join(SRC, zname), doc_id)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
