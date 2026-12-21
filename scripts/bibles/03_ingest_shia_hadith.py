#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
r"""
ingest_shia_hadith.py — ingest the Twelver Shia collections (the Four Books and
Nahj al-Balagha) into the BaseX 'religioustext' database, in the same schema and
shape as 03_ingest_hadith.py writes the Sunni collections, so the reader, the
link format (<book>.1.<number>) and the Arabic + English companion pairing work
unchanged.

Source: ThaqalaynData (https://github.com/narmafraz/ThaqalaynData), the data
behind thaqalayn.net, licensed CC0 1.0. Pinned to commit 1eb1df26 (2026-09-07).
It carries, per hadith:
    <book>/<vol>/.../<chapter>/<n>.json     Arabic text, gradings, chapter path
    <book>/<vol>/.../<chapter>/<n>.en.json  English: ai.chunks (a machine
                                            translation, CC0) and the scraped
                                            human translations (Hubeali, Sarwar)
Only the Arabic and the machine translation (ai.chunks) are used: the Hubeali
and Sarwar translations are under their translators' copyright and are NEVER
written to the corpus. The machine translation is labelled as such in the
document's translation name and licence.

Fetch the data first (sparse, ~770 MB, Arabic + English files only):

    git clone --filter=blob:none --no-checkout https://github.com/narmafraz/ThaqalaynData DIR
    cd DIR && git sparse-checkout init --no-cone
    printf '%s\n' '/books/*.json' /books/al-kafi/ /books/man-la-yahduruhu-al-faqih/ \
      /books/tahdhib-al-ahkam/ /books/al-istibsar/ /books/nahj-al-balagha/ \
      '!*.??.json' '*.en.json' '!*.narrators.json' > .git/info/sparse-checkout
    git checkout 1eb1df26994a236eda16939abc640eda2fe3b985

Schema mapping:
    collection           -> <text type="hadith">, hadith-<stem>-ar / -en
    kitab / section /    -> <book code=N> numbered 1.. in the collection's order:
      volume                al-Kafi by its books (kitab), al-Faqih by its sections
                            where a volume has them, else by volume; Tahdhib and
                            al-Istibsar by volume; Nahj al-Balagha by its three
                            parts (sermons, letters, sayings)
    one                  -> <chapter number="1">
    hadith (paragraph    -> <verse number=<ThaqalaynData index, 1..N through the
      in Nahj)              collection> chapterTitle=<the bab> reference=<the
                            thaqalayn.net path, e.g. 5:3:94:1> grade=...>
So a link is <book code>.1.<index>, as for the Sunni collections.

Usage:
    python3 scripts/bibles/03_ingest_shia_hadith.py --data DIR            # all
    python3 scripts/bibles/03_ingest_shia_hadith.py --data DIR --collection al-kafi
    python3 scripts/bibles/03_ingest_shia_hadith.py --data DIR --dry-run  # counts only
    python3 scripts/bibles/03_ingest_shia_hadith.py --list
Repeatable: re-running replaces the documents. Stdlib + curl only.
"""
import argparse
import html
import json
import os
import re
import subprocess
import sys
import tempfile

BASEX = "http://localhost:8984/rest/religioustext"
AUTH = "admin:admin"
NS = "http://religioustext.org/schema/1.0"
REPO = "https://github.com/narmafraz/ThaqalaynData"
COMMIT = "1eb1df26"

#   key (ThaqalaynData book slug), document stem, code (link token stem), display name
COLLECTIONS = [
    ("al-kafi", "kafi", "KAF", "Al-Kafi"),
    ("man-la-yahduruhu-al-faqih", "faqih", "FAQ", "Man La Yahduruhu al-Faqih"),
    ("tahdhib-al-ahkam", "tahdhib", "TAH", "Tahdhib al-Ahkam"),
    ("al-istibsar", "istibsar", "IST", "Al-Istibsar"),
    ("nahj-al-balagha", "nahj", "NAH", "Nahj al-Balagha"),
]

AR_LICENSE = "Public domain — classical Arabic matn (digitised text: ThaqalaynData, CC0 1.0)"
EN_LICENSE = "CC0 1.0 — machine translation (AI) by the Thaqalayn Project (ThaqalaynData)"

