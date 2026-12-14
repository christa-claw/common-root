#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
ingest_ethiopic.py — ingest 1 Enoch and Jubilees, the two books of the Ethiopian
Orthodox Bible that no other edition in the corpus carries, into the BaseX
'religioustext' database, in the SAME schema as the Bibles. Two <text>
documents, one per book, type="ethiopic", so each is an independently selectable
standalone source in the reader (like the LDS works): book > chapter > verse,
no baseText, no companions.

Sources — both R. H. Charles (1855–1931), public domain everywhere:
    1 Enoch   Charles, "The Book of Enoch" (SPCK, 1917), the Project Gutenberg
              transcription (eBook #77935, proofread by Distributed Proofreaders).
              Only the translation is taken; W. O. E. Oesterley's introduction
              and the footnotes are left out.
    Jubilees  Charles, "The Apocrypha and Pseudepigrapha of the Old Testament",
              vol. II (Clarendon Press, 1913), as transcribed by Joshua Williams
              (Northwest Nazarene College, 1995) and served by CCEL, one page per
              chapter with one list item per verse.

What the converter does, and why:
  Enoch
    * Charles reorders chapters 91–93 (the "Apocalypse of Weeks"); verses are
      keyed by their chapter and verse NUMBER, so the document comes out in
      ordinary numerical order and standard references (Jude 14–15 = 1 En 1:9)
      land where readers expect.
    * Where Charles prints the Ethiopic (E) and the Greek (G^g) side by side
      (chapter 32), only the Ethiopic is kept — this is the Ethiopian book.
    * Charles's lettered half-verses (5:6a–7c) are folded into their verse.
    * His sigla stay in the text, because they ARE his translation:
      ⌜ ⌝ in the Greek only, 〚 〛 in the Ethiopic only, ‹ › restored,
      [ ] interpolated, ( ) supplied, † † corrupt. Bold (emended) and italic
      markup is dropped, the words kept. Section headings, footnotes and the
      editors' bracketed notes are not text and are dropped.
  Jubilees
    * The prologue ("This is the history of the division of the days…") is
      verse 1:0, the way the Septuagint psalm titles are verse 0.
    * Charles's chapter summaries (italic) and marginal Anno Mundi dates
      ("[2450 A.M.]") are his apparatus, not the text, and are dropped.
    * The transcription lost two verse breaks (1:8–9, 11:3–4); they are put
      back at the sentence where Charles's verse begins. Verse counts were
      checked chapter by chapter against the printed margin numbers kept in
      the Wesley Center copy of the same transcription.
    * <angle brackets> (restored words) become ‹ ›, as in Enoch.

Book codes 1EN and JUB: USFM's own code for 1 Enoch is ENO, but the Book of
Mormon already holds ENO (Enos), and a comment reference carries no source id,
so a code must be unique across every non-Bible book. Neither code is numeric
(isSurahCode treats an all-digits code as a Qur'an surah).

Downloads are cached under --cache (default: a fresh temp directory), so a rerun
does not fetch again. No third-party Python deps (stdlib + curl).

Usage:
    python3 03_ingest_ethiopic.py                # both books
    python3 03_ingest_ethiopic.py --book enoch   # one book (enoch | jubilees)
    python3 03_ingest_ethiopic.py --dry-run      # parse and report; no PUT
"""
import argparse
import html
import os
import re
import subprocess
import tempfile
import time

BASEX = "http://localhost:8984/rest/religioustext"
AUTH = "admin:admin"
NS = "http://religioustext.org/schema/1.0"
TYPE = "ethiopic"
UA = "Mozilla/5.0 (Common Root corpus ingest)"

ENOCH_URL = "https://www.gutenberg.org/cache/epub/77935/pg77935.txt"
JUB_URL = "https://www.ccel.org/c/charles/otpseudepig/jubilee/{n}.htm"

BOOKS = {
    "enoch": dict(doc_id="ethiopic-1-enoch-charles", abbr="ENOCH", code="1EN",
                  name="1 Enoch", title="1 Enoch (R. H. Charles, 1917)", year="1917",
                  license="Public domain",
                  source="Project Gutenberg eBook #77935"),
    "jubilees": dict(doc_id="ethiopic-jubilees-charles", abbr="JUBILEES", code="JUB",
                     name="Jubilees", title="Jubilees (R. H. Charles, 1913)", year="1913",
                     license="Public domain",
                     source="CCEL, Charles's Apocrypha and Pseudepigrapha (1913)"),
}

ROMAN = {"I": 1, "V": 5, "X": 10, "L": 50, "C": 100}


def roman(s):
    total, prev = 0, 0
    for ch in reversed(s):
        v = ROMAN[ch]
        total = total - v if v < prev else total + v
        prev = max(prev, v)
    return total


def fetch(url, path):
    if os.path.exists(path) and os.path.getsize(path) > 0:
        return path
    r = subprocess.run(["curl", "-sL", "--max-time", "120", "-A", UA, "-o", path, url],
                       capture_output=True, text=True, timeout=180)
    if r.returncode != 0 or not os.path.exists(path) or os.path.getsize(path) == 0:
        raise SystemExit(f"Fetch failed: {url} rc={r.returncode} {r.stderr[:200]}")
    time.sleep(0.5)
    return path


def tidy(s):
    s = s.replace("_", "").replace("=", "")
    return re.sub(r"\s+", " ", s).strip()


# ── 1 Enoch ─────────────────────────────────────────────────────────────────

HEADING = re.compile(r"^\s*[IVXLC]+(?:[\s.,\-–]+(?:[IVXLC]+|\d+))*\.?\s*[_=]")
RANGE_ONLY = re.compile(r"^\s*[IVXLC]+(?:-[IVXLC]+)?\.\s*$")
# A heading naming one chapter ("XXXVIII. _The Coming…_", "XCI. 12-17. _…_") sets the
# chapter: Charles sometimes starts a chapter's text with no numeral of its own.
HEADING_CHAPTER = re.compile(r"^\s*([IVXLC]+)\.\s+(?:\d|[_=])")
CHAPTER_LINE = re.compile(r"^\s*(\[?)([IVXLC]+)\.\s+(?=\S)")
LABEL = re.compile(r"^\s*(E|G\^\S+)\s*$")
VERSE = re.compile(r"(?:(?<=\s)|^)(\[?)(\d{1,3})(?: ?_[a-z]\._|\.)(?=\s)")   # "6.", "6_a._" or "6 _a._"
LETTER = re.compile(r"(?:(?<=\s)|^)(?<!\d )_[a-z]\._(?=\s)")   # a bare "_b._" continues the verse


def enoch_lines(text):
    """The translation's lines, with headings, footnotes, editors' notes and the
    Greek parallel column removed. Yields (line, chapter_from_heading)."""
    start = text.index("I. 1. The words of the blessing of Enoch")
    end = text.index("Transcriber’s Notes") if "Transcriber’s Notes" in text \
        else text.index("*** END OF THE PROJECT GUTENBERG EBOOK")
    lines = text[start:end].split("\n")
    i, out = 0, []
    while i < len(lines):
        ln = lines[i]
        indent = len(ln) - len(ln.lstrip(" "))
        if re.match(r"^Footnote \d+:", ln):
            i += 1
            while i < len(lines) and (not lines[i].strip() or
                                      len(lines[i]) - len(lines[i].lstrip(" ")) == 2):
                i += 1
            continue
        m = LABEL.match(ln)
        if m:
            i += 1
            if m.group(1).startswith("G"):      # skip the Greek column under it
                while i < len(lines) and (not lines[i].strip() or
                                          len(lines[i]) - len(lines[i].lstrip(" ")) >= indent):
                    i += 1
            continue
        stripped = ln.strip()
        if HEADING.match(ln) or RANGE_ONLY.match(ln) or \
                (stripped and stripped.upper() == stripped and re.search(r"[A-Z]{4}", stripped)):
            hc = HEADING_CHAPTER.match(ln)
            out.append(("", roman(hc.group(1)) if hc else None))
            open_italic = ln.count("_") % 2 == 1   # the heading runs on to the next line
            i += 1
            while open_italic and i < len(lines):
                if lines[i].count("_") % 2 == 1:
                    open_italic = False
                i += 1
            continue
        out.append((ln, None))
        i += 1
    return out


# Slips in the 1917 print, keyed (chapter, verse so far, number printed):
#   60:6 — a second "5." partway through verse 6 is a misprint for 6
#   74:16 — "…behind in 8 years are 80." is a number in the text, not a verse
PRINT_SLIPS = {(60, 6, 5): 6, (74, 16, 80): None}


def parse_enoch(text):
    verses, jumps = {}, []
    chapter, verse = 0, 0
    buf = []
    for ln, head_ch in enoch_lines(text):
        if head_ch:
            chapter = head_ch
            continue
        m = CHAPTER_LINE.match(ln)
        if m and not VERSE.match(ln.strip()):
            chapter, verse = roman(m.group(2)), 1
            ln = m.group(1) + ln[m.end():]
        buf.append((chapter, ln))
    # stream the text, splitting at verse tokens
    cur_ch, cur_v = None, None
    for chapter, ln in buf:
        if chapter != cur_ch:
            cur_ch, cur_v = chapter, 1
        ln = LETTER.sub(" ", ln) + " "      # a verse number may end the printed line
        pos = 0
        for m in VERSE.finditer(ln):
            n = int(m.group(2))
            if (cur_ch, cur_v, n) in PRINT_SLIPS:
                n = PRINT_SLIPS[(cur_ch, cur_v, n)]
                if n is None:
                    continue
            if n != cur_v + 1 and n != cur_v and not (n == 1 and cur_v == 1):
                jumps.append((cur_ch, cur_v, n))
            verses.setdefault((cur_ch, cur_v), []).append(ln[pos:m.start()])
            cur_v, pos = n, m.end()
            if m.group(1):
                verses.setdefault((cur_ch, cur_v), []).append("[")
        verses.setdefault((cur_ch, cur_v), []).append(ln[pos:])
    out = {}
    for k, parts in verses.items():
        t = tidy(re.sub(r"\[[^\[\]]*—EDD\.\]", " ", " ".join(parts)))
        t = t.replace("[ ", "[")
        if t:
            out[k] = t
    return out, jumps


# ── Jubilees ────────────────────────────────────────────────────────────────

SPLITS = {   # (chapter, item) -> the words Charles's next verse begins with
    (1, 8): "For they will forget all My commandments",
    (11, 3): "And they made for themselves molten images",
}


def clean_html(s):
    # small capitals: T<small>HIS</small> -> This
    s = re.sub(r"([A-Z])\s*<small>\s*([A-Za-z]+)\s*</small>", lambda m: m.group(1) + m.group(2).lower(), s, flags=re.I)
    s = re.sub(r"<[^>]+>", " ", s)
    s = html.unescape(s)
    # Charles's marginal years from the Creation, in every form the transcription has:
    # [2450 Anno Mundi], [8 A.M.], [64-70 A.M], [325, 386-3992 A.M.], [2052 (2045?) A.M.],
    # [2172 A.m.], [582-88], [2351-] — and one that lost its opening bracket (13:8)
    s = re.sub(r"\[\s*\d[\d\s,\-–()?]*(?:A\.?\s*[Mm]\.?|Anno Mundi)?\s*\](?:\.(?=\s+[a-z]))?", " ", s)
    s = re.sub(r"\b\d{4}\s*A\.M\.\]", " ", s)
    s = s.replace("<", "‹").replace(">", "›")
    return tidy(s)


def parse_jubilees(cache):
    out = {}
    for n in range(1, 51):
        path = fetch(JUB_URL.format(n=n), os.path.join(cache, f"jub-{n}.htm"))
        t = open(path, encoding="cp1252", errors="replace").read()
        if n == 1:
            quotes = re.findall(r"<blockquote>(.*?)</blockquote>", t, re.S | re.I)
            prologue = [q for q in quotes if "<em>" not in q.lower()]
            if prologue:
                out[(1, 0)] = clean_html(prologue[0])
        m = re.search(r"<ol>(.*?)</ol>", t, re.S | re.I)
        items = [clean_html(p) for p in re.split(r"<li>", m.group(1), flags=re.I)[1:]]
        fixed = []
        for i, it in enumerate(items, 1):
            cut = SPLITS.get((n, i))
            if cut:
                j = it.index(cut)
                fixed += [it[:j].strip(), it[j:].strip()]
            else:
                fixed.append(it)
        for v, it in enumerate(fixed, 1):
            out[(n, v)] = it
    return out


# ── XML + BaseX ─────────────────────────────────────────────────────────────

def build_xml(meta, verses):
    esc_a = lambda s: html.escape(str(s), quote=True)
    keys = sorted(verses)
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           f'<text xmlns="{NS}" id="{esc_a(meta["doc_id"])}" type="{TYPE}" lang="en"'
           f' translation="{esc_a(meta["title"])}" abbreviation="{esc_a(meta["abbr"])}"'
           f' direction="ltr" license="{esc_a(meta["license"])}"'
           f' source="{esc_a(meta["source"])}" year="{meta["year"]}" totalVerses="{len(keys)}">',
           f'  <book name="{esc_a(meta["name"])}" code="{meta["code"]}" canonicalOrder="1">']
    seq, open_ch = 0, None
    for ch, v in keys:
        if ch != open_ch:
            if open_ch is not None:
                out.append('    </chapter>')
            out.append(f'    <chapter number="{ch}">')
            open_ch = ch
        seq += 1
        out.append(f'      <verse number="{v}" bookName="{esc_a(meta["name"])}"'
                   f' chapterNumber="{ch}" globalCanonicalSeq="{seq}">'
                   f'{html.escape(verses[(ch, v)], quote=False)}</verse>')
    out += ['    </chapter>', '  </book>', '</text>']
    return "\n".join(out)


def put_doc(doc_id, xml):
    with tempfile.NamedTemporaryFile("w", suffix=".xml", encoding="utf-8", delete=False) as f:
        f.write(xml)
        tmp = f.name
    try:
        r = subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-u", AUTH,
                            "-X", "PUT", "-H", "Content-Type: application/xml",
                            "--data-binary", f"@{tmp}", f"{BASEX}/{doc_id}.xml"],
                           capture_output=True, text=True, timeout=180)
        return r.stdout.strip()
    finally:
        os.unlink(tmp)


def report(name, verses):
    chapters = sorted({c for c, _ in verses})
    gaps = []
    for c in chapters:
        nums = sorted(v for cc, v in verses if cc == c and v > 0)
        missing = sorted(set(range(1, nums[-1] + 1)) - set(nums))
        if missing:
            gaps.append((c, missing))
    print(f"  {name}: {len(chapters)} chapters, {len(verses)} verses"
          f"{'; gaps ' + str(gaps) if gaps else ''}")


def main():
    ap = argparse.ArgumentParser(description="Ingest 1 Enoch and Jubilees into BaseX.")
    ap.add_argument("--book", choices=sorted(BOOKS))
    ap.add_argument("--cache", help="download cache directory (default: a new temp dir)")
    ap.add_argument("--dry-run", action="store_true", help="parse and report; no PUT")
    ap.add_argument("--xml-out", help="also write each document here, for inspection")
    args = ap.parse_args()
    cache = args.cache or tempfile.mkdtemp(prefix="ethiopic-")
    os.makedirs(cache, exist_ok=True)

    for key in [args.book] if args.book else ["enoch", "jubilees"]:
        meta = BOOKS[key]
        if key == "enoch":
            path = fetch(ENOCH_URL, os.path.join(cache, "enoch-pg77935.txt"))
            verses, jumps = parse_enoch(open(path, encoding="utf-8").read())
            if jumps:
                print(f"  enoch: verse numbers out of sequence (chapter, from, to): {jumps}")
        else:
            verses = parse_jubilees(cache)
        report(meta["name"], verses)
        xml = build_xml(meta, verses)
        if args.xml_out:
            os.makedirs(args.xml_out, exist_ok=True)
            with open(os.path.join(args.xml_out, meta["doc_id"] + ".xml"), "w", encoding="utf-8") as f:
                f.write(xml)
        if not args.dry_run:
            print(f"  PUT {meta['doc_id']}: HTTP {put_doc(meta['doc_id'], xml)}")
    print("Done.")


if __name__ == "__main__":
    main()
