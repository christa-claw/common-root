#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
passage.py — the main passage of an expository service.

Some channels teach through the Bible book by book (Calvary Chapel Helsinki):
a Sunday service reads one passage aloud and then talks through it. For such a
channel (`key.style = expository` in channels.properties) the passage is the
service's subject, so it gets its own comment, attached to every verse of it,
and the anchored pass (02b) is told what it is so each excerpt is read as part
of teaching through it.

Finding the passage, cheapest first:
  1. The video title, when it names it: "Acts 19_11-20 Sunday service" (YouTube
     file names turn ':' into '_'). No model call. 127 of Calvary's 310 do.
  2. Ollama, shown the citations the scanner found across the WHOLE transcript
     (a livestream can run twenty minutes of worship before the reading), asked
     which one is read as the main text. Its answer must name a chapter the
     scanner actually found, so the model picks among real citations rather
     than inventing one.

Every passage is checked against bible_chapter_verses.json (verse counts per
chapter, from the BSB, whose numbering follows the NIV the links open in).
"""
import json
import os
import re
import time
import urllib.request

import verse_scan as vs

HERE = os.path.dirname(os.path.abspath(__file__))
OLLAMA_URL = os.environ.get("OLLAMA_URL", "http://localhost:11434/api/chat")

PASS_NAME = "passage"
MAX_VERSES = 100          # a passage longer than this is a misread, not a reading
SUMMARY_CHARS = 16000     # transcript text given to the summary prompt
CANDIDATE_WINDOWS = 30    # citation windows shown to the passage finder

with open(os.path.join(HERE, "bible_chapter_verses.json"), encoding="utf-8") as _f:
    CHAPTER_VERSES = json.load(_f)

# "[id].en.vtt" and the "YYYYMMDD_" upload-date prefix are not part of the title.
_NAME_TAIL_RE = re.compile(r"\s*\[[A-Za-z0-9_-]{11}\].*$|\.[a-z-]+\.vtt$|\.vtt$")
_DATE_HEAD_RE = re.compile(r"^\d{8}_")
# chapter[:verse][-[chapter:]verse], read from where the book name ends.
_RANGE_RE = re.compile(
    r"\s*(\d{1,3})(?:\s*:\s*(\d{1,3}))?(?:\s*[-–—]\s*(\d{1,3})(?:\s*:\s*(\d{1,3}))?)?")


def chapter_len(code, chapter):
    """Verses in a chapter, or 0 when the book or chapter does not exist."""
    chapters = CHAPTER_VERSES.get(code) or []
    return chapters[chapter - 1] if 1 <= chapter <= len(chapters) else 0


def make(code, chapter, verse, end_chapter, end_verse, source):
    """A checked passage dict, or None when it cannot exist or is too long.

    verse 0 means "from the start of the chapter", end_verse 0 "to its end".
    """
    if not chapter_len(code, chapter):
        return None
    verse = verse or 1
    end_chapter = end_chapter or chapter
    if not chapter_len(code, end_chapter):
        return None
    end_verse = end_verse or chapter_len(code, end_chapter)
    if verse > chapter_len(code, chapter) or end_verse > chapter_len(code, end_chapter):
        return None
    if (end_chapter, end_verse) < (chapter, verse):
        return None
    p = {"code": code, "chapter": chapter, "verse": verse,
         "end_chapter": end_chapter, "end_verse": end_verse, "source": source}
    if len(expand(p)) > MAX_VERSES:
        return None
    return p


def expand(p):
    """Every verse of the passage, in order, as (chapter, verse) pairs."""
    out = []
    for ch in range(p["chapter"], p["end_chapter"] + 1):
        first = p["verse"] if ch == p["chapter"] else 1
        last = p["end_verse"] if ch == p["end_chapter"] else chapter_len(p["code"], ch)
        out.extend((ch, v) for v in range(first, last + 1))
    return out


def label(p):
    """"ACT 19:11-20", "EPH 6:10-7:2" style label (codes, as the ledger uses)."""
    head = f"{p['code']} {p['chapter']}:{p['verse']}"
    if p["end_chapter"] != p["chapter"]:
        return f"{head}-{p['end_chapter']}:{p['end_verse']}"
    return head if p["end_verse"] == p["verse"] else f"{head}-{p['end_verse']}"


def title_of(filename):
    """The video title from a transcript file name."""
    base = os.path.basename(filename)
    return _DATE_HEAD_RE.sub("", _NAME_TAIL_RE.sub("", base)).strip()


def from_title(filename):
    """The passage a title names, or None. Needs a book AND a chapter."""
    title = re.sub(r"(?<=\d)_(?=\d)", ":", title_of(filename))
    low = title.lower()
    for m in vs.BOOK_RE.finditer(low):
        ordinal, name = m.group(1), m.group(2)
        if name in vs.NUMBERED:
            codes, default, kind = vs.NUMBERED[name]
            n = vs.ORDINAL_WORDS.get(ordinal) if ordinal else None
            code = codes.get(n) if n else default
        else:
            code, kind = vs.SIMPLE[name]
        if not code or kind != "bible":
            continue
        r = _RANGE_RE.match(low, m.end())
        if not r:
            continue
        ch, v, a, b = (int(x) if x else 0 for x in r.groups())
        if v and a and b:          # 19:11-20:5
            return make(code, ch, v, a, b, "title")
        if v and a:                # 19:11-20
            return make(code, ch, v, ch, a, "title")
        if v:                      # 19:11 alone: a single verse is not a reading
            continue
        if a:                      # 19-20: whole chapters
            return make(code, ch, 0, a, 0, "title")
        return make(code, ch, 0, ch, 0, "title")   # a whole chapter
    return None


def ollama_json(prompt, model, timeout=300, num_ctx=8192):
    """One JSON-mode chat call to the local model. Returns a dict or None."""
    body = json.dumps({
        "model": model,
        "messages": [{"role": "user", "content": prompt}],
        "format": "json",
        "stream": False,
        "options": {"temperature": 0, "num_ctx": num_ctx},
    }).encode()
    for attempt in (1, 2):
        try:
            req = urllib.request.Request(
                OLLAMA_URL, data=body, headers={"Content-Type": "application/json"})
            resp = json.load(urllib.request.urlopen(req, timeout=timeout))
            raw = (resp.get("message") or {}).get("content", "").strip()
            if raw:
                out = json.loads(raw)
                return out if isinstance(out, dict) else None
        except Exception as e:
            if attempt == 2:
                print(f"    ollama/parse error: {e}")
                return None
            time.sleep(1)
    return None


def _ref_text(r):
    if r["type"] == "quran":
        return f"Q {r['surah']}:{r.get('ayah', 0)}"
    return f"{r['code']} {r['chapter']}" + (f":{r['verse']}" if r.get("verse") else "")


def finder_prompt(windows, channel, title):
    lines = []
    for w in windows[:CANDIDATE_WINDOWS]:
        mm, ss = divmod(int(w["start_s"]), 60)
        cites = ", ".join(_ref_text(r) for r in w["refs"] if r["type"] == "bible")
        if cites:
            lines.append(f"[{mm}:{ss:02d}] {cites} :: {w['text'][:280]}")
    return f"""A church service from the YouTube channel "{channel}", titled "{title}".
