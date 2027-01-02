#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
Extract verse-specific arguments from YouTube transcripts.
Outputs structured JSON ready to import as pre-populated comments.

Usage:
    pip3 install webvtt-py anthropic
    export ANTHROPIC_API_KEY=your_key_here
    python3 scripts/channels/02_extract_arguments.py

Output: transcripts/arguments/ (one file per channel, see ledger.py)
Resumable: already-processed files are skipped on re-run.
"""

import os
import re
import json
import glob
import sys
import time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ledger
try:
    import anthropic
except ImportError:          # only needed for the API path; the ollama
    anthropic = None         # extractor imports this module for its maps/helpers

TRANSCRIPTS_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), "transcripts")
OUTPUT_FILE     = ledger.LEDGER_DIR   # the ledger (a directory of per-channel shards)

# Map channel folder names to tradition
# The channel's own perspective, which the extraction prompt states twice: once
# to frame the excerpt and once as the SANITY CHECK against inversion ("the
# speaker argues from a {tradition} perspective"). A channel missing here
# resolves to "Unknown", and that sanity check then reads "from a Unknown
# perspective" — the anti-inversion guard silently disabled. That is how 58% of
# the ledger (52,831 entries across 20 channels, measured 2026-11-30) came to be
# extracted without it, Alpha & Omega and Belle Liu among them: the two channels
# whose inversions cost the most to clean up.
#
# SOURCE (since 2026-12-31): the `.tradition` line of the channel's block in
# channels.properties, keyed by its `.folder`. Set it there when adding a
# channel. The table below is the FALLBACK, for folders with no block (dropped
# channels, _removed) or a block without the line, and it keeps the reasoning
# behind the less obvious calls. Where both are set, channels.properties wins.
# Missing from both still resolves to "Unknown" (not enforced, by choice).
# 05_generate_arguments_sql.py carries a second, divergent copy that is stale;
# it is legacy (only scripts/automation/legacy/weekly_transcripts.sh calls it).
# The key is the channel's FOLDER name under transcripts/, not its handle.
CHANNEL_TRADITION = {
    # Islamic perspective
    "Dr Zakir Naik":              "Islamic",
    "Ali Dawah":                  "Islamic",
    "DUS Dawah":                  "Islamic",
    "Mohammed Hijab":             "Islamic",
    "DawahWise":                  "Islamic",
    "Let the Quran Speak":        "Islamic",
    "DAWAH BRO'S PODCAST":        "Islamic",
    # Istanbul-based; 108 Qur'an refs to 27 biblical, and the summaries recite
    # the Qur'an and speak of "Prophet Ibrahim" and "Prophet Muhammad".
    "Towards Eternity":           "Islamic",

    # Christian perspective
    "Apologetics Roadshow":       "Christian",
    "GodLogic Apologetics":       "Christian",
    "Hatun Tash DCCI Ministries": "Christian",
    # The main DCCI channel (3,077 carded videos) was missing while the
    # six-video Hatun Tash folder above was mapped. Christian apologetics
    # addressed to Islam: Haggai 2 against the Muhammad reading, John 5 on the
    # Son of God. Spotted 2026-11-30.
    "DCCI Ministries":            "Christian",
    "Vlad Savchuk":               "Christian",
    "Apologia Studios":           "Christian",
    "One God One Truth HQ":       "Christian",
    "Alpha & Omega Ministries":   "Christian",
    "Bible Thinker":              "Christian",
    "Elijah Johnson Apologetics": "Christian",
    "Cross Examined":             "Christian",
    "Theological Apologia":       "Christian",
    "Bob of Speaker's Corner":    "Christian",
    "Christ Over ALL":            "Christian",
    "Belle Liu":                  "Christian",
    "Pointing To JesusChrist":    "Christian",
    "Maybe God Podcast":          "Christian",
    "The Crucible":               "Christian",
    "Jay Dyer":                   "Christian",
    # Added 2026-12-15. These four were invisible to the 2026-11-30 sweep, which
    # compared the map against channels that HAVE ledger entries rather than
    # against the transcript folders — so a fetched-but-unextracted channel
    # could not show up as missing. Check folders, not the ledger.
    # Chemist arguing origin-of-life and design; 357 entries already extracted,
    # all of them on the old path and all stored "Unknown".
    "Dr. James Tour":             "Christian",
    # Jay Smith's channels, both Christian apologetics to Islam at Speakers'
    # Corner. Two folders, ONE person — do not mail them separately.
    "PfanderFilms":               "Christian",
    "The Jay Smith Show":         "Christian",
    # Paul Washer's Reformed missions society.
    "HeartCry Missionary Society": "Christian",
    # Two Helsinki churches, added 2026-12-30. Extracted the first night
    # before they were listed here, so their first 301 arguments were stored
    # "Unknown"; corrected in the ledger 2026-12-31.
    "Calvary Chapel Helsinki":    "Christian",
    "Helsinki Vineyard":          "Christian",

    # Messianic Jewish. One new value as of 2026-11-30, and the stored tradition
    # reaches MySQL through DataSeeder, so revert these to "Christian" if the
    # vocabulary is meant to stay closed. The corpus holds NO Jewish, Mormon or
    # LDS channels (checked 2026-11-30) — do not add those values speculatively,
    # even though the reader carries the LDS standard works as TEXTS.
    #
    # Why the distinction earns its place: the method here is Tanakh -> Yeshua
    # addressed to Jewish readers, and it argues against rabbinic readings from
    # inside the family rather than from outside it. "Christian" tells the model
    # the wrong thing about who is objecting to whom.
    "ONE FOR ISRAEL Ministry":    "Messianic Jewish",
    # 89 "Yeshua" and 66 "Messianic" across 947 cards (16.4%, against 2.1% for
    # the next channel down): testimony of faith in Yeshua, and the continuity of
    # rabbinic Judaism challenged via Boyarin. Was mapped "Christian".
    "SO BE IT":                   "Messianic Jewish",
    # The maintainer's call, 2026-11-30, from knowing the channel — NOT from the
    # summaries, which carry zero Yeshua or Messianic language. That absence is
    # not evidence against it: the channel's subject is political advocacy
    # (Zionism, the Talmud, the right of return), so a Messianic HOST produces no
    # Messianic scripture summaries. A keyword scan cannot see this, so do not
    # "correct" it back on that basis.
    "Israel Advocacy":            "Messianic Jewish",

    # Cross-tradition / debate format: attributing either side to the channel is
    # wrong by construction (see docs/argument-analysis-queue.md).
    "Modern Day Debate":          "Multi",

    # Critical / secular analysis
    "JihadWatchVideo":            "Critical",
    "Raymond Ibrahim":            "Critical",
    # "Shamounian Explains" removed 2026-10-25 with the channel; key dropped.
}

CHANNELS_FILE = os.path.join(os.path.dirname(TRANSCRIPTS_DIR), "channels.properties")


def properties_field(field, path=CHANNELS_FILE):
    """{folder: value} for one per-channel field of channels.properties.

    Read the way 01_fetch_transcripts.py reads the file (configparser, section
    [channels]); a block counts only if it has a `.folder` and a non-empty
    `key.<field>` line. Returns {} if the file is missing or unreadable, so the
    tables in this module still apply on their own.
    """
    import configparser
    cp = configparser.ConfigParser(interpolation=None)
    cp.optionxform = str          # keep key case (e.g. pointing_to_jesusChrist)
    try:
        if not cp.read(path, encoding="utf-8") or "channels" not in cp:
            return {}
    except configparser.Error as e:
        print(f"!! {path}: unreadable ({e}) - using CHANNEL_TRADITION only",
              file=sys.stderr)
        return {}
    sec = cp["channels"]
    out = {}
    for key in sec:
        if "." in key:
            continue
        folder = (sec.get(key + ".folder") or "").strip()
        value = (sec.get(key + "." + field) or "").strip()
        if folder and value:
            out[folder] = value
    return out


def properties_traditions(path=CHANNELS_FILE):
    """{folder: tradition} from the `.tradition` lines of channels.properties."""
    return properties_field("tradition", path)


CHANNEL_TRADITION.update(properties_traditions())

# Optional, PROMPT-ONLY refinement of the tradition (since 2026-12-31): the
# `.branch` line of a channel's block, e.g. "Eastern Orthodox". Set it only for
# channels whose arguments are mostly WITHIN their tradition (Orthodox against
# Protestant, Reformed against Catholic), where "Christian perspective" cannot
# tell the speaker's side from the one being rebutted. It is never stored on an
# entry and never shown on the site: `tradition` stays the coarse, displayed
# label, so a finer word here makes no public claim about the channel.
CHANNEL_BRANCH = properties_field("branch")
# Optional `key.style`. "expository": the channel teaches through the Bible
# book by book, so each service has a main passage (see passage.py and 02b).
CHANNEL_STYLE = properties_field("style")


def is_expository(channel):
    """Whether a channel teaches through one main passage per service."""
    return (CHANNEL_STYLE.get(channel) or "").strip().lower() == "expository"


# A title that says the video answers someone else's material. Only words that
# mean answering: "claims", "exposed" and "vs" are left out ("Jesus Claims To
# Be God" is a sermon; "vs" is a debate, a style of its own). Live
# conversations ("Muslim Woman asked Elijah TOUGH Questions") are dialogue,
# not this, and are not matched.
RESPONSE_TITLE_RE = re.compile(
    r"\b(respon(?:d|ds|ding|se|ses)\s+to|response|repl(?:y|ies|ying)\s+to|"
    r"react(?:s|ing|ion)?\b|rebut(?:s|tal|ting)?|debunk(?:s|ed|ing)?|"
    r"refut(?:e|es|ed|ing)|answering|review(?:s|ed|ing)?)\b", re.I)


def video_style(channel, source_file=None):
    """The style a video is read in: the channel's `key.style`, else "response"
    when the title says the video answers someone else, else None.

    The title rule serves channels that answer someone now and then (Bible
    Thinker's "WMSCOG refuted", Apologia's reviews) without calling every video
    an answer. A channel that is mostly answer shows (Alpha & Omega) sets
    `key.style = response` instead: its show titles ("Radio Free Geneva: …")
    rarely say so."""
    style = (CHANNEL_STYLE.get(channel) or "").strip().lower()
    if style:
        return style
    if source_file and RESPONSE_TITLE_RE.search(os.path.basename(source_file)):
        return "response"
    return None


def style_rule(style, persp):
    """Extra prompt rules for a video's style, else "". ``persp`` is the
    perspective phrase (see perspective()). "response" and "dialogue" have
    wording; "expository" works through passage.py instead. A response or
    dialogue video that was diarized (02c) gets 02b's voice-split prompt
    instead of these rules."""
    if style == "dialogue":
        return ("\n- This video is a CONVERSATION between the channel's speaker and someone from "
                "another view (a street or live conversation). The captions do not say who is "
                "talking, and both voices run together in the text. A claim the other person "
                "makes is THEIRS: summarise the channel speaker's answer to it, and name the "
                "claim as the other person's. If you cannot tell who holds a position, set "
                "useful=false rather than guess."
                "\n- Sanity check: a summary in which the speaker argues AGAINST what a "
                f"{persp} speaker holds is almost always the other person's view.")
    if style != "response":
        return ""
    return ("\n- This video may ANSWER someone else: the speaker plays, reads or paraphrases "
            "another person's material (a clip, an article, a caller, an opponent's video or "
            "debate) and then responds. Long stretches of the transcript can be that other "
            "person talking, with nothing to mark where they start or stop. Their claims are "
            "THEIRS, even when they read as the speaker's own words. Summarise the speaker's "
            "ANSWER, naming the view answered as the other person's (\"responding to the claim "
            "that …, the speaker argues …\"). If the text holds only the other person's "
            "material and not the speaker's answer, set useful=false."
            "\n- Sanity check for an answer video: a summary in which the speaker argues "
            f"AGAINST what a {persp} speaker holds is almost always the other person's view. "
            "Look again before writing it."
            "\n- An answer video is not a \"reaction video\" to skip: set useful=true when the "
            "speaker's answer makes a specific argument about specific verses.")
# Tried and dropped (2027-01-01 pilot on reversed Alpha & Omega windows): a
# "voice": "speaker|quoted" field (gemma4 answered "speaker" every time, the
# reversed ones included) and a second call asking whether the summary's
# position fits the channel's (4 of 7 right, contradicting itself on limited
# atonement). The captions carry no speaker labels; a local model cannot tell
# a long played clip from the host. Response channels still need their audit.


def perspective(channel, tradition):
    """The perspective phrase the prompts use: "Christian" or "Christian, Eastern Orthodox"."""
    branch = CHANNEL_BRANCH.get(channel)
    return f"{tradition}, {branch}" if branch else tradition


def branch_rule(channel, tradition):
    """An extra prompt rule for a channel with a branch, else ""."""
    branch = CHANNEL_BRANCH.get(channel)
    if not branch:
        return ""
    return (f"\n- The speaker's position is {branch}, and this channel often answers "
            f"OTHER {tradition} views. The view being rebutted may itself be "
            f"{tradition}: attribute it to its holders, never to the speaker.")

# Bible book name -> API.Bible code
BOOK_CODES = {
    "genesis":"GEN","exodus":"EXO","leviticus":"LEV","numbers":"NUM",
    "deuteronomy":"DEU","joshua":"JOS","judges":"JDG","ruth":"RUT",
    "1samuel":"1SA","2samuel":"2SA","1kings":"1KI","2kings":"2KI",
    "1chronicles":"1CH","2chronicles":"2CH","ezra":"EZR","nehemiah":"NEH",
    "esther":"EST","job":"JOB","psalms":"PSA","psalm":"PSA","proverbs":"PRO",
    "ecclesiastes":"ECC","songofsolomon":"SNG","isaiah":"ISA","jeremiah":"JER",
    "lamentations":"LAM","ezekiel":"EZK","daniel":"DAN","hosea":"HOS",
    "joel":"JOL","amos":"AMO","obadiah":"OBA","jonah":"JON","micah":"MIC",
    "nahum":"NAM","habakkuk":"HAB","zephaniah":"ZEP","haggai":"HAG",
    "zechariah":"ZEC","malachi":"MAL","matthew":"MAT","mark":"MRK",
    "luke":"LUK","john":"JHN","acts":"ACT","romans":"ROM",
    "1corinthians":"1CO","2corinthians":"2CO","galatians":"GAL",
    "ephesians":"EPH","philippians":"PHP","colossians":"COL",
    "1thessalonians":"1TH","2thessalonians":"2TH","1timothy":"1TI",
    "2timothy":"2TI","titus":"TIT","philemon":"PHM","hebrews":"HEB",
    "james":"JAS","1peter":"1PE","2peter":"2PE","1john":"1JN",
    "2john":"2JN","3john":"3JN","jude":"JUD","revelation":"REV",
    # Aliases: alternate English titles and common Hebrew transliterations
    # (channels addressing Jewish audiences often cite Tanakh books by their
    # Hebrew names; resolve_ref silently drops unmapped names otherwise).
    "songofsongs":"SNG","canticles":"SNG","qoheleth":"ECC",
    "bereshit":"GEN","shemot":"EXO","vayikra":"LEV","bamidbar":"NUM",
    "devarim":"DEU","yehoshua":"JOS","shoftim":"JDG",
    "shmuel1":"1SA","1shmuel":"1SA","shmuel2":"2SA","2shmuel":"2SA",
    "melachim1":"1KI","1melachim":"1KI","melachim2":"2KI","2melachim":"2KI",
    "yeshayahu":"ISA","yirmiyahu":"JER","yechezkel":"EZK",
    "hoshea":"HOS","yoel":"JOL","ovadiah":"OBA","yonah":"JON",
    "michah":"MIC","nachum":"NAM","chavakuk":"HAB","tzephaniah":"ZEP",
    "chaggai":"HAG","zechariah":"ZEC","malachi":"MAL",
    "tehillim":"PSA","mishlei":"PRO","iyov":"JOB","shirhashirim":"SNG",
    "eichah":"LAM","kohelet":"ECC","daniyel":"DAN",
    "divreihayamim1":"1CH","1divreihayamim":"1CH",
    "divreihayamim2":"2CH","2divreihayamim":"2CH",
}

QURAN_PATTERN = re.compile(
    r'(?:surah?|quran|chapter)\s*(\d+)[:\.\s]+(\d+)', re.IGNORECASE)

BIBLE_PATTERN = re.compile(
    r'((?:\d\s*)?[A-Za-z]+)\s*(\d+)[:\._]+(\d+)', re.IGNORECASE)


# LDS standard-works book name -> code. These codes MUST equal the <book @code>
# stamped by ingest_bom.py (and consumed by DataSeeder), or a comment won't
# attach to the verse. Lookups normalise to lowercase alphanumerics, so
# "1 Nephi", "1Nephi" and "first nephi" all resolve, and any dash in
# "Joseph Smith-Matthew" is irrelevant.
def _norm(s):
    return re.sub(r"[^a-z0-9]", "", str(s).lower())


LDS_NAME_TO_CODE = {_norm(k): v for k, v in {
    "1 Nephi": "1NE", "first nephi": "1NE",
    "2 Nephi": "2NE", "second nephi": "2NE",
    "Jacob": "JAC", "Enos": "ENO", "Jarom": "JAR", "Omni": "OMN",
    "Words of Mormon": "WOM",
    "Mosiah": "MOS", "Alma": "ALM", "Helaman": "HEL",
    "3 Nephi": "3NE", "third nephi": "3NE",
    "4 Nephi": "4NE", "fourth nephi": "4NE",
    "Mormon": "MRM", "Ether": "ETH", "Moroni": "MNI",
    "Doctrine and Covenants": "DC", "D and C": "DC", "DC": "DC",
    "Moses": "MOSE", "Abraham": "ABR",
    "Joseph Smith Matthew": "JSM", "Joseph Smith History": "JSH",
    "Articles of Faith": "AOF", "Article of Faith": "AOF",
}.items()}

# D&C is matched separately: the "&" defeats the generic book regex, and the
# reference is "section:verse" (chapter number = section number).
DC_PATTERN = re.compile(
    r'(?:d\s*&\s*c|d\s+and\s+c|doctrine\s+(?:and|&)\s+covenants|section)\s*(\d+)[:\.\s]+(\d+)',
    re.IGNORECASE)

SKIP_KEYWORDS = [
    'reaction', 'reacts', 'news', 'breaking', 'piers morgan',
    'andrew tate', 'elon musk', 'candace', 'trending', 'viral',
    'podcast', 'compilation', 'highlights', 'live stream', 'livestream',
    'vlog', 'daily', 'weekly', 'update', 'announcement',
]


def vtt_to_text(vtt_path):
    """Convert VTT file to clean plain text, deduplicating rolling captions."""
    try:
        import webvtt
        seen = set()
        parts = []
        for caption in webvtt.read(vtt_path):
            text = re.sub(r'<[^>]+>', '', caption.text).strip()
            if text and text not in seen:
                seen.add(text)
                parts.append(text)
        return ' '.join(parts)
    except Exception as e:
        print(f"  Warning: could not parse {vtt_path}: {e}")
        return None


def extract_verse_from_filename(filename):
    """
    Try to extract a verse reference from the video filename.
    e.g. 'Does Jesus say to Slay Unbelievers in Luke 19_27'
         -> {'type': 'bible', 'code': 'LUK', 'chapter': 19, 'verse': 27}
    """
    name = os.path.basename(filename).replace('.en.vtt', '').replace('_', ' ')

    # D&C first - the "&" defeats the generic <book> chapter:verse pattern.
    m = DC_PATTERN.search(name)
    if m:
        return {'type': 'lds', 'code': 'DC',
                'chapter': int(m.group(1)), 'verse': int(m.group(2))}

    # Shared "<book> chapter:verse" structure - try the Bible map, then LDS.
    for m in BIBLE_PATTERN.finditer(name):
        book    = _norm(m.group(1))
        chapter = int(m.group(2))
        verse   = int(m.group(3))
        if book in BOOK_CODES:
            return {'type': 'bible', 'code': BOOK_CODES[book], 'chapter': chapter, 'verse': verse}
        if book in LDS_NAME_TO_CODE:
            return {'type': 'lds', 'code': LDS_NAME_TO_CODE[book], 'chapter': chapter, 'verse': verse}

    # Try Quran pattern
    for m in QURAN_PATTERN.finditer(name):
        return {'type': 'quran', 'surah': int(m.group(1)), 'ayah': int(m.group(2))}

    return None


def summarise_argument(client, text, channel, tradition, verse_ref, source_file=None):
    """
    Use Claude to extract the core argument being made about the verse.
    Returns a structured dict or None.
    """
    verse_hint = ""
    if verse_ref:
        if verse_ref['type'] == 'bible':
            verse_hint = (f"The video title references "
                         f"{verse_ref['code']} {verse_ref['chapter']}:{verse_ref['verse']}. ")
        elif verse_ref['type'] == 'quran':
            verse_hint = (f"The video title references "
                         f"Quran {verse_ref['surah']}:{verse_ref['ayah']}. ")
        elif verse_ref['type'] == 'lds':
            verse_hint = (f"The video title references "
                         f"{verse_ref['code']} {verse_ref['chapter']}:{verse_ref['verse']} "
                         f"(Latter-day Saint / LDS scripture). ")

    prompt = f"""You are analysing a transcript from the YouTube channel "{channel}" ({perspective(channel, tradition)} perspective).
{verse_hint}
Extract structured argument data for a religious texts study platform.

