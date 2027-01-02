#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
02b_extract_anchored_ollama.py — verse-anchored, whole-transcript extraction.

The problem this fixes
----------------------
02_extract_arguments.py and its Ollama twin both send the model `text[:3000]`
— the first 3000 characters and nothing else. Median transcript is ~5k chars
but the mean is ~24k and p90 is ~74k, so on a long debate the model was
summarising the introduction. It shows in the ledger: 46% of "useful" entries
carry no verse ref at all, and the whole corpus yielded ~0.39 refs per video.

The approach
------------
Scan the WHOLE transcript with verse_scan (pure regex, no model), cluster the
citations into windows, and send only those windows to the model. Windows whose
citations are all chapter-only are dropped before the call (they cannot seed —
see verse_level), which removes 41% of them. Measured over a 500-video random
sample: ~1.24 model calls per video for ~5.5x the SEEDABLE verse refs. A blind
chunked sweep would cost ~8-10x for the same coverage.

Two further wins fall out of anchoring:
  * The scanner's refs are regex-verified, so they are used as the AUTHORITATIVE
    verse_refs. The model no longer has to map book names to codes (the step
    that silently dropped refs in the old path); it only writes the summary.
  * Every window carries a timestamp, so each argument gets a &t= deep link
    straight to the moment it is made.

Additive by construction
------------------------
Existing entries are never read, rewritten or re-minted. New entries carry
"pass": "anchored" and that marker is the resume key, so this can run alongside
the nightly job without touching a single existing permalink. mint_comment_id
keys on (video, refs, summary), so a new argument from an already-processed
video naturally gets its own id.

Usage:
  python3 02b_extract_anchored_ollama.py --limit 20        # smoke test
  python3 02b_extract_anchored_ollama.py --only-zero-ref   # the 8,951 backlog
  python3 02b_extract_anchored_ollama.py --channels "Apologia Studios"
  python3 02b_extract_anchored_ollama.py --dry-run         # scan only, no model
