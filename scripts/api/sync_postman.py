#!/usr/bin/env python3
# SPDX-License-Identifier: AGPL-3.0-or-later
# Copyright (C) 2026 Christa Claw
"""Keep docs/api-postman-collection.json in step with the endpoints that exist.

The collection drifted badly: on 2026-12-29 it carried 8 of the 36 endpoints the
controllers expose, because it is hand-kept and nothing checked it. It is not a
private convenience — app/pom.xml packages it ("linked from /api/docs") and
scripts/publish/public-paths.txt ships it in the public mirror, so it is the
file a developer imports to learn the API.

**The controllers are the source of truth**, not docs/api-spec.md: the spec can
drift from the code too (it documents 31 endpoints and misses
/texts/{src}/about and /texts/{src}/books, both live). This reads the
annotations.

**It merges, it does not overwrite.** The 30 existing requests carry hand-written
Postman tests keyed to docs/api-test-cases.md (H*, K*, Q*, D*, P*, A*); throwing
those away to regenerate a tidier file would be a straight loss. Every existing
item is kept byte-for-byte. Endpoints with no request get a plain one appended.

Mutating verbs are appended to a folder of their own and never given a body that
would succeed unexamined: someone who hits Run on the whole collection should not
thereby delete their notes.

    python3 scripts/api/sync_postman.py            # report only
    python3 scripts/api/sync_postman.py --write    # merge and write
"""

import argparse
import json
import os
import re
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
API_DIR = os.path.join(REPO, "app/src/main/java/org/religioustext/app/api")
JAVA_ROOT = os.path.join(REPO, "app/src/main/java")
COLLECTION = os.path.join(REPO, "docs/api-postman-collection.json")
SPEC = os.path.join(REPO, "docs/api-spec.md")

MAPPING = re.compile(r'@(Get|Post|Put|Delete|Patch)Mapping\s*(?:\(([^)]*)\))?', re.S)
CLASS_BASE = re.compile(r'@RequestMapping\s*\(\s*(?:value\s*=\s*)?"([^"]*)"')
LITERAL = re.compile(r'(?:value\s*=\s*)?"([^"]*)"')
CONST_REF = re.compile(r'(?:value\s*=\s*)?([A-Z][A-Za-z0-9_]*\.)?([A-Z][A-Z0-9_]{2,})')
CONST_DEF = re.compile(r'String\s+([A-Z][A-Z0-9_]{2,})\s*=\s*"([^"]*)"')

# What to put where a path has a placeholder, so the request is runnable as it stands.
SAMPLES = {
    "src": "kjv", "ref": "JHN.3.16", "book": "JHN", "chapter": "1", "verse": "16",
    "slug": "five-pillars", "channel": "Bob of Speaker's Corner",
}
WRITE_VERBS = {"POST", "PUT", "DELETE", "PATCH"}
WRITES_FOLDER = "Writes — review each one before running it"
READS_FOLDER = "Reads — added by sync_postman.py"


def constants():
    """Path constants referenced from a mapping, e.g. ApiAuthFilter.GUEST_KEYS_PATH."""
    found = {}
    for dirpath, _, names in os.walk(JAVA_ROOT):
        for n in names:
            if not n.endswith(".java"):
                continue
            with open(os.path.join(dirpath, n), encoding="utf-8") as fh:
                for m in CONST_DEF.finditer(fh.read()):
                    if m.group(2).startswith("/"):
                        found[m.group(1)] = m.group(2)
    return found


def endpoints():
    """Every (verb, path) the controllers expose, read from the annotations."""
    consts = constants()
    out = []
    for name in sorted(os.listdir(API_DIR)):
        if not name.endswith("Controller.java"):
            continue
        text = open(os.path.join(API_DIR, name), encoding="utf-8").read()
        base_m = CLASS_BASE.search(text)
        base = base_m.group(1) if base_m else ""
        for m in MAPPING.finditer(text):
            verb, args = m.group(1).upper(), (m.group(2) or "")
            path = ""
            lit = LITERAL.search(args)
            if lit:
                path = lit.group(1)
            else:
                ref = CONST_REF.search(args)
                if ref and ref.group(2) in consts:
                    path = consts[ref.group(2)]
                    base = ""          # a constant carries the whole path
            full = (base + path) or base
            if full.startswith("/"):
                out.append((verb, full, name))
    return sorted(set(out))


def segs(path):
    """A path as its segments, for matching a concrete URL against a template."""
    return tuple(path.strip("/").split("/"))


def matches(template, concrete):
    """Whether a concrete URL is an instance of a template: a {placeholder}
    segment matches any one segment, everything else must be equal. Without this
    /api/v1/texts/kjv/books in the collection never matched the template
    /api/v1/texts/{src}/books and every covered endpoint read as missing."""
    t, c = segs(template), concrete
    if len(t) != len(c):
        return False
    return all(a.startswith("{") or a == b for a, b in zip(t, c))