TRANSCRIPT (first 3000 chars):
{text[:3000]}

Return ONLY a JSON object with these fields:
{{
  "verse_refs": [
    {{
      "type": "bible" or "quran" or "lds",
      "code": "API.Bible code e.g. LUK, MAT, GEN (bible only)",
      "book": "LDS book name e.g. 1 Nephi, Alma, Doctrine and Covenants, Moses (lds only)",
      "chapter": integer (bible and lds; for the Doctrine and Covenants this is the SECTION number),
      "verse": integer (bible and lds),
      "surah": integer (quran only, omit otherwise),
      "ayah": integer (quran only, omit otherwise)
    }}
  ],
  "argument_summary": "2-3 sentence neutral summary of the argument being made",
  "tradition": "{tradition}",
  "channel": "{channel}",
  "argument_type": "contextual|translation|prophecy|theological|comparative|historical",
  "useful": true or false
}}

Use type "lds" for Latter-day Saint (Mormon) scripture: Book of Mormon books (1 Nephi, 2 Nephi, Jacob, Enos, Jarom, Omni, Words of Mormon, Mosiah, Alma, Helaman, 3 Nephi, 4 Nephi, Mormon, Ether, Moroni); the Doctrine and Covenants (set book="Doctrine and Covenants" and chapter=the section number); and the Pearl of Great Price (Moses, Abraham, Joseph Smith-Matthew, Joseph Smith-History, Articles of Faith). For lds refs set "book" to the book name and leave "code" out.