"""
import argparse
import glob
import importlib
import json
import os
import re
import signal
import sys
import time
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

ea = importlib.import_module("02_extract_arguments")
oll = importlib.import_module("02_extract_arguments_ollama")
import verse_scan as vs
import ledger
import passage as psg
import speakers as spk
from comment_id import mint_comment_id

OLLAMA_URL = os.environ.get("OLLAMA_URL", "http://localhost:11434/api/chat")
OLLAMA_MODEL = os.environ.get("OLLAMA_MODEL", "gemma4:latest")

TRANSCRIPTS_DIR = ea.TRANSCRIPTS_DIR
OUTPUT_FILE = ea.OUTPUT_FILE
VIDEO_ID_RE = re.compile(r"\[([A-Za-z0-9_-]{11})\]")

PASS_NAME = "anchored"
# A response video's window text runs this many window-widths past its last
# citation (an ordinary one runs one). 3 x 1500 chars is about three minutes of
# speech; the whole window still fits the 8192-token context with room to spare.
RESPONSE_TAIL_FACTOR = 3
# Styles whose videos can carry voice labels from the audio (02c, speakers.py)
# and get the wider window.
VOICE_STYLES = ("response", "dialogue")

_STOP = False


def _request_stop(signum, frame):
    global _STOP
    _STOP = True


signal.signal(signal.SIGTERM, _request_stop)
signal.signal(signal.SIGINT, _request_stop)


def ref_label(ref):
    """Human-readable citation, for the prompt hint."""
    if ref["type"] == "quran":
        a = ref.get("ayah", 0)
        return f"Qur'an {ref['surah']}:{a}" if a else f"Qur'an surah {ref['surah']}"
    v = ref.get("verse", 0)
    base = f"{ref['code']} {ref['chapter']}"
    return f"{base}:{v}" if v else base


# Scan order, highest priority first (the maintainer's list, by YouTube handle).
# Channels not listed run afterwards, alphabetically.
CHANNEL_PRIORITY = [
    "PfanderFilms",                  # @pfanderfilms - Jay Smith. Outreach wants
                                     #   BOTH his arguments and the eight riwayat
                                     #   showcase (docs/outreach-pfanderfilms-draft.md),
                                     #   so the mail waits on this extraction.
                                     #   863 transcripts, none anchored.
    "The Jay Smith Show",            # @thejaysmithshow - the same man, 103 more
    "Elijah Johnson Apologetics",    # @Eliapologetics - held from contact until
                                     #   a clean anchored re-extraction exists
                                     #   (docs/argument-analysis-queue.md)
    "Calvary Chapel Helsinki",       # @calvarychapelhelsinki - expository: each
                                     #   service's main passage (passage.py) plus
                                     #   the whole sermon, 310 transcripts
    "Belle Liu",                  # @BelleLiuApologetics - held from contact
                                     #   until a clean anchored re-extraction
                                     #   exists (docs/argument-analysis-queue.md)
    "Bob of Speaker's Corner",       # @btbsoco
    "ONE FOR ISRAEL Ministry",       # @ONEFORISRAEL
    "SO BE IT",                      # @SOBEIT32AD
    "GodLogic Apologetics",          # @GodLogicApologetics
    "Apologetics Roadshow",          # @apologeticsroadshow
    "Alpha & Omega Ministries",      # @AominOrg
    "Apologia Studios",              # @ApologiaStudios
    "Bible Thinker",                 # @MikeWinger
    "Cross Examined",                # @CrossExamined
    "One God One Truth HQ",          # @OneGodOneTruthHQ
    "Maybe God Podcast",             # @MaybeGodPodcast
    "Christ Over ALL",               # @ChristOverAll-1
    "Theological Apologia",          # @Theologicalapologia
    "DCCI Ministries",               # @DCCIMinistries
    "Towards Eternity",              # @TowardsEternity
    "Pointing To JesusChrist",       # @PointingtoJesusChrist
    "JihadWatchVideo",               # @JihadWatchVideo
    "Modern Day Debate",             # @ModernDayDebate
    "Jay Dyer",                      # @JayDyer
    "Hatun Tash DCCI Ministries",    # @HatunTashDCCIMinistries
    "Mohammed Hijab",                # @MohammedHijab
    "Ali Dawah",                     # @AliDawah
    "DUS Dawah",                     # @DUSDawah
    "DawahWise",                     # @DawahWise
    "Let the Quran Speak",           # @QuranSpeaks
    "Dr Zakir Naik",                 # @Drzakirchannel
    "The Crucible",                  # @The_Crucible
    "Israel Advocacy",               # @Israel_Advocacy
    "Raymond Ibrahim",               # @RaymondIbrahim-HW
    "Vlad Savchuk",                  # @vladhungrygen
]


def priority_order(channels):
    rank = {c: i for i, c in enumerate(CHANNEL_PRIORITY)}
    return sorted(channels, key=lambda c: (rank.get(c, len(rank)), c))


def build_window_prompt(window, channel, tradition, main_passage=None, style=None):
    """Prompt for ONE window. The refs are already known and verified, so the
    model is asked for the argument, not for the citation. ``main_passage`` is
    the service's main text on an expository channel (passage.py), else None;
    ``style`` is the video's style (ea.video_style), else None."""
    cites = ", ".join(ref_label(r) for r in window["refs"])
    mm, ss = divmod(int(window["start_s"]), 60)
    persp = ea.perspective(channel, tradition)
    context = ""
    if main_passage:
        context = (f"\nThis service teaches through {psg.label(main_passage)}, read aloud as its main "
                   f"text. If the excerpt explains part of that passage, summarise the point it draws "
                   f"from it; a passage cited along the way is summarised as support for that teaching.\n")
    return f"""You are analysing an excerpt from the YouTube channel "{channel}" ({persp} perspective).
{context}
This excerpt begins at {mm}:{ss:02d} and is the part of the video where these scriptures are cited: {cites}

EXCERPT:
{window['text']}

Return ONLY a JSON object with exactly these fields:
{{
  "argument_summary": "2-3 sentence neutral summary of the specific scriptural argument made in THIS excerpt",
  "argument_type": "contextual|translation|prophecy|theological|comparative|historical",
  "useful": true
}}

Rules:
- Summarise ONLY the argument made in this excerpt, not the video as a whole.
- The summary must describe the SPEAKER'S OWN argument. Speakers often quote a verse, an opposing view, or another tradition's claim in order to respond to it — attribute such material as quoted/contested ("the speaker argues against the claim that…"), NEVER as the speaker's own assertion. Sanity check: the speaker argues from a {persp} perspective.
  Example: a transcript quotes "according to the Quran, Christians call Jesus the son of God because they imitate the pagans" and the speaker then rebuts it with Gospel witnesses.
  WRONG summary: "The speaker argues that Christians call Jesus the son of God because they are imitating pagans."
  RIGHT summary: "Responding to Surah 9:30's charge that Christians imitate pagans, the speaker argues Jesus is called the Son of God because Gospel witnesses identified him as such."
- Name the cited scripture in the summary where it reads naturally.
- Set useful=false if the excerpt merely mentions the reference in passing (a reading, a list of citations, an aside) without making an argument about it.{ea.branch_rule(channel, tradition)}{ea.style_rule(style, persp)}"""