SUP = re.compile(r"<sup>[^<]*</sup>")   # Hubeali's honorific marks in titles, e.g. Allah<sup>azwj</sup>
TAG = re.compile(r"<[^>]+>")
SPACE = re.compile(r"\s+")


def clean(text):
    """Plain text: superscript honorific marks removed, other tags dropped (the
    Arabic marks honorifics with <span>), entities decoded, whitespace collapsed."""
    return SPACE.sub(" ", html.unescape(TAG.sub("", SUP.sub("", text)))).strip()


def esc_attr(s):
    return html.escape(str(s), quote=True)


def esc_text(s):
    return html.escape(str(s), quote=False)


class Source:
    def __init__(self, root):
        self.root = os.path.join(root, "books")

    def _file(self, path, suffix=".json"):
        rel = path.split("/books/", 1)[1].replace(":", "/")
        return os.path.join(self.root, rel + suffix)

    def node(self, path):
        with open(self._file(path), encoding="utf-8") as f:
            return json.load(f)["data"]

    def english(self, path):
        """The machine translation's chunks, joined; '' when the hadith has none."""
        p = self._file(path, ".en.json")
        if not os.path.exists(p):
            return ""
        with open(p, encoding="utf-8") as f:
            chunks = (json.load(f).get("ai") or {}).get("chunks") or []
        return clean(" ".join(c for c in chunks if isinstance(c, str)))


def title(titles, lang):
    titles = titles or {}
    other = "ar" if lang == "en" else "en"
    return clean(titles.get(lang) or titles.get(other) or "")


def arabic(verse):
    """The chain of narrators, which the data holds apart, then the text: whole, as
    the Sunni collections' Arabic and the English translation give it."""
    chain = "".join(p.get("text", "") for p in (verse.get("narrator_chain") or {}).get("parts") or [])
    return clean(chain + " " + "".join(verse.get("text") or []))


def grade_str(gradings):
    """"Allamah Baqir al-Majlisi: <span> موثق </span> - Mir'at al 'Uqul (4/358)" ->
    "Allamah Baqir al-Majlisi: موثق - Mir'at al 'Uqul (4/358)"."""
    return "; ".join(clean(g) for g in (gradings or []) if isinstance(g, str) and clean(g))


def collect(src, key):
    """Every hadith of a collection, in order, as dicts with the book it is filed
    under (the grouping above), its chapter titles and the texts."""
    groups = []          # titles of every candidate book, in order
    hadith = []

    def walk(path, group, depth):
        d = src.node(path)
        for c in d.get("chapters") or []:
            if c.get("verse_count", 1) == 0:
                continue  # an empty chapter has no file of its own
            # the book a hadith is filed under: the innermost Book (kitab) or
            # Section, else the volume (or Nahj's part) at the top
            if c.get("part_type") in ("Book", "Section") or depth == 0:
                groups.append(c.get("titles") or {})
                walk(c["path"], len(groups) - 1, depth + 1)
            else:
                walk(c["path"], group, depth + 1)
        refs = [r for r in d.get("verse_refs") or [] if "path" in r]   # skip inline headings
        for r in refs:
            v = src.node(r["path"])["verse"]
            hadith.append({
                "index": int(v["index"]),
                "book": group,
                "chapter": d.get("titles") or {},
                "ref": v["path"].split(":", 1)[1],
                "ar": arabic(v),
                "en": src.english(r["path"]),
                "grade": grade_str(v.get("gradings")),
            })

    walk(f"/books/{key}", None, 0)
    # number the books that hold hadith 1..N (a volume that only holds books drops out)
    used = sorted({h["book"] for h in hadith})
    code_of = {g: n for n, g in enumerate(used, start=1)}
    for h in hadith:
        h["book"] = code_of[h["book"]]
    return [groups[g] for g in used], hadith