Set useful=false if this is a reaction video, news commentary, or not substantively about a specific verse argument.{branch_rule(channel, tradition)}{style_rule(video_style(channel, source_file), perspective(channel, tradition))}"""

    try:
        response = client.messages.create(
            model="claude-sonnet-4-20250514",
            max_tokens=600,
            messages=[{"role": "user", "content": prompt}]
        )
        raw = response.content[0].text.strip()
        raw = re.sub(r'^`{3}[a-z]*\n?', '', raw)
        raw = re.sub(r'\n?`{3}$', '', raw)
        result = json.loads(raw)
        # Resolve LDS book names to the stable codes the seeder/reader use: the
        # model returns the book name in "book", we attach the matching code.
        for ref in (result.get("verse_refs") or []):
            if ref.get("type") == "lds" and not ref.get("code"):
                ref["code"] = LDS_NAME_TO_CODE.get(_norm(ref.get("book", "")))
        return result
    except Exception as e:
        print(f"  API error: {e}")
        return None


def main():
    if anthropic is None:
        raise SystemExit("The API extractor needs the anthropic package: pip3 install anthropic")
    client = anthropic.Anthropic()

    results = []
    existing_files = set()

    # Resume from existing output
    if ledger.exists(OUTPUT_FILE):
        ledger.claim(path=OUTPUT_FILE)   # one writer at a time: claim BEFORE loading
        results = ledger.load(OUTPUT_FILE)
        existing_files = {r['source_file'] for r in results}
        print(f"Resuming: {len(existing_files)} already processed")

    processed = skipped = errors = 0

    for channel in sorted(os.listdir(TRANSCRIPTS_DIR)):
        channel_dir = os.path.join(TRANSCRIPTS_DIR, channel)
        if not os.path.isdir(channel_dir) or not ledger.is_channel_dir(channel):
            continue

        tradition = CHANNEL_TRADITION.get(channel, "Unknown")
        # Search recursively to find VTTs in videos/ and streams/ subdirectories
        vtt_files = sorted(glob.glob(os.path.join(channel_dir, "**", "*.vtt"), recursive=True))
        print(f"\n{channel} ({tradition}) - {len(vtt_files)} files")

        for vtt_file in vtt_files:
            rel_path = os.path.relpath(vtt_file, TRANSCRIPTS_DIR)

            if rel_path in existing_files:
                skipped += 1
                continue

            # Quick filter on filename
            if any(kw in os.path.basename(vtt_file).lower() for kw in SKIP_KEYWORDS):
                results.append({'source_file': rel_path, 'useful': False})
                existing_files.add(rel_path)
                skipped += 1
                continue

            verse_ref = extract_verse_from_filename(vtt_file)
            text      = vtt_to_text(vtt_file)

            if not text or len(text) < 200:
                skipped += 1
                continue

            print(f"  {os.path.basename(vtt_file)[:70]}...")
            result = summarise_argument(client, text, channel, tradition, verse_ref,
                                        source_file=rel_path)

            if result:
                result['source_file']         = rel_path
                result['filename_verse_ref']  = verse_ref
                results.append(result)
                existing_files.add(rel_path)
                if result.get('useful'):
                    processed += 1
                    print(f"    [{result.get('argument_type','?')}] "
                          f"{result.get('argument_summary','')[:80]}")
                else:
                    skipped += 1
            else:
                errors += 1

            # Save incrementally every 10 files
            if (processed + skipped + errors) % 10 == 0:
                ledger.save(results, OUTPUT_FILE)

            time.sleep(0.5)

    ledger.save(results, OUTPUT_FILE)

    useful = [r for r in results if r.get('useful')]
    print(f"\nDone. Useful: {len(useful)}, Skipped: {skipped}, Errors: {errors}")
    print(f"Output: {OUTPUT_FILE}")


if __name__ == "__main__":
    main()