def shape(path):
    """A path with every placeholder blanked — for comparing spec against code,
    where both sides are templates."""
    return tuple("{}" if s.startswith("{") else s for s in path.strip("/").split("/"))


def covered(items, acc=None):
    """(verb, shape) of every request already in the collection, folders included."""
    acc = acc if acc is not None else set()
    for it in items:
        if "item" in it:
            covered(it["item"], acc)
            continue
        req = it.get("request") or {}
        url = req.get("url")
        raw = url.get("raw") if isinstance(url, dict) else url
        if not raw:
            continue
        p = raw.replace("{{baseUrl}}", "").split("?")[0]
        acc.add((req.get("method", "GET").upper(), segs(p)))
    return acc


def fill(path):
    def one(seg):
        if not seg.startswith("{"):
            return seg
        key = seg.strip("{}")
        if key == "id":
            return "H430" if "/strongs/" in path else "cmt_REPLACE_WITH_AN_ID"
        return SAMPLES.get(key, "REPLACE")
    return "/".join(one(s) for s in path.split("/"))


def request(verb, path, source):
    item = {
        "name": f"{verb} {path}",
        "request": {
            "method": verb,
            "url": "{{baseUrl}}" + fill(path),
            "header": [{"key": "Authorization", "value": "Bearer {{apiKey}}"}],
            "description": f"Added by sync_postman.py from {source}. "
                           "Placeholders are filled with sample values; change them "
                           "for your own data.",
        },
    }
    if verb in WRITE_VERBS:
        item["request"]["description"] += (
            " THIS CHANGES DATA. No body is supplied on purpose: supply one deliberately "
            "rather than letting a collection run send it."
        )
    else:
        item["event"] = [{
            "listen": "test",
            "script": {"type": "text/javascript", "exec": [
                "pm.test('not a server error', () => pm.expect(pm.response.code).to.be.below(500));",
                "pm.test('answers JSON', () => pm.expect(pm.response.headers.get('Content-Type') || '')"
                ".to.include('json'));",
            ]},
        }]
    return item


def spec_paths():
    if not os.path.exists(SPEC):
        return set()
    text = open(SPEC, encoding="utf-8").read()
    return {(m.group(1).upper(), shape(m.group(2))) for m in
            re.finditer(r'\b(GET|POST|PUT|DELETE|PATCH)\s+(/api/[A-Za-z0-9/{}_.\-]+)', text)}


def main():
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--write", action="store_true", help="merge and write the collection")
    args = ap.parse_args()

    eps = endpoints()
    doc = json.load(open(COLLECTION, encoding="utf-8"))
    have = covered(doc.get("item", []))
    missing = [(v, p, s) for v, p, s in eps
               if not any(hv == v and matches(p, hp) for hv, hp in have)]

    print(f"controllers expose : {len(eps)} endpoints")
    print(f"collection covers  : {len(eps) - len(missing)}")
    print(f"missing            : {len(missing)}")
    for v, p, s in missing:
        print(f"   + {v:6} {p:52} ({s})")

    # The spec is not the source of truth, but a disagreement is worth seeing.
    sp = spec_paths()
    code = {(v, shape(p)) for v, p, _ in eps}
    only_code = sorted(f"{v} {'/'.join(p)}" for v, p in code - sp)
    only_spec = sorted(f"{v} {'/'.join(p)}" for v, p in sp - code)
    if only_code:
        print("\nlive but NOT in docs/api-spec.md:")
        for x in only_code:
            print("   -", x)
    if only_spec:
        print("\nin docs/api-spec.md but NOT live:")
        for x in only_spec:
            print("   -", x)

    if not args.write:
        print("\n(report only; pass --write to merge)")
        return 1 if missing else 0

    if not missing:
        print("\nnothing to add.")
        return 0

    reads = [request(v, p, s) for v, p, s in missing if v not in WRITE_VERBS]
    writes = [request(v, p, s) for v, p, s in missing if v in WRITE_VERBS]
    folders = {f.get("name"): f for f in doc["item"] if "item" in f}
    for name, built in ((READS_FOLDER, reads), (WRITES_FOLDER, writes)):
        if not built:
            continue
        if name in folders:
            folders[name]["item"].extend(built)
        else:
            doc["item"].append({"name": name, "item": built})

    with open(COLLECTION, "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=1, ensure_ascii=False)
        fh.write("\n")
    print(f"\nwrote {COLLECTION}: +{len(reads)} read, +{len(writes)} write requests")
    return 0


if __name__ == "__main__":
    sys.exit(main())