def build_voiced_prompt(window, channel, tradition):
    """Prompt for a window whose text is labelled by voice (speakers.py): the
    host's words and the material being answered go in as two SEPARATE blocks.
    Inline labels alone were ignored by the model; separate blocks fixed every
    reversed window in the 2027-01-01 pilot."""
    host, other = spk.split_text(window["text"])
    cites = ", ".join(ref_label(r) for r in window["refs"])
    mm, ss = divmod(int(window["start_s"]), 60)
    persp = ea.perspective(channel, tradition)
    return f"""You are analysing an excerpt from the YouTube channel "{channel}" ({persp} perspective). The audio was split by voice, so the two blocks below are DIFFERENT PEOPLE.

The excerpt begins at {mm}:{ss:02d}. Scriptures cited in it: {cites}

THE HOST'S OWN WORDS (the channel's speaker):
{host or '(none)'}

MATERIAL THE HOST IS ANSWERING (a played clip, a caller or the person the host is talking with; NOT the host's view):
{other or '(none)'}

Return ONLY a JSON object with exactly these fields:
{{
  "argument_summary": "2-3 sentence neutral summary of the HOST'S argument about the cited scripture, naming any view answered as the other person's",
  "argument_type": "contextual|translation|prophecy|theological|comparative|historical",
  "useful": true
}}

Rules:
- Only the first block is the host. Everything in the second block belongs to someone else: describe it as the view the speaker answers ("responding to the claim that …, the speaker argues …"), never as the speaker's argument.
- In the summary call the host "the speaker" (never "the host"), and the other person "the other person", "a caller" or by the view they hold.
- Name the cited scripture in the summary where it reads naturally.
- If the host's own words make no argument about the cited scripture (they only introduce, read or react), set useful=false.{ea.branch_rule(channel, tradition)}"""


def ollama_window(window, channel, tradition, model, timeout=300, main_passage=None, style=None,
                  voiced=False):
    """Call the local model for one window. Returns dict or None."""
    prompt = (build_voiced_prompt(window, channel, tradition) if voiced
              else build_window_prompt(window, channel, tradition, main_passage, style))
    body = json.dumps({
        "model": model,
        "messages": [{"role": "user", "content": prompt}],
        "format": "json",
        "stream": False,
        "options": {"temperature": 0, "num_ctx": 8192},
    }).encode()

    for attempt in (1, 2):
        try:
            req = urllib.request.Request(
                OLLAMA_URL, data=body, headers={"Content-Type": "application/json"})
            resp = json.load(urllib.request.urlopen(req, timeout=timeout))
            raw = (resp.get("message") or {}).get("content", "").strip()
            if not raw:
                continue
            return json.loads(raw)
        except Exception as e:
            if attempt == 2:
                print(f"    ollama/parse error: {e}")
                return None
            time.sleep(1)
    return None


def verse_level(refs):
    """Only the refs that name an actual verse.

    A chapter-only citation ("Romans 9", no verse) is a fine ANCHOR — it tells
    us where in the transcript the discussion happens — but it cannot seed a
    comment: DataSeeder.addLedgerRefs drops any ref with verse == 0 (and any
    Qur'an ref with ayah == 0), so emitting them would create comments that
    attach to nothing. They locate the window; they do not leave it.
    """
    return [r for r in refs if (r.get("verse") or r.get("ayah") or 0) > 0]


