#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""
10_patch_rvr09_poetry.py — restore the poetic half-lines missing from RVR09.

The RVR09 document came from the wldeh/bible-api clone (bibles/es-rv09, itself
scraped from bible.com 149). That scrape kept only the FIRST line of a verse
set as poetry: Psalm 2:7 is "Yo publicaré el decreto:" and stops. About 5,000
verses are cut (Psalms, Job, Proverbs, Song, Lamentations, and poetic
quotations elsewhere, e.g. Heb 1:8, Mark 12:36). Found 2026-12-06.

Reference text: eBible.org spaRV1909 USFM (Reina-Valera 1909, public domain),
https://ebible.org/Scriptures/spaRV1909_usfm.zip, kept in
sources/ebible-spaRV1909/. It is the same 1909 text without bible.com's inline
cross-references and marginal readings.

A verse is patched only when ALL of these hold:
  - the chapter has the same number of verses in both texts;
  - the next verse starts with the same two words in both (so the verse END
    is the same boundary, and nothing is borrowed from the next verse);
  - the corpus words (inline cross-references removed) are an exact prefix
    of the eBible words ("exact"), or match them with the last matching run
    ending at the corpus end, covering >= 80% of the corpus words ("fuzzy":
    the corpus has a typo such as "alquilón" or "cantaba");
  - at least 2 eBible words remain to add.
The patch APPENDS the missing eBible tail to the corpus text: nothing already in
the corpus (its wording, cross-references, typos) is changed. Everything else
is listed as skipped for a manual look.

Usage:
  python3 scripts/bibles/10_patch_rvr09_poetry.py            # dry run, report only
  python3 scripts/bibles/10_patch_rvr09_poetry.py --apply    # write to local BaseX
Writes go through curl (CLAUDE.md: never RestTemplate). Idempotent: a patched
verse is no longer shorter than the reference, so a second run patches nothing.
Back up first:
  curl -u admin:admin -o backups/<dir>/bible-rvr09-1909.before.xml \
    http://localhost:8984/rest/religioustext/bible-rvr09-1909.xml