def build_xml(lang, doc_id, translation, abbr, license_, source, base_text, groups, hadith):
    rows = [h for h in hadith if h[lang]]
    out = ['<?xml version="1.0" encoding="UTF-8"?>']
    base_attr = f' baseText="{esc_attr(base_text)}"' if base_text else ""
    direction = "rtl" if lang == "ar" else "ltr"
    out.append(
        f'<text xmlns="{NS}" id="{esc_attr(doc_id)}" type="hadith" lang="{lang}"'
        f' translation="{esc_attr(translation)}" abbreviation="{esc_attr(abbr)}"'
        f' direction="{direction}" license="{esc_attr(license_)}"'
        f' source="{esc_attr(source)}"{base_attr} totalVerses="{len(rows)}">'
    )
    for code, titles in enumerate(groups, start=1):
        mine = [h for h in rows if h["book"] == code]
        if not mine:
            continue
        name = title(titles, lang) or f"Book {code}"
        out.append(f'  <book name="{esc_attr(name)}" code="{code}" canonicalOrder="{code}">')
        out.append(f'    <chapter number="1" title="{esc_attr(name)}">')
        for h in mine:
            grade = f' grade="{esc_attr(h["grade"])}"' if h["grade"] else ""
            chap = title(h["chapter"], lang)
            chap_attr = f' chapterTitle="{esc_attr(chap)}"' if chap else ""
            out.append(
                f'      <verse number="{h["index"]}" bookName="{esc_attr(name)}" chapterNumber="1"'
                f'{chap_attr} globalCanonicalSeq="{h["index"]}" reference="{esc_attr(h["ref"])}"'
                f'{grade}>{esc_text(h[lang])}</verse>'
            )
        out.append("    </chapter>")
        out.append("  </book>")
    out.append("</text>")
    return "\n".join(out), len(rows)


def put_doc(doc_id, xml):
    """BaseX writes go through curl, never RestTemplate (it corrupts the prolog)."""
    with tempfile.NamedTemporaryFile("w", suffix=".xml", encoding="utf-8", delete=False) as f:
        f.write(xml)
        tmp = f.name
    try:
        r = subprocess.run(
            ["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", "-u", AUTH,
             "-X", "PUT", "-H", "Content-Type: application/xml",
             "--data-binary", f"@{tmp}", f"{BASEX}/{doc_id}.xml"],
            capture_output=True, text=True, timeout=600)
        return r.stdout.strip()
    finally:
        os.unlink(tmp)


def ingest(src, key, stem, code, display, dry_run):
    print(f"\n{display}  ({key})")
    groups, hadith = collect(src, key)
    indices = [h["index"] for h in hadith]
    if len(set(indices)) != len(indices):
        raise SystemExit(f"  {key}: hadith numbers repeat; refusing to write")
    ar_id, en_id = f"hadith-{stem}-ar", f"hadith-{stem}-en"
    source = f"{REPO} @ {COMMIT}, books/{key}"
    docs = [
        ("ar", ar_id, f"{display} (Arabic)", f"{code}-AR", AR_LICENSE, ""),
        ("en", en_id, f"{display} (English, machine translation)", f"{code}-EN", EN_LICENSE, ar_id),
    ]
    for lang, doc_id, trans, abbr, lic, base in docs:
        xml, n = build_xml(lang, doc_id, trans, abbr, lic, source, base, groups, hadith)
        if dry_run:
            print(f"  {doc_id}: {len(groups)} books, {n} hadith, {len(xml) // 1024} KB (dry run)")
            if lang == "en":
                for c, t in enumerate(groups, start=1):
                    print(f"    {c:3d} {title(t, 'en')[:70]}")
        else:
            print(f"  PUT {doc_id}: HTTP {put_doc(doc_id, xml)}  ({len(groups)} books, {n} hadith)")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--data", help="the ThaqalaynData checkout")
    ap.add_argument("--collection", help="one book slug (see --list)")
    ap.add_argument("--dry-run", action="store_true", help="build and count, write nothing")
    ap.add_argument("--list", action="store_true")
    a = ap.parse_args()
    if a.list:
        for key, stem, code, display in COLLECTIONS:
            print(f"  {key:28s} {stem:9s} {code:4s} {display}")
        return
    if not a.data:
        ap.error("--data is required")
    chosen = [c for c in COLLECTIONS if not a.collection or c[0] == a.collection]
    if not chosen:
        raise SystemExit(f"Unknown collection '{a.collection}'. Use --list.")
    src = Source(a.data)
    for key, stem, code, display in chosen:
        ingest(src, key, stem, code, display, a.dry_run)
    print("\nDone.")


if __name__ == "__main__":
    sys.exit(main())