def to_entry(window, res, rel, channel, tradition, video_url, index):
    """Build an arguments.json entry from a window + the model's summary.

    verse_refs come from the SCANNER, not the model: they were matched by regex
    against a known book table, so they are already valid codes. This is the
    step that used to lose refs when the model invented or misspelled a name.
    """
    link = f"{video_url}&t={window['start_s']}s" if video_url else None

    refs = []
    for r in verse_level(window["refs"]):
        if r["type"] == "quran":
            ref = {"type": "quran", "surah": r["surah"], "ayah": r["ayah"]}
        else:
            ref = {"type": r["type"], "code": r["code"],
                   "chapter": r["chapter"], "verse": r["verse"]}
        # timecode_s / video_link live on the REF, not the entry: that is the
        # shape 03_enrich_arguments writes and the only one DataSeeder reads
        # (it calls vr.get("video_link") per reference). Putting the link on
        # the entry alone would silently lose every deep link at seed time.
        ref["timecode_s"] = window["start_s"]
        if link:
            ref["video_link"] = link
        refs.append(ref)

    entry = {
        "source_file": rel,
        "pass": PASS_NAME,
        "window_index": index,
        "timestamp_s": window["start_s"],
        "verse_refs": refs,
        "argument_summary": (res.get("argument_summary") or "").strip(),
        "argument_type": res.get("argument_type", ""),
        "tradition": tradition,
        "channel": channel,
        "useful": bool(res.get("useful")),
    }
    if video_url:
        entry["video_url"] = video_url
        entry["video_link"] = link
    if refs and entry["argument_summary"]:
        entry["id"] = mint_comment_id(entry)
    return entry


def passage_entry(p, res, rel, channel, tradition, video_url, start_s):
    """The ledger entry for a service's main passage: one comment on every verse
    of it, linked to where the reading starts. Same shape as to_entry's."""
    link = f"{video_url}&t={start_s}s" if video_url else None
    refs = []
    for ch, v in psg.expand(p):
        ref = {"type": "bible", "code": p["code"], "chapter": ch, "verse": v,
               "timecode_s": start_s}
        if link:
            ref["video_link"] = link
        refs.append(ref)
    entry = {
        "source_file": rel,
        "pass": psg.PASS_NAME,
        "passage": p,
        "timestamp_s": start_s,
        "verse_refs": refs,
        "argument_summary": (res.get("argument_summary") or "").strip(),
        "argument_type": res.get("argument_type", ""),
        "tradition": tradition,
        "channel": channel,
        "useful": bool(res.get("useful")),
    }
    if video_url:
        entry["video_url"] = video_url
        entry["video_link"] = link
    if refs and entry["argument_summary"]:
        entry["id"] = mint_comment_id(entry)
    return entry


def find_passage(vtt, cues, windows, channel, model, dry_run):
    """The service's main passage: from the title, else (not in a dry run) from
    the model. Returns (passage or None, model_calls)."""
    p = psg.from_title(vtt)
    if p or dry_run or not windows:
        return p, 0
    return psg.from_model(windows, channel, psg.title_of(vtt), model), 1


CMT_PREFIX_RE = re.compile(r"cmt_[0-9a-f]{8}")


def referenced_ids():
    """Every comment id (first 12 chars, "cmt_" + 8 hex) that the docs or the app
    link to: outreach mails, audits, topics. --revoice never removes one of
    these, so no link anyone was sent or reads stops working."""
    repo = os.path.dirname(TRANSCRIPTS_DIR)
    out = set()
    for top in ("docs", os.path.join("app", "src", "main", "resources")):
        for dirpath, _, files in os.walk(os.path.join(repo, top)):
            for name in files:
                if name.endswith((".md", ".properties", ".json", ".html", ".tsv", ".txt")):
                    try:
                        with open(os.path.join(dirpath, name), encoding="utf-8", errors="ignore") as f:
                            out.update(CMT_PREFIX_RE.findall(f.read()))
                    except OSError:
                        pass
    return out


def load_ledger_from(path):
    return ledger.load(path)


def save_ledger(results):
    # OUTPUT_FILE is the shard directory, or a single .json file for --output pilots.
    ledger.save(results, OUTPUT_FILE)