This church teaches through the Bible book by book: most services read one passage aloud as the main text and then explain it, referring to other passages along the way.

Below are the places in the transcript where scripture is cited, with the time, the citations found there (USFM book codes), and the start of the text around them.

{chr(10).join(lines)}

Which passage is read aloud and taught as the MAIN text of this service? Other passages cited in passing are not the main text.

Return ONLY a JSON object:
{{"found": true, "book": "USFM code, e.g. ACT", "chapter": 19, "verse": 11, "end_chapter": 19, "end_verse": 20}}
or, if no single passage is the main text (a topical talk, worship only, a testimony):
{{"found": false}}
Use verse 0 / end_verse 0 for "start" / "end" of a chapter when the verses are not clear."""


def from_model(windows, channel, title, model):
    """Ask the model for the main passage. None when it finds none, or when its
    answer names a chapter the scanner never saw (an invention, not a pick)."""
    seen = {(r["code"], r["chapter"]) for w in windows for r in w["refs"] if r["type"] == "bible"}
    if not seen:
        return None
    res = ollama_json(finder_prompt(windows, channel, title), model)
    if not res or not res.get("found"):
        return None
    try:
        code = str(res.get("book", "")).upper().strip()
        ch = int(res.get("chapter") or 0)
        p = make(code, ch, int(res.get("verse") or 0),
                 int(res.get("end_chapter") or ch), int(res.get("end_verse") or 0), "model")
    except (TypeError, ValueError):
        return None
    if not p or (code, ch) not in seen:
        return None
    return p


def reading_text(cues, p):
    """(start_s, text) of the transcript from where the passage is first cited.

    Falls back to the passage's chapter being cited, then to the start of the
    transcript. The text runs SUMMARY_CHARS on from a little before that point.
    """
    if not cues:
        return 0, ""
    parts, offsets, pos = [], [], 0
    for start, text in cues:
        parts.append(text)
        offsets.append((pos, start))
        pos += len(text) + 1
    flat = " ".join(parts)
    verses = set(expand(p))
    at = None
    for off, r in vs.scan_text(flat):
        if r["type"] == "bible" and r["code"] == p["code"]:
            if (r["chapter"], r.get("verse", 0)) in verses:
                at = off
                break
            if at is None and p["chapter"] <= r["chapter"] <= p["end_chapter"]:
                at = off
    at = at or 0
    start_s = offsets[0][1]
    for o, s in offsets:
        if o > at:
            break
        start_s = s
    lo = max(0, at - 500)
    return start_s, flat[lo:lo + SUMMARY_CHARS]


def summary_prompt(text, p, channel, persp, branch_rule=""):
    return f"""You are analysing a church service from the YouTube channel "{channel}" ({persp} perspective).
This church teaches through the Bible book by book. The main text of this service is {label(p)}: it is read aloud and then explained.

TRANSCRIPT (from where the passage is read):
{text}

Return ONLY a JSON object with exactly these fields:
{{
  "argument_summary": "3-4 sentence neutral summary of what the speaker teaches from {label(p)}: its main points and how the speaker applies them",
  "argument_type": "contextual|translation|prophecy|theological|comparative|historical",
  "useful": true
}}

Rules:
- Summarise the teaching ON THIS PASSAGE, not announcements, songs or prayers.
- The summary must describe the SPEAKER'S OWN teaching. A view the speaker quotes in order to answer it is attributed as such ("the speaker argues against the idea that…"), NEVER as the speaker's own. Sanity check: the speaker teaches from a {persp} perspective.
- Name the passage in the summary where it reads naturally.
- Set useful=false if the transcript does not actually teach from the passage (it is only read, or the service is about something else).{branch_rule}"""