"""
import argparse, collections, difflib, json, os, re, subprocess, sys, tempfile, unicodedata, zipfile

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ZIP = os.path.join(REPO, 'sources/ebible-spaRV1909/spaRV1909_usfm.zip')
BASEX = 'http://localhost:8984/rest/religioustext'
AUTH = 'admin:' + os.environ.get('BASEX_PASSWORD', 'admin')
DOC_ABBR = 'RVR09'

LETTER = 'A-Za-zÁÉÍÓÚÜÑáéíóúüñ¿¡'
# bible.com inline cross-reference: "1.26 cp. 5.1 y 9.6. 1 Co. 11.7.Hagamos" — a
# verse label, a book/cp/ver abbreviation, and the run up to a "." glued to text.
XREF = re.compile(r'(?:(?<=\s)|^)(?:\d+\.\d+|\d+) (?:cp|ver|vers|[1-3] ?[A-Z][a-zé]{0,3}|[A-ZÁÉ][a-záéíóúñ]{0,3})\..*?\.(?=[' + LETTER + '(])')
WORD = re.compile(r'[\wáéíóúñüÁÉÍÓÚÑÜ]+')


def words(aText):
    return [w.lower() for w in WORD.findall(unicodedata.normalize('NFC', aText))]


def read_usfm(aZip):
    verses = {}
    with zipfile.ZipFile(aZip) as z:
        for name in sorted(n for n in z.namelist() if n.endswith('.usfm')):
            s = z.read(name).decode('utf-8')
            book = re.search(r'\\id (\w+)', s).group(1)
            s = re.sub(r'\\f .*?\\f\*', '', s, flags=re.S)
            s = re.sub(r'\\x .*?\\x\*', '', s, flags=re.S)
            s = re.sub(r'\\w ([^|\\]*)\|[^\\]*\\w\*', r'\1', s)
            s = re.sub(r'\\\+?w\*?', '', s)
            chapter = current = None
            for tok in re.split(r'(\\c \d+|\\v \d+(?:-\d+)?)', s):
                m = re.match(r'\\c (\d+)', tok)
                if m:
                    chapter, current = int(m.group(1)), None
                    continue
                m = re.match(r'\\v (\d+)', tok)
                if m:
                    current = (book, chapter, int(m.group(1)))
                    verses[current] = ''
                    continue
                if current:
                    verses[current] += ' ' + re.sub(r'\\[a-z0-9]+\*?', '', tok)
    return {k: re.sub(r'\s+', ' ', v).strip() for k, v in verses.items()}


def basex_query(aQuery):
    r = subprocess.run(['curl', '-s', '-m', '300', '-u', AUTH, '-G', BASEX, '--data-urlencode', 'query=' + aQuery],
                       capture_output=True, text=True, check=True)
    return r.stdout


def read_corpus():
    out = basex_query('for $v in //*:text[@abbreviation="%s"]//*:verse return concat($v/ancestor::*:book/@code,"\t",$v/../@number,"\t",$v/@number,"\t",replace(string($v),"\\s+"," "))' % DOC_ABBR)
    verses = {}
    for line in out.split('\n'):
        if line.count('\t') >= 3:
            b, c, v, t = line.split('\t', 3)
            verses[(b, int(c), int(v))] = t
    return verses


def plan(aCorpus, aRef):
    corpus_count = collections.Counter(k[:2] for k in aCorpus)
    ref_count = collections.Counter(k[:2] for k in aRef)
    patches, skipped = [], []
    for key, text in sorted(aCorpus.items()):
        ref = aRef.get(key)
        if ref is None:
            continue
        cw, rw = words(XREF.sub('', text)), words(ref)
        if len(cw) >= len(rw):
            continue
        short = len(cw) < 0.8 * len(rw)
        if corpus_count[key[:2]] != ref_count[key[:2]]:
            if short: skipped.append((key, 'chapter numbering differs', text, ref))
            continue
        nxt = (key[0], key[1], key[2] + 1)
        if nxt in aCorpus and words(XREF.sub('', aCorpus[nxt]))[:2] != words(aRef.get(nxt, ''))[:2]:
            if short: skipped.append((key, 'next-verse boundary differs', text, ref))
            continue
        if rw[:len(cw)] == cw:
            n, kind = len(cw), 'exact'
        else:
            blocks = [b for b in difflib.SequenceMatcher(None, cw, rw, autojunk=False).get_matching_blocks() if b.size]
            if not blocks:
                if short: skipped.append((key, 'no reliable alignment', text, ref))
                continue
            last = blocks[-1]
            if (last.a + last.size != len(cw) or sum(b.size for b in blocks) < 0.8 * len(cw)
                    or last.size < 2 or len(rw) - (last.b + last.size) < 2):
                if short: skipped.append((key, 'no reliable alignment', text, ref))
                continue
            n, kind = last.b + last.size, 'fuzzy'
        ms = list(WORD.finditer(ref))
        rest = (ref[ms[n - 1].end():] if n else ref).lstrip()
        tail = text.rstrip()
        if rest and rest[0] in ',;:.?!' and tail[-1:] in ',;:.?!':
            rest = rest[1:].lstrip()
        if len(words(rest)) < 2 and kind == 'fuzzy':
            continue
        if rest:
            patches.append((key, kind, text, tail + ' ' + rest))
    return patches, skipped


def xq_string(aText):
    return '"' + aText.replace('&', '&amp;').replace('"', '""') + '"'


def apply(aPatches, aBatch=250):
    for i in range(0, len(aPatches), aBatch):
        lines = ['let $t := //*:text[@abbreviation="%s"]' % DOC_ABBR, 'return (']
        items = []
        for (b, c, v), _, _, new in aPatches[i:i + aBatch]:
            items.append('replace value of node $t/*:book[@code="%s"]/*:chapter[@number="%d"]/*:verse[@number="%d"] with %s' % (b, c, v, xq_string(new)))
        lines.append(',\n'.join(items))
        lines.append(')')
        body = '<query xmlns="http://basex.org/rest"><text><![CDATA[' + '\n'.join(lines) + ']]></text></query>'
        with tempfile.NamedTemporaryFile('w', suffix='.xml', delete=False, encoding='utf-8') as f:
            f.write(body)
        r = subprocess.run(['curl', '-s', '-m', '300', '-u', AUTH, '-X', 'POST', '-H', 'Content-Type: application/xml',
                            '--data-binary', '@' + f.name, BASEX], capture_output=True, text=True)
        os.unlink(f.name)
        if r.returncode != 0 or r.stdout.strip():
            sys.exit('BaseX write failed at batch %d: %s' % (i // aBatch, (r.stdout or r.stderr)[:500]))
        print('  wrote %d/%d' % (min(i + aBatch, len(aPatches)), len(aPatches)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--apply', action='store_true')
    ap.add_argument('--report', default=None, help='write patches and skipped verses as JSON here')
    a = ap.parse_args()
    ref = read_usfm(ZIP)
    corpus = read_corpus()
    print('reference verses %d, corpus verses %d' % (len(ref), len(corpus)))
    patches, skipped = plan(corpus, ref)
    kinds = collections.Counter(p[1] for p in patches)
    print('to patch: %d (exact %d, fuzzy %d); skipped (short, needs a manual look): %d'
          % (len(patches), kinds['exact'], kinds['fuzzy'], len(skipped)))
    print('by book:', dict(collections.Counter(p[0][0] for p in patches).most_common()))
    if a.report:
        json.dump({'patches': [[list(k), kind, old, new] for k, kind, old, new in patches],
                   'skipped': [[list(k), why, old, ref] for k, why, old, ref in skipped]},
                  open(a.report, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    if a.apply and patches:
        apply(patches)
        again, _ = plan(read_corpus(), ref)
        print('re-check: %d verses still patchable (expect 0)' % len(again))


if __name__ == '__main__':
    main()