def main():
    ap = argparse.ArgumentParser(description="Verse-anchored whole-transcript extraction.")
    ap.add_argument("--channels", help="comma-separated channel folder names (default: all)")
    ap.add_argument("--limit", type=int, default=0, help="stop after N model calls")
    ap.add_argument("--model", default=OLLAMA_MODEL)
    ap.add_argument("--only-zero-ref", action="store_true",
                    help="only videos whose existing entry is useful but ref-less")
    ap.add_argument("--dry-run", action="store_true",
                    help="scan and report windows; make no model calls and write nothing")
    ap.add_argument("--output", help="write to this single .json file instead of the ledger "
                                     "(pilot runs, so the live ledger and the "
                                     "nightly job cannot collide)")
    ap.add_argument("--window-chars", type=int, default=1500)
    ap.add_argument("--max-windows", type=int, default=60,
                    help="per-video cap, so one 5-hour stream cannot eat a night. "
                         "40 clipped the marquee long-form debates (Brown vs Rabbi, "
                         "Wood vs O'Connor); 60 covers them.")
    ap.add_argument("--revoice", action="store_true",
                    help="re-extract videos that now have voice labels (02c) but whose "
                         "anchored entries were made without them: their old anchored "
                         "entries are replaced, except any id the docs or app link to. "
                         "First-pass entries are kept. Videos not yet labelled are left "
                         "for a later run.")
    ap.add_argument("--allow-chapter-only", action="store_true",
                    help="also process windows whose citations name no verse. They "
                         "cannot seed (DataSeeder drops verse==0), so this is for "
                         "diagnostics, not production runs.")
    args = ap.parse_args()

    only = {c.strip() for c in args.channels.split(",")} if args.channels else None

    # A pilot reads the real ledger (so resume and --only-zero-ref work against
    # real data) but writes somewhere else entirely.
    global OUTPUT_FILE
    read_from = OUTPUT_FILE
    if args.output:
        OUTPUT_FILE = os.path.abspath(args.output)
        print(f"Writing to {OUTPUT_FILE} (reading ledger from {read_from})")

    if not args.dry_run:
        ledger.claim(path=OUTPUT_FILE)   # one writer at a time: claim BEFORE loading
    results = load_ledger_from(read_from)
    done = {r["source_file"] for r in results
            if r.get("pass") == PASS_NAME and "source_file" in r}
    passage_done = {r["source_file"]: r.get("passage") for r in results
                    if r.get("pass") == psg.PASS_NAME and "source_file" in r}
    print(f"Ledger: {len(results)} entries | already anchored: {len(done)} files")
    if args.revoice:
        revoiced = {r["source_file"] for r in results
                    if r.get("pass") == PASS_NAME and r.get("voices") and "source_file" in r}
        protected = referenced_ids()
        replaced = kept_linked = 0
        print(f"--revoice: {len(revoiced)} files already re-voiced | "
              f"{len(protected)} linked ids protected")

    targets = None
    if args.only_zero_ref:
        targets = {r["source_file"] for r in results
                   if r.get("pass") != PASS_NAME
                   and r.get("useful") and not r.get("verse_refs")}
        print(f"--only-zero-ref: {len(targets)} candidate files")

    calls = new_entries = scanned = no_anchor = chapter_only = 0

    for channel in priority_order(os.listdir(TRANSCRIPTS_DIR)):
        cdir = os.path.join(TRANSCRIPTS_DIR, channel)
        if not os.path.isdir(cdir) or not ledger.is_channel_dir(channel):
            continue
        if only and channel not in only:
            continue
        tradition = ea.CHANNEL_TRADITION.get(channel, "Unknown")
        if tradition == "Unknown":
            # The prompt states the tradition twice, and one of those is the
            # anti-inversion sanity check. "Unknown" disables it, so say so
            # loudly rather than letting a whole channel through degraded.
            print(f"  !! {channel}: no tradition (no .tradition line in "
                  f"channels.properties, no CHANNEL_TRADITION entry) - the "
                  f"anti-inversion sanity check is DISABLED for every window "
                  f"below. Set key.tradition in channels.properties first.",
                  flush=True)
        vtts = sorted(glob.glob(os.path.join(cdir, "**", "*.vtt"), recursive=True))

        # Same bare/[id] duplicate rule as the Ollama extractor: keep the [id]
        # variant (it carries the id the YouTube link needs) and drop its twin.
        id_twin_bare = {re.sub(r"\s*\[[A-Za-z0-9_-]{11}\]", "", v)
                        for v in vtts if VIDEO_ID_RE.search(os.path.basename(v))}
        vtts = [v for v in vtts
                if VIDEO_ID_RE.search(os.path.basename(v)) or v not in id_twin_bare]

        expository = ea.is_expository(channel)
        printed = False
        for vtt in vtts:
            rel = os.path.relpath(vtt, TRANSCRIPTS_DIR)
            style = ea.video_style(channel, rel)
            if args.revoice:
                # Only labelled videos not yet re-voiced; the labelling itself
                # (02c) is checked just below, once the cues are read.
                if style not in VOICE_STYLES or rel in revoiced:
                    continue
            elif rel in done and (not expository or rel in passage_done):
                continue
            if targets is not None and rel not in targets:
                continue

            cues = vs.parse_vtt(vtt)
            # Voice labels from the audio (02c + speakers.py), when this video was
            # diarized and its channel's host voice is known.
            voiced = False
            if style in VOICE_STYLES:
                vm = VIDEO_ID_RE.search(os.path.basename(vtt))
                data = spk.load(channel, vm.group(1)) if vm else None
                hosts = spk.host_speakers(data, spk.host_refs(channel))
                if hosts:
                    cues = spk.labelled_cues(cues, data, hosts)
                    voiced = True
            if args.revoice:
                if not voiced:
                    continue
                # Drop this video's unlabelled anchored entries, keeping any id the
                # docs or app link to; first-pass entries are not touched.
                before = len(results)
                keep = []
                for e in results:
                    if (e.get("source_file") == rel and e.get("pass") == PASS_NAME
                            and not e.get("voices")):
                        if (e.get("id") or "")[:12] in protected:
                            kept_linked += 1
                            keep.append(e)
                        continue
                    keep.append(e)
                replaced += before - len(keep)
                results[:] = keep
                done.discard(rel)
            # An answer video's window runs on past the citation: the citation is
            # often the other person's, and the speaker's answer comes after it.
            windows = vs.scan_cues(cues, window_chars=args.window_chars,
                                   max_windows=args.max_windows,
                                   tail_chars=args.window_chars * RESPONSE_TAIL_FACTOR
                                   if style in VOICE_STYLES else None)

            # An expository service's main passage comes first: its own comment,
            # and the context every window below is read in. Written once per
            # file (a "no_passage" marker when there is none), so a restart
            # neither repeats the model call nor duplicates the comment.
            main_passage = passage_done.get(rel)
            if expository and rel not in passage_done:
                main_passage, n = find_passage(vtt, cues, windows, channel,
                                               args.model, args.dry_run)
                calls += n
                if args.dry_run:
                    print(f"  passage: {psg.label(main_passage) if main_passage else '— (model in a real run)'}"
                          f"  ← {psg.title_of(vtt)[:60]}")
                elif main_passage:
                    start_s, text = psg.reading_text(cues, main_passage)
                    res = psg.ollama_json(psg.summary_prompt(
                        text, main_passage, channel, ea.perspective(channel, tradition),
                        ea.branch_rule(channel, tradition)), args.model)
                    calls += 1
                    entry = passage_entry(main_passage, res or {}, rel, channel, tradition,
                                          oll.video_url_from(vtt), start_s)
                    if res and entry["argument_summary"]:
                        results.append(entry)
                        new_entries += 1
                        print(f"  passage {psg.label(main_passage)} ({main_passage['source']}) "
                              f"t={start_s}s useful={entry['useful']} {entry['argument_summary'][:60]}")
                    else:
                        results.append({"source_file": rel, "pass": psg.PASS_NAME,
                                        "useful": False, "passage": main_passage,
                                        "no_summary": True})
                    passage_done[rel] = main_passage
                else:
                    results.append({"source_file": rel, "pass": psg.PASS_NAME,
                                    "useful": False, "no_passage": True})
                    passage_done[rel] = None
                if _STOP:
                    save_ledger(results)
                    print("\nPause requested — saved cleanly.")
                    return _summary(scanned, no_anchor, chapter_only, calls, new_entries, args.dry_run)
            if rel in done:
                continue
            scanned += 1
            if not windows:
                # Sentinel: a scanned file with no citations. Without this the
                # 60% of videos that cite nothing would be re-scanned on every
                # restart. Mirrors the skip-ledger style of the Ollama pass.
                no_anchor += 1
                if not args.dry_run:
                    marker = {"source_file": rel, "pass": PASS_NAME,
                              "useful": False, "no_anchors": True}
                    if voiced:
                        marker["voices"] = True
                    results.append(marker)
                    done.add(rel)
                continue

            if not printed:
                print(f"\n{channel} ({tradition})")
                printed = True
            print(f"  {os.path.basename(vtt)[:66]} — {len(windows)} window(s)")

            if args.dry_run:
                for w in windows:
                    print(f"      t={w['start_s']:6d}s  "
                          f"{', '.join(ref_label(r) for r in w['refs'])[:88]}")
                continue

            video_url = oll.video_url_from(vtt)
            file_skipped = 0
            file_entries = 0
            for i, w in enumerate(windows):
                # A window whose citations are all chapter-only cannot produce a
                # seedable entry, so it is not worth a model call. Measured on a
                # 500-video sample this skips 41% of windows.
                if not args.allow_chapter_only and not verse_level(w["refs"]):
                    chapter_only += 1
                    file_skipped += 1
                    continue
                res = ollama_window(w, channel, tradition, args.model,
                                    main_passage=main_passage, style=style, voiced=voiced)
                calls += 1
                if not res:
                    continue
                entry = to_entry(w, res, rel, channel, tradition, video_url, i)
                if not entry["argument_summary"]:
                    continue
                if voiced:
                    entry["voices"] = True   # summarised from voice-split text
                results.append(entry)
                new_entries += 1
                file_entries += 1
                if entry["useful"]:
                    print(f"    [{entry.get('argument_type','?')}] t={w['start_s']}s "
                          f"refs={len(entry['verse_refs'])} "
                          f"{entry['argument_summary'][:64]}")

                # A re-voice run finishes the video it is on: its old entries are
                # already gone, so stopping mid-video would lose the rest of them.
                if (_STOP and not args.revoice) or (args.limit and calls >= args.limit):
                    break

            if file_skipped == len(windows) or (voiced and not file_entries):
                # No entry was written (every window chapter-only, or none came
                # back). Without a sentinel the file stays "pending" forever:
                # the nightly wrapper never leaves its channel and the file is
                # re-scanned every night.
                marker = {"source_file": rel, "pass": PASS_NAME,
                          "useful": False, "no_anchors": True}
                if file_skipped == len(windows):
                    marker["chapter_only"] = True
                if voiced:
                    marker["voices"] = True
                results.append(marker)
            done.add(rel)
            if new_entries and new_entries % 10 == 0:
                save_ledger(results)
            if _STOP:
                save_ledger(results)
                print("\nPause requested — saved cleanly.")
                return _summary(scanned, no_anchor, chapter_only, calls, new_entries, args.dry_run)
            if args.limit and calls >= args.limit:
                save_ledger(results)
                print(f"\n--limit {args.limit} reached.")
                return _summary(scanned, no_anchor, chapter_only, calls, new_entries, args.dry_run)

    if not args.dry_run:
        save_ledger(results)
    if args.revoice:
        print(f"--revoice: {replaced} unlabelled anchored entries replaced, "
              f"{kept_linked} kept because the docs or app link them")
    _summary(scanned, no_anchor, chapter_only, calls, new_entries, args.dry_run)


def _summary(scanned, no_anchor, chapter_only, calls, new_entries, dry_run=False):
    print(f"\nScanned {scanned} files | {no_anchor} with no citations | "
          f"{chapter_only} windows skipped (chapter-only) | "
          f"{calls} model calls | {new_entries} new entries")
    # Under --dry-run nothing is written at all, so naming an output file here
    # would claim a write that never happened.
    if dry_run:
        print("Dry run — nothing written.")
    else:
        print(f"Output: {OUTPUT_FILE}")


if __name__ == "__main__":
    main()
