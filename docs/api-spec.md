# Common Root API v1 — draft specification

Drafted 2026-09-02, expanding `api-design.md` (2026-08-27) into a buildable
shape. Revised same week after the maintainer's review: added scattered-reference
retrieval (§3.5) and content attestation with a verify method (§3.7) — both at
her request, so their *existence* is settled; their mechanics are this draft's
proposals like everything else. **Status: phases 0, 1, 3, 4 built (see §0); phase 2 pending. Nothing here is ratified beyond what
`api-design.md` already marks Decided.** Decided items are carried through
unchanged and marked ⚖; everything else is this draft's proposal, written to be
argued with. Where an open question from the design notes is answered here, the
answer is a *recommendation* — §10 collects them so they can be accepted or
rejected one by one.

Companion reading: `api-design.md` (the reasoning), `link-format.md` (tokens and
references, reused wholesale), `access-control.md` (the role ladder keys hang
off), `CorpusDownloadController` (the licence gate and strip logic this spec
inherits).

---

## 0. As built (2026-09-06) — where the implementation departs from the draft below

Phases 0, 1, 3 and 4 are built and running locally; the sections below are
the design as drafted and stay as the reasoning. Where the build settled a
shape differently, **this section wins**. Consumer-facing documentation is
the served page `GET /api/docs` (source: `app/src/main/resources/api-docs.html`).

- **Edition identity is the token** (`kjv`, `web`, `q-ar`) everywhere the API
  speaks and everywhere the attestation signs — the link format's permanent
  address, not the document id. Responses carry `"text": "web"` as a string;
  the full edition record is one call away at `GET /texts/web`.
- **Drill-down is three calls:** `GET /texts/{token}` (the record),
  `GET /texts/{token}/books` (table of contents: code, name, native name,
  chapter numbers actually present — surahs for a Qur'an, books for a hadith
  collection), `GET /texts/{token}/{ref}` (text). `/books` is new, §3 did not
  have it. `/books?lang=fi` adds `localName` per book from the reader's
  book-name bundles (English when the language has none) — for an app
  labelling books in its UI language.
- **Search (2026-11-29, 1.2.0):** `GET /search?q=…&limit=…` (limit 1–50, 20)
  is the website's 🔍 for API clients — `SearchService` over Meilisearch, one hit
  per verse with the editions folded together, plus the public, approved
  comments. Verse hits speak the reader's vocabulary (`token`, link-format `ref`,
  `Q.2.255` for an ayah) and carry `snippet` with the matches in `<mark>`.
  Licensed editions' verses go only to the app (`X-CommonRoot-Client: app`),
  uncounted; others get public-domain hits. Index down: 503 `search_unavailable`.
  Built for the phone app's Search screen.
- **Topics (2026-12-01, 1.2.0):** `GET /topics?lang=…` and `GET /topics/{slug}?lang=…`
  are the website's `/topics` for API clients, built for the phone app's Topics
  screens. The index lists every topic (`slug`, `title`, `kind`, `religion`,
  `also`, `summary`, `href` = `TopicPaths.href`, `version`) and the groups in the
  site's order — judaism, christianity, islam, then `other` ("Across traditions")
  when any topic has it — with translated `name`s (`topics.religion.*`) and the
  slugs each holds; a topic with `Also:` sits in each of its groups. One topic adds
  `kindName`, `religionName` and its page as `blocks` (`heading` + `level`,
  `paragraph`, `item` + `depth`, `rule`), each block's text as `runs` (`text`,
  `bold`/`italic`/`code` when set, `link`; `"\n"` is a line break). The blocks come
  from `TopicMarkdown.toBlocks`, the same walk over the draft as the site's
  `toHtml`, so site and app cannot read a draft differently. A reader link's
  `link` carries `ref` (`c1.ref`) and `src` (`c1.src`, e.g. `q-en`, `q-ya`) when
  present. `version` is a digest of what the route serves for the topic (fields and
  blocks, so a parser fix changes it too; the index's, of all of them and the
  language) and the `ETag`; `If-None-Match` gives a 304. Pages are English for now
  (`language`); `lang` translates the names only. Unknown slug: 404
  `unknown_topic`. Guest keys may read both. `by-ref` back-links (spec §6 of
  `topics-spec.md`) are not built.
- **Commentaries (2026-11-25, 1.1.0):** `GET /commentaries/{book}/{chapter}/{verse}`
  answers with every commentary that says something about the verse (§3.10).
  Commentaries are also listed by `/texts` with `type: "commentary"`; the app
  keeps them out of its edition picker and reads them through this route.
- **Section titles (2026-11-25, 1.1.0):** a verse in a chapter or passage
  answer carries `title` when the edition gives its section a heading (NIV,
  NASB, NBLA; a few LXX verses). Every verse of the section carries the same
  title, so a reader shows it where it changes — the reader's Titles mode.
  Today's data has at most one title per chapter (NIV 953 chapters, NASB
  1188, NBLA 1176), so it changes only at a chapter. Absent when there is none.
- **Reading orders (2026-11-24, 1.1.0):** `/books?order=chrono` (also
  `canon`, the default, `tanakh`, `writing` — the reader-link tokens) lists
  the books in that order, as the site's sidebar does, and the body says which
  in `order`. Chronological reading moves between books chapter by chapter,
  so `chrono` adds `sequence`: every chapter as `CODE.N` in reading order
  (Genesis 11 → Job 1 → … → Genesis 12); a chapter the plan splits sits where
  reading first reaches it. Bibles only: other editions answer `canon`. An
  unknown token is `canon`.
- **Descriptions (2026-11-20, 1.0.2):** `GET /texts/{token}/about?lang=fi`
  is the edition's info page from the site (`/edition/{ABBR}`) as JSON:
  `{text, lang, heading, summary, paragraphs[], facts[{label, value}],
  thanks?, page}`. Same prose as the site, read from `i18n/editions`, no
  second copy. A language without a page gets English, and `lang` says which
  came back. Links to other editions in the prose and facts are site
  markup and are dropped to their display text. 404 `no_description` for an edition without
  a page; edition records carry `about: true|false` so a client offers it
  only where one exists.
- **Audio (2026-11-18, for the phone's Listen):** edition records carry
  `audio: true|false` (any narrated chapter). A chapter or verse-span response
  carries `audio: {mp3, offsets}` when that chapter is narrated — site paths
  under `/audio/`, outside `/api`, served without a key and with range
  requests; `offsets` is the JSON of the millisecond each verse starts at.
  Both from the same audio index the web player uses, both or neither.
- **Passages carry their edition each.** `/passages` has no header object:
  `{ passages: [ { text, direction, ref, book, chapter, verses, found }… ],
  attestation }`. A reference may be prefixed `kjv:1JN.5.7`; `src` is the
  default for unprefixed ones and may be a list (`src=kjv,web`), in which case
  an unprefixed reference expands across every edition in it. Cap: 20
  passages after expansion.
- **One attestation per response, over all the texts in it.** The canonical
  form (§3.7) is `canon`, `corpus`, then per passage `text`, `ref`, verse
  lines — in served order. A cross-edition comparison verifies as one object;
  reorder, drop or relabel a passage and it fails. `direction` is a top-level
  field on every JSON passage response (plain text cannot carry it).
- **JSON verse text is the reader's display text** (`VerseRef.clean()`: no ¶,
  no §, no appended footnotes). XML is the raw corpus element. The canonical
  form is over the cleaned text, so JSON and XML of one passage carry the
  same tag; an XML consumer cleans before verifying.
- **Verify accepts both shapes:** `{text, ref, verses}` or
  `{passages:[{text, ref, verses}]}`, plus `attestation`. Still behind the key
  (§10.8 remains the maintainer's call).
- **Built 2026-09-08 (0.8.5):** `GET /texts/{token}/download` — XML only,
  bytes metered (429 `bytes_quota_exceeded`), strong ETag `"{id}@{corpusHash}"`
  with 304 counting nothing, `X-CommonRoot-Corpus` header, no attestation tag on
  whole editions (unverifiable under the verify caps; chapters and passages are
  the attested surface). Served live from BaseX through the same authentic-copy
  XQuery as the old route; publish-time precomputation (§6) deferred. The
  anonymous `/download/{key}` answers 410 with a pointer; the `/download` index
  stays as a plain-text pointer. About page: card buttons gone, download
  sentence rewritten in 13 bundles.
- **Built 2026-11-13 (0.12.9), for a separate client (the phone app):**
  - `GET /comments` (§3.6), with `kinds` replacing the drafted `set`:
    `channel` (public, approved — channel arguments and members' published
    comments), `translator` (one edition's notes; `src` required; public-domain
    editions only, like text), `personal` (the key owner's own comments incl.
    drafts, `state` `private`/`published`, plus their private notes in a
    `notes` array; `Cache-Control: no-store, private`). Default: `channel`,
    plus `translator` when `src` is given. Each comment carries `kind`; one
    comment, one appearance; cap 20 refs and 200 comments (`truncated`).
    The `comments=` sidecar on the passage routes (§3.4, §3.5) is NOT built —
    a client makes the second call.
  - `GET /channels` — the voices with public comments (`knownVoices`).
  - `GET /crossrefs/{book}/{chapter}/{verse}` — §3.8 for one verse, `refs` array.
  - §3.9 Strong's: `GET /texts/{token}/{ref}/words`, `GET /strongs/{id}`,
    `GET /strongs/{id}/occurrences?src=`. Word routes are gated like text and
    404 `no_word_layer` without a layer; CC BY attribution in every payload
    (strongs-design.md "Attribution"). The public `/lexicon/**` tooltip routes
    stay as they are for the reader's own script.
  - **Write routes — the first in the API**, for the key owner's own rows only
    (`ApiAuthoringController`): `POST /comments` (`refs[]`, `body`, optional
    `public`, `src`; 201), `PUT /comments/{id}` (`body` and/or `public`; an
    absent field is unchanged), `DELETE /comments/{id}` (204),
    `PUT /notes/{ref}` and `DELETE /notes/{ref}` (one verse; delete is
    idempotent). Ownership is by public id AND the key's account: someone
    else's id is 404 `no_such_comment`, never 403. Publishing needs the
    contributor role (403 `publish_not_permitted`, nothing saved); text is
    capped at 10,000 characters and a comment at 50 verses. Counted against the
    request counter; `Cache-Control: no-store, private`. The ACL-gated shared
    editing of other accounts' comments is NOT exposed.
  - **Dictation** (`ApiDictationController`, `service.dictation`): spoken
    notes become text in two steps, and the phone does the first when it can.
    `POST /dictation/tidy` (`text`, optional `lang`) cleans a device-made
    transcript; `POST /dictation/transcribe` (multipart `audio` ≤ 10 MB,
    optional `lang`, `tidy=false`) is the fallback that also transcribes.
    Nothing is stored; the client saves the accepted text through the write
    routes. Tidying is the Claude API (`ClaudeTranscriptTidier`: transcript as
    data inside tags, instructions in the system prompt; a refusal or empty
    answer returns the transcript unchanged with `tidied:false`). Transcription
    is any `POST {base}/audio/transcriptions` service
    (`OpenAiCompatibleSpeechTranscriber`) — the prod box is 4 GB and cannot run
    a speech model itself. Both are OFF until configured
    (`ANTHROPIC_API_KEY`; `DICTATION_SPEECH_URL`/`_KEY`/`_MODEL`) and answer
    503 meanwhile. Because each call costs money, `DictationAllowance` caps
    calls per ACCOUNT per UTC day (`DICTATION_CALLS_PER_DAY`, default 50; in
    memory, so a restart resets it) on top of the request counter.
    Default tidy model: Claude Haiku 5.5 (`DICTATION_TIDY_MODEL`).
    **Dictated marker (V25):** `comments.dictated` / `personal_notes.dictated`,
    set by `"dictated": true` on the write routes and returned only on the
    author's own rows (`kinds=personal`), never on the public view of a
    comment. The recording stays on the device — decided 2026-11-13: no audio
    is stored server-side, and voice scrambling was rejected as too weak to
    change that. `PUT /notes/{ref}` replaces the marker with the text; the
    site's own editor (which passes none) leaves it alone.
    **Open:** which speech provider; the privacy copy on the site must say
    that dictated text goes to a model provider before this is switched on.
- **Not yet built:** plain-text display
  modes (501 today), the `comments=` sidecar
  and the About copy flip. Licensed editions 403 on the read routes, per the
  2026-09-06 decision (the API is not a reading surface), except to the
  first-party phone app — internal, see `docs/notes/phone-app.md`.

## 1. The surface at a glance

Everything lives under `/api/v1`. ⚖ Versioned from the first public call.

| Endpoint | Auth | Quota counter | Purpose |
|---|---|---|---|
| `GET /api/v1/health` | none | none | Uptime signal; the prerequisite (§9) |
| `GET /api/v1/texts` | key | requests | List editions with metadata |
| `GET /api/v1/texts/{src}` | key | requests | One edition's metadata |
| `GET /api/v1/texts/{src}/download` | key | **downloads** | Full edition, public domain only |
| `GET /api/v1/texts/{src}/{ref}` | key | requests | A chapter of one edition |
| `GET /api/v1/passages` | key | requests | Scattered verses/ranges across books, one edition |
| `GET /api/v1/comments` | key | requests | Comments by reference, no scripture — the embed payoff |
| `GET /api/v1/crossrefs/{book}/{chapter}` | key | requests | Verse-to-verse cross-references for a chapter (§3.8) |
| `GET /api/v1/crossrefs/{book}/{chapter}/{verse}` | key | requests | The same for one verse (§0) |
| `GET /api/v1/channels` | key | requests | Voices that have public comments (§0) |
| `GET /api/v1/search` | key | requests | Full-text search: verses and public comments (§0) |
| `GET /api/v1/topics` | key | requests | Every topic, grouped by religion (§0) |
| `GET /api/v1/topics/{slug}` | key | requests | One topic, its page as blocks (§0) |
| `GET /api/v1/guide?lang=…` | key | requests | The home page's explanations for the phone app's "About & help": the reading modes and orders, where chapter and verse breaks distort the text, the Qur'an's structure, what an account adds; sections of paragraphs, cards and actions (`mode`, `order`, `passage`, `support`), in the language asked for |
| `GET /api/v1/texts/{src}/{ref}/words` | key | requests | A passage word by word with Strong's numbers (§0) |
| `GET /api/v1/strongs/{id}` | key | requests | A Strong's lexicon entry (§0) |
| `GET /api/v1/strongs/{id}/occurrences` | key | requests | Where an edition uses a number (§0) |
| `POST /api/v1/comments`, `PUT`/`DELETE /api/v1/comments/{id}` | key | requests | Write, change, delete one's own comment (§0) |
| `PUT`/`DELETE /api/v1/notes/{ref}` | key | requests | Write or remove one's private note on a verse (§0) |
| `POST /api/v1/comments/{id}/report` | key (a guest key too) | requests | Report a public comment to the moderators: `{"reason": "offensive"\|"spam"\|"other", "detail"?}`; 202, 400 for another reason, 404 when no public comment has that id |
| `POST /api/v1/dictation/tidy` | key | requests + daily dictation cap | Clean up a transcript the device made (§0) |
| `POST /api/v1/dictation/transcribe` | key | requests + daily dictation cap | Transcribe (and tidy) an uploaded recording — the fallback (§0) |
| `POST /api/v1/verify` | open? (§10) | per-IP | Check content claimed to be from here (§3.7) |

Nine routes. Anything not needed by the first consumer (§10.7) is left out on
purpose; a small v1 that never breaks beats a wide one that might.

`{src}` is the **source token from `link-format.md`** (`kjv`, `q-ar`, `buk-en`),
case-insensitive, with the document id (`bible-web`) also accepted the way
`/download` accepts both today. One naming scheme across reader links, About
cards and API — no second dialect.

`{ref}` is a **chapter reference in link-format notation** (`JHN.1`, `Q.2`,
`GEN.1`). The chapter is the retrieval unit for this route: it is what the
reader itself fetches (`forChapter`), what the cache layer can key cleanly
(§6), and what an embed needs. Scattered and verse-level retrieval is its own
route (§3.5) rather than an overload of this one, so the cacheable case stays
cacheable.

## 2. Authentication

⚖ API access needs an account; each account gets its own key; the key carries a
monthly allowance; the key raises your ceiling but never changes your
entitlement (the `@license` gate stays exactly where it is and learns nothing
about keys).

Mechanics, following the "cheap now, painful later" list:

- **Key format:** `crk_` + 40 base62 characters (`crk_` = Common Root key —
  greppable in a leaked repo, matchable by secret scanners). The first 8
  characters after the prefix are a **key id** stored in plaintext for display
  ("crk_a81f02xx…, created 2026-09-14, last used yesterday"); the whole key is
  stored only as a **SHA-256 hash** and shown once, at creation.
- **Several keys per account** (cap: 5), each with a free-text label, so
  rotation is create-new → move traffic → revoke-old, never downtime.
- **Header only:** `Authorization: Bearer crk_…`. A key in a query string is
  rejected with a 401 whose body says why (logs and Referer headers), not
  silently honoured.
- **Authorisation hangs off the existing ladder** (`access-control.md`): any
  Consumer-tier account may create keys. A key is a credential for the account,
  so a key's requests carry exactly the account's privileges — which for
  everything in this v1 means: Consumer suffices, and `comments=mine` sees that
  account's own drafts and nobody else's. No second permission system.
- **Key management is UI-first:** create/label/revoke on the account page.
  Management *via* the API (keys minting keys) is deliberately out of v1 — it
  is where key-handling bugs live, and no consumer needs it.
- **Revocation is immediate** (hash lookup per request; with ~tens of keys this
  is one indexed MySQL read, cacheable in-process for 60 s if it ever shows up
  in a profile).

Spring-side: one `OncePerRequestFilter` on `/api/**` resolving the key to the
account before the controller runs, so controllers see a normal authenticated
principal and the ladder applies as it does everywhere else.

### 2.1 Guest keys (2026-11-18, V26)

The phone app has to read before anyone signs up, so the "needs an account" rule
above has one exception: **`POST /api/v1/guest-keys`**, which needs no key and
answers `201 {"key": "crk_…", "keyId": "…", "readOnly": true}`.

- **A guest key has no account** (`api_keys.user_id` is NULL). Same format,
  hashing and revocation as any key; label `guest`.
- **It reads only.** The filter refuses it everything except `GET`/`HEAD` and
  `POST /api/v1/verify` with `403 sign_in_required`. Two reads are refused as
  well: `/texts/{src}/download` (one fresh guest key per download would get
  around the byte allowance) and `/dictation` (it costs per minute).
- **One per install, not one per app.** A key baked into the APK could be
  lifted and spent for everyone, would share one burst limit among all readers,
  and could not be revoked without breaking every install. Per install, each
  reader has their own quota and a bad key is revoked alone.
- **Minting is limited in the app:** 5 an hour per address and 300 an hour in
  total (`api.guest.per-address-per-hour`, `api.guest.per-hour`), in memory.
  The address is Caddy's last `X-Forwarded-For` entry, trusted only when the
  connection comes from a private or loopback address.
- **The app heals itself:** if the server answers `invalid_key` to a guest key
  (revoked, or a database reset), the app drops it and asks for a new one. A
  reader who pastes their own key uses that instead; disconnecting it goes back
  to the guest key.
- **Not yet done:** pruning guest keys that have not been used in months, and
  signing in with email and password instead of pasting a key.

### 2.2 Signing the app in through the website (2026-11-19)

The app never asks for a password. It gets a key of the reader's own by the
OAuth "authorization code with PKCE" shape (RFC 7636), cut down to one client
(`AppSignInService`, `AppSignInView`, `ApiAccountController`):

1. The app makes a secret `code_verifier` and opens
   `/app/sign-in?code_challenge=BASE64URL(SHA-256(verifier))&code_challenge_method=S256&state=…&redirect_uri=commonroot://auth`
   in a browser tab. A signed-out reader meets the site's own login page first
   (and its register and password-reset pages), then comes back.
2. The page names the account and asks once. **Continue** is a plain link to
   `redirect_uri?code=…&state=…`; **Cancel** to `redirect_uri?error=access_denied&state=…`.
3. The app posts `{"code","codeVerifier","redirectUri"}` to
   **`POST /api/v1/auth/token`** (no key needed) and gets
   `201 {"key": "crk_…", "keyId": "…"}`, a key labelled `Phone app`.

- **Redirects are an exact allow-list:** `commonroot://auth` (the app),
  `commonroot-test://auth` (the test build), plus `app.sign-in.dev-redirects`
  on a developer's machine (the web build's `http://localhost:8082/auth`).
- **Codes** are 32 random bytes, live 5 minutes, in memory, used once — a wrong
  verifier spends the code too — and bound to their challenge and redirect.
- **At the 5-key cap** the least recently used `Phone app` key is revoked to
  make room, so a reader with a new phone is not stuck; hand-made keys are never
  touched, and with no app key to replace the exchange answers `409 too_many_keys`.
- **`DELETE /api/v1/auth/key`** revokes the key the request was made with (the
  app's Sign out). The key also shows under API keys on the profile page.
- **`GET /api/v1/me`** → `{"name": …, "displayName": …}`: `name` is the display
  name or, when there is none, the email address; `displayName` is the name as
  set (`""` when the email address shows). A guest key gets `403 sign_in_required`.
- **`PUT /api/v1/me`** `{"displayName": …}` changes the display name, as the
  profile page does: trimmed, at most 100 characters, `""` removes it (the email
  address then shows). Answers as `GET`; `400 invalid_name` otherwise.

### 2.3 Preferences shared with the website (2026-11-19)

**`GET`/`PUT /api/v1/me/preferences`** show and change the part of
`user_preferences` that means the same in the app and on the website:
`uiLanguage`, `defaultSource`, `commentMarkers`, `xrefMarkers`, `mutedVoices`,
`resume` and `position` (`{"src","ref"}` — the first column of the stored
reader link), plus `updatedAt`. A `PUT` changes only the fields it carries; an
empty string clears a text field; `resume:false` forgets the position, as the
Preferences page does. `updatedAt` is `null` for a reader who never saved any.

The app compares only the website's `updatedAt` with the one it last saw: when
it differs, the website was used meanwhile and its values are taken. The
reader's look (style, accent) and the column layout stay web-only.

## 3. Endpoints

### 3.1 `GET /api/v1/health`

No auth, no quota, no BaseX query in the hot path. Returns JSON:

```json
{
  "status": "ok",
  "corpusHash": "9f2c…",
  "subsystems": { "mysql": "ok", "basex": "ok", "meilisearch": "ok" },
  "time": "2026-09-02T06:00:00Z"
}
```

`status` is `ok` only when every subsystem is; otherwise `degraded` and HTTP
503, so a dumb uptime pinger (curl + cron, or an external monitor) catches the
next thirteen-day Meilisearch nap on day one. Subsystem checks are cached ~30 s
so the endpoint cannot itself become load.

### 3.2 `GET /api/v1/texts`

The `/download` index, grown up: one JSON array (or XML/plain per `?format=`),
**all** editions — not only downloadable ones — because a consumer resolving
tokens needs the full picture:

```json
{
  "corpusHash": "9f2c…",
  "texts": [
    {
      "id": "bible-web",
      "abbreviation": "WEB",
      "token": "web",
      "translation": "World English Bible",
      "language": "en",
      "direction": "ltr",
      "license": "Public domain",
      "downloadable": true,
      "bytes": 10485760
    }
  ]
}
```

`downloadable` is computed by the same `isPublicDomain` check that will refuse
the download — generated from the corpus, so the list can never advertise what
the gate then denies (the property the current `/download` index already has;
keep it).

### 3.3 `GET /api/v1/texts/{src}/download`

⚖ Download capability moves behind the API. This route replaces `/download/{key}`
(migration in §8), inheriting its behaviour verbatim:

- default-deny `@license` gate, prefix-match "public domain", unchanged;
- `global*Seq` attributes stripped — but at **publish time** now, not per
  request (§6), which also removes the per-request BaseX `copy` cost;
- `Content-Disposition: attachment`, filename `{id}.xml`.

**Format: XML only in v1.** The Decided per-call format switch stands for
passage calls; for full editions, XML is the honest artefact — it *is* the
corpus document against `religious-text.xsd`, precomputable and streamable.
A full-edition JSON or plain-text serialisation would be generated per request
(the exact load the design is trying to kill) and would create a second
canonical form of a 10 MB document. `?format=json` on this route returns 400
with a body pointing at the passage endpoint. If a real consumer needs bulk
JSON later, that is a v1.1 conversation with a precompute answer, not a 400→200
flip.

Counts against the **download counter** in bytes actually served (a 304 counts
zero — §6).

### 3.4 `GET /api/v1/texts/{src}/{ref}` — passages

The core read. Parameters:

| Param | Values | Default | Notes |
|---|---|---|---|
| `format` | `json` `xml` `text` | `json` | ⚖ per-call; `Accept:` honoured as fallback |
| `mode` | `verses` `original` `continuous` `chapters` `titles` | `verses` | `text` format only; the ReaderLink tokens, no new flags |
| `comments` | `public` `mine`, comma-combinable | *(omitted = none)* | ⚖ optional per call, off by default |

- **JSON** is an envelope: edition metadata (including `direction` — plain text
  cannot carry it, so JSON always states it), the reference as normalised
  link-format notation, verses as an ordered array, and — when requested — a
  `comments` sidecar (§3.5's shape, one object per comment, refs and all).
- **XML** is the chapter as a **valid subtree of `religious-text.xsd`** — the
  same bytes you would cut out of the bulk download, one schema, never an
  API dialect. With `comments` requested, XML returns **400** (see §10 on the
  namespaced-sibling question — this draft recommends comments stay JSON-only).
- **`text`** renders through the reader's display-mode pipeline, so scriptio
  continua (`mode=original`/`continuous`) survives into the API instead of
  dying in a join-with-spaces renderer. UTF-8, `charset` declared, direction
  bare (documented loudly). `text` + `comments` is **400**, not silent
  omission: a client that asked for comments and cannot get them should be
  told, not left debugging an absence.
- Edition-bound notes (LUT1912 translator footnotes) ride only when `{src}` is
  their own edition — `forChapter`'s `sourceId` passthrough, no guessing. ⚖

### 3.5 `GET /api/v1/passages` — scattered references

The use case that shaped it (maintainer, review of this draft): *sometimes you
just want a couple of verses scattered from throughout the Bible.* One
edition, many places:

```
GET /api/v1/passages?src=kjv&refs=JHN.1.1,ROM.9.5,PSA.23.1-6
```

| Param | Values | Notes |
|---|---|---|
| `src` | source token | required; one edition per call |
| `refs` | comma-separated link-format refs | required; verses, ranges, chapters, books — whatever `RefListParser` accepts ⚖ (self-describing refs) |
| `format` | `json` `xml` `text` | as §3.4 |
| `mode` | display-mode tokens | as §3.4, `text` only |
| `comments` | `public` `mine` | as §3.4 |

- **Cap: 20 refs per call** — the `hl` param's max-12 precedent, loosened a
  little because this route *is* the point rather than a decoration. Over the
  cap: 400, naming the cap.
- Response groups verses **by ref, in the order asked**, each group labelled
  with its normalised ref, so `refs=ROM.9.5,JHN.1.1` round-trips in that order.
- These are chapter-window-sized BaseX reads — the reader's own query shape —
  under the request counter, which is exactly what that counter is for.
- Caching is honestly worse here: arbitrary ref combinations don't share cache
  keys, so responses get the corpus-hash ETag (scripture-only calls are still
  immutable between pushes ⚖) but only `max-age=300`, and no expectation that
  Caddy absorbs much. The load answer for this route is the quota, not the
  cache.
- `{src}/{ref}` (§3.4) stays the right door for "give me John 3" — one ref,
  clean cache key. This route is for the scatter.

### 3.6 `GET /api/v1/comments` — the payoff route

Comments with no scripture attached: what a channel embed wants, and nearly
free once comments are a sidecar. ⚖ Comments live outside the scripture
structure and refer to verses by reference.

| Param | Values | Notes |
|---|---|---|
| `ref` | link-format reference(s), comma-separated | required; `JHN.1.1`, `Q.2.255` — self-describing, `RefListParser`-compatible ⚖ |
| `src` | source token | optional; enables edition-bound notes for that edition only |
| `set` | `public` (default) `mine` | `mine` = own comments incl. drafts, response goes private (§6) |

Semantics carried from the design notes, all ⚖ or argued there:

- `public` = public-and-approved via the reader's own query; never anyone
  else's drafts/pending/rejected; own comments carry their state.
- **One comment, one appearance**, with its full reference list, including refs
  outside the asked-for passage — the cross-reference signal is the point.
- **Attribution always**: channel name + video link on every comment.
- No mute-list filtering — data interface, not personalised view.
- `publicId` (`cmt_…`) is the API identity *and* the permalink; a comment in a
  payload is one string away from a URL a human can open.
- Pagination: the reader's "first N" cap, same N, with a plain
  `truncated: true` marker. No cursor machinery in v1.

Response shape (JSON only, per the §10 recommendation):

```json
{
  "ref": ["JHN.1.1"],
  "comments": [
    {
      "id": "cmt_8kq2…",
      "url": "https://common-root.org/reader?comment=cmt_8kq2…",
      "channel": "Theological Apologia",
      "video": "https://youtube.com/watch?v=…",
      "refs": ["JHN.1.1", "ROM.9.5"],
      "state": "published",
      "body": "…"
    }
  ],
  "truncated": false
}
```

**`view=counts`** (2026-11-18) answers how many public comments each verse has,
with no bodies, so a chapter with more than the 200-comment cap can still
mark every verse (John 3 has hundreds). Channel comments, plus translator notes
when `src` names an edition; never personal. A comment citing several verses
counts on each, so the counts do not add up to a number of comments.

```json
{ "refs": ["JHN.3"], "counts": { "JHN.3.1": 13, "JHN.3.2": 5 } }
```

### 3.8 `GET /api/v1/crossrefs/{book}/{chapter}`

Verse-to-verse cross-references for one chapter: for each verse, the passages
related to it, most-voted first. Reference data (OpenBible.info, CC BY 4.0,
about 340,000 references, Protestant canon only), kept apart from comments.

| Param | Values | Notes |
|---|---|---|
| `{book}` | USFM code, any case | `JHN`, `1CO`; an unknown book is **404** `no_such_book` |
| `{chapter}` | integer ≥ 1 | a chapter without references is **200** with empty `verses` |

- Anchors and targets are in the **canonical (KJV) numbering**, edition-independent
  like comments; `numbering` says so in every payload.
- Targets are link-format refs (`ROM.5.8`, `PRO.8.22-30`, `PSA.89.11-90.2`). A range
  that runs from one book into the next keeps only its first verse.
- `id` (`xrf-…`) is stable across re-seeds, so a consumer can key on it.
- Negative-vote references are never served.
- **Attribution is in every payload** (`attribution`): the CC BY 4.0 credit travels
  with the data. Consumers that republish the references must keep it.
- Caching: `Cache-Control: public, max-age=3600`; the data changes only on deploy.

```json
{
  "book": "JHN", "chapter": 3, "numbering": "KJV",
  "verses": {
    "16": [
      { "id": "xrf-01a1…", "ref": "ROM.5.8", "votes": 984 },
      { "id": "xrf-01a1…", "ref": "1JN.4.9-10", "votes": 698 }
    ]
  },
  "attribution": {
    "source": "OpenBible.info",
    "url": "https://www.openbible.info/labs/cross-references/",
    "licence": "CC BY 4.0",
    "licenceUrl": "https://creativecommons.org/licenses/by/4.0/",
    "changes": "References with negative votes removed; ranges that cross into another book shortened to their first verse; books recoded to USFM."
  }
}
```

### 3.7 Attestation and `POST /api/v1/verify`

The maintainer's proposal, adopted: responses carry a tag computed from **the texts
plus a secret held server-side**, and a verify method accepts content claimed
to be from here and says whether it is.

**What it attests — be precise, because the claim is the product.** "Does this
quote match the edition?" needs no secret: the corpus is the ground truth and
a comparison answers it. The secret tag attests two things comparison cannot:
**provenance** ("this bundle was served by common-root.org, unmodified") and —
the quiet win — **past versions**: the corpus changes with every weekly
publish, and a tag over content + corpus hash verifies a download from *any*
prior publish by recomputation alone, with no archived corpora. For a project
whose whole premise is "check what the text actually says," a verifiable quote
is on-mission: an embed can carry a "verified" badge that resolves through
this endpoint.

**The tag:**

- `HMAC-SHA256(secret, canonical-form)`, where the **canonical form is
  defined, versioned, and documented** — edition id, corpus hash, normalised
  refs, verse texts, fixed separators, UTF-8, NFC. **Never the wire bytes**: a
  consumer who re-serialises the JSON, converts format, or gains a trailing
  newline must not break verification through no fault of their own. The docs
  page publishes the canonical-form recipe so a client can assemble it.
- Wire shape: `attestation: { "alg": "HMAC-SHA256", "kid": "k1",
  "corpusHash": "9f2c…", "canon": "v1", "tag": "…" }` in every JSON envelope
  (passages, scattered passages); on XML downloads, the same fields as a
  documented processing-instruction/comment block before the root element, so
  the document itself stays schema-pure.
- **`kid` is the rotation story**: secrets rotate; retired secrets are kept
  verify-only, keyed by `kid`, so a tag minted in March still verifies in
  November. Losing a retired secret silently invalidates every tag it minted —
  they live in the same backup regime as the database.
- A leaked secret makes forgeries verifiable — the tag is only as good as the
  secret's handling. Server-side env/file, never in the repo, rotated on any
  suspicion (rotation is cheap *because* of `kid`).

**Plain text carries the tag too** (maintainer, review): because the tag is over
the canonical form, attaching it to a text response cannot invalidate it. Two
carriers: every `format=text` response gets an
`X-CommonRoot-Attestation: kid=…; canon=…; corpus=…; tag=…` header; and
`?attest=1` opts into a delimited trailing block in the body carrying every
field verify needs — headers vanish when a response is saved or pasted, and
plain text is exactly the format that gets saved and pasted, so the block
makes a saved `.txt` a self-contained verifiable object. The block is excluded
from the canonical form by construction (only verse texts go in). Opt-in, not
default: `mode=original` piped into a renderer should not sprout a footer.
Docs state the honest limit: the block is data, not protection — anyone can
strip or alter it; its value is that *if* it verifies, the text is ours,
unmodified, for that corpus version. A missing block proves nothing either way.

**The verify method:**

```
POST /api/v1/verify
{ "src": "kjv", "corpusHash": "9f2c…", "canon": "v1", "kid": "k1",
  "refs": ["JHN.1.1"], "texts": ["In the beginning was the Word…"],
  "tag": "…" }
```

Response: `{ "valid": true, "attests": "served by common-root.org for corpus
9f2c…" }` — or `valid: false` with *no hint of why* (a why is an oracle for
forging). When `corpusHash` is current, the response may add
`matchesCurrent: true/false` as a courtesy comparison against the live corpus.
Cost: one HMAC, no corpus read for the past-version case. Body capped (64 KB,
say) — enough for any honest quote bundle, no use as a free hashing service.

**Auth tension, flagged not decided (§10):** the natural verifier is a skeptic
*without* an account — someone checking a quote in a video. That argues for
verify being **keyless with a per-IP cap**, but "API access needs an account"
is Decided ⚖, so the exception is the maintainer's to grant.

**Later, not now:** if embeds want client-side verification without calling
home, the upgrade path is an **Ed25519 signature with a published public
key** — same canonical form, verifiable offline and while the box is down.
One sentence in the docs reserving the possibility; nothing built.

A verify endpoint is a promise that someone's "verified" badge keeps working —
it sits behind the same health/uptime gate as everything else (§9).

### 3.10 `GET /api/v1/commentaries/{book}/{chapter}/{verse}` {#commentaries}

What every commentary in the corpus says about one verse — the phone app's
Commentary tab. Addressed like the cross-references (a USFM book code, then
numbers), because a commentary is read beside whichever Bible is open. Only
openly licensed commentaries are served: public domain or CC0, every part of a
combined licence.

```json
{ "ref": "JHN.3.16", "count": 12,
  "commentaries": [
    { "text": "mhc", "abbreviation": "MHC", "title": "Matthew Henry's Complete Commentary",
      "author": "Matthew Henry", "language": "en", "direction": "ltr", "licence": "Public Domain",
      "intros": [ { "heading": "…", "paragraphs": [ [ {"text": "…"} ] ] } ],
      "comments": [
        { "from": "JHN.3.1", "to": "JHN.3.21", "heading": "…", "source": "…",
          "paragraphs": [ [ {"text": "As "}, {"text": "Numbers 21:9", "ref": "NUM.21.9"},
                            {"text": "so must", "em": true}, {"text": "a note", "note": true} ] ] } ] } ] }
```

- **Coverage.** A comment stored on a range (`from`/`to`) answers for every
  verse in it, across a chapter end too. `to` is absent for a single verse.
- **Introductions.** On a chapter's first verse the chapter's `intros` come too,
  and on 1:1 the book's; absent otherwise.
- **Markup** is never sent. A paragraph is a list of runs: `text`, plus `em`,
  `strong`, `note` (a footnote, shown small) and `ref` (a link-format target)
  where they apply. Nesting is flattened (`em` inside a note has both).
- **Order** is by title; a client sorts by language itself.
- **Numbering** is each commentary's own: KJV for the Christian works, the
  Hebrew Bible's for the Jewish ones. Where they differ, a verse finds what is
  stored under its number in each.
- **Errors.** 400 `bad_ref` for a chapter or verse below 1; 404
  `no_such_book` for a malformed code; 503 `corpus_unavailable` when BaseX
  cannot be read. A verse nothing comments on is 200 with an empty list.
- Publicly cacheable for an hour.

## 4. Formats, summarised

| | JSON | XML | text |
|---|---|---|---|
| Passages | ✔ default | ✔ `religious-text.xsd` subtree | ✔ via display modes |
| Full download | — (400) | ✔ only form | — (400) |
| Comments | ✔ only form | 400 | 400 |
| Direction | in metadata | in the document | absent — documented |

`?format=` wins over `Accept:`; both beat nothing; UTF-8 everywhere. ⚖/prop.

## 5. Quotas and rate limits

⚖ Two counters, never one clever unit; the allowance must comfortably exceed
the honest maximal use (whole-corpus researcher) so abuse looks like 100×,
not 2×.

**Numbers — placeholders until the maintainer ratifies (§10):**

| Counter | Default allowance | Sized against |
|---|---|---|
| Downloads | **5 GB / month** | full PD corpus ≈ 63 editions × ~10 MB ≈ 650 MB → allowance ≈ 8 whole corpora |
| Requests | **20 000 / month** | reading every chapter of every PD edition ≈ 75 k? No: honest per-app use is hundreds/day; 20 k ≈ 650/day sustained |
| Burst | **60 requests / minute / key** | protects the box from loops regardless of monthly headroom |

- **Calendar month, UTC** (recommendation, §10): resets on the 1st. A rolling
  window is fairer at the margin but is a query over a request log; a calendar
  month is one counter row per key per month (`key_id`, `yyyymm`, `requests`,
  `bytes`) that a developer can also hold in their head ("resets on the 1st").
- Every response carries `X-RateLimit-Limit`, `-Remaining`, `-Reset` for the
  counter it consumed (download responses report the byte counter). Over the
  line: **429 + `Retry-After`** ⚖ — the reset moment for monthly counters, next
  minute for burst.
- The burst limiter is in-app (a per-key token bucket in memory — one box, no
  distributed state needed). Additionally a **per-IP ceiling in Caddy** on
  `/api/*` (say 120/min/IP) so unauthenticated junk — bad keys, scanners, the
  crawler swarm probing — is shed before Spring wakes up. That per-IP limit is
  infrastructure hygiene, not an anonymous tier, and implies nothing for the
  open-vs-keyed question.

## 6. Caching — what makes this affordable

⚖-adjacent: this section is the load-control motivation made concrete.

- **Publish-time precompute.** The weekly publish already change-gates on a
  corpus hash. At that moment, for each public-domain edition, write the
  stripped (`global*Seq`-free) XML to disk. `…/download` then **streams a file
  and increments a counter** — I/O and one UPDATE, BaseX untouched. This
  resolves the noted Caddy-vs-quota tension the only way that keeps score:
  the request reaches the app, but the app does almost nothing.
- **ETag = corpus hash** (per-edition: hash + edition id) on downloads and on
  scripture-only passage responses. Scripture is immutable between pushes ⚖,
  so repeat pulls are 304s that cost a header comparison and count zero bytes.
- Passage responses *without* comments: `Cache-Control: public, max-age=3600`
  + the strong ETag. *With* `comments=public`: no ETag from the corpus hash,
  `max-age=60` — comments move between pushes ⚖. *With* `mine` anywhere:
  **`Cache-Control: private, no-store`** — drafts must never touch a shared
  cache ⚖.
- Passage reads do hit BaseX (unlike downloads), which is fine: they are the
  reader's own chapter-sized queries, and the 3600 s public cache means Caddy
  can absorb repeats if a passage ever gets hot.

## 7. Errors

One JSON error shape everywhere (even when `format=text` was requested — an
error is not a passage):

```json
{ "status": 429, "error": "quota_exceeded",
  "message": "Monthly request allowance used. Resets 2026-10-01T00:00:00Z.",
  "docs": "https://common-root.org/api/docs#quotas" }
```

| Status | When |
|---|---|
| 400 | bad ref/token/format, refused combination (`text`+comments, XML comments, JSON download) |
| 401 | missing/revoked/malformed key; key in query string (with the why) |
| 403 | licence gate ⚖ — same wording spirit as today's `/download` refusal |
| 404 | unknown source/reference — with a pointer to `/api/v1/texts` |
| 429 | quota/burst — always with `Retry-After` ⚖ |
| 503 | `health` degraded; also honest answer during publish swap |

## 8. Migration: `/download`, and the About promise

⚖ The copy change travels with the feature; `about.sources.download` becomes
false in all 13 bundles the day a key is required.

Sequence, assuming key-required is confirmed:

1. Ship `/api/v1` complete with self-serve instant key creation — the
   replacement promise ("a free account, a key in one click, and the whole
   corpus is yours") must be true *before* the old one is retired.
2. Flip the 13 bundles' download sentence in the same deploy.
3. `/download` (index) keeps returning 200: a plain-text pointer at
   `/api/v1/texts` and the docs page — it is likely bookmarked and linked.
   `/download/{key}` returns **410 Gone** with the same pointer. No silent
   redirect that would quietly re-open an unmetered path, and no long
   double-serving window during which the About page lies one way or the
   other.
4. A human docs page at `/api/docs` (one static page: auth, quotas, the six
   routes, a `curl` example that works when pasted) ships with step 1 —
   clickable `?format=` examples are the reason `?format=` exists.

## 9. Prerequisites, restated as a gate

⚖ Before the first external consumer: `health` endpoint (§3.1) + an external
uptime check pointed at it + the burst limiter (§5). These are inside the v1
scope on purpose — phase 0 below, not a follow-up. An API is a promise that
someone else's site keeps working.

## 10. Recommendations on the open questions

Each is a recommendation with its reason; none is settled until the maintainer says so.

1. **Quota numbers:** 5 GB + 20 000 requests + 60/min burst (§5). Sized so the
   honest whole-corpus researcher never notices the meter exists.
2. **Calendar month vs rolling 30 days:** calendar month, UTC. One counter row,
   explainable in five words, and the failure mode (a heavy user waits until
   the 1st) is benign at these allowances.
3. **Key-required vs open-but-metered downloads:** the dissent stays recorded
   in `api-design.md` and is not re-argued here; this spec is written
   key-required as the maintainer is leaning. One observation for the decision, not an
   argument: §8's sequencing means the open-door About sentence is replaced,
   never briefly false — which answers the strongest practical objection.
4. **Comments in XML:** **JSON-only.** The one-schema promise ("a chapter from
   the API and from the bulk download are the same bytes") is worth more than
   XML feature-parity, and a namespaced sibling would still be a wire format
   someone parses and we then can't change. Nothing about JSON-only forecloses
   a later `<cr:comments>` sibling; shipping one *would* foreclose changing it.
5. **Plain text + comments:** refuse, 400 (§3.4). Silent omission is a
   debugging session shipped to someone else.
6. **Per-IP limiting for an anonymous tier:** no anonymous tier exists under
   key-required, but a per-IP ceiling in Caddy ships anyway as infrastructure
   (§5) — it is what actually meets the crawler swarm at the door.
7. **First consumer:** design and document against **channel embeds** —
   `GET /api/v1/comments?ref=…` is the route the docs page leads with, and the
   outreach thread gets "here is a snippet that puts your argument, credited
   and linked, on your page" as its opening line. "Developers in general" are
   served by the same routes without being designed for.
8. **Is `verify` keyless?** Recommend **yes** — keyless, per-IP capped, body
   capped. The verifier the feature exists for has no account and should not
   need one to distrust a quote. This is a one-route exception to the Decided
   key requirement, so it is explicitly the maintainer's call (§3.7).
9. **Scattered-refs cap:** 20 per call (`hl`'s 12, loosened). A number to
   ratify, not a principle.
10. **HMAC now, signature later:** HMAC-SHA256 with `kid` rotation for v1;
    Ed25519 offline verification only if an embed consumer actually asks
    (§3.7). The canonical form is the part to get right first — it outlives
    both algorithms.

## 11. Build order (each step shippable alone)

| Phase | Contents | Note |
|---|---|---|
| 0 | `health` + external uptime check + Caddy per-IP ceiling | valuable even if the API stalls here |
| 1 | key model (hash, prefix, multi-key, UI) + auth filter + counters + burst limiter | no new data served yet; testable with a stub route |
| 2 | `texts` list/detail + publish-time precompute + `download` behind the key + §8 migration + docs page + 13-bundle copy flip | the Decided core, delivered |
| 3 | passages: chapter route + scattered `refs` route (`format`/`mode`/`comments`) | reuses reader queries |
| 4 | attestation tags + `POST /verify` | canonical form specified in phase 3's docs, tags added to phase 2's downloads retroactively |
| 5 | `comments` by ref + embed snippet for outreach | the payoff, aimed at the first consumer; "verified" badge uses phase 4 |

Phases 0–2 are the smallest thing that honours every Decided item. 3–5 can
trail by weeks without anything on the About page being untrue.

---

*Not covered here, deliberately: write access of any kind, key management via
API, search over the API, webhooks. Each is a scope door best opened by a
consumer who exists. (Verse-range retrieval was on this list; the maintainer's review
pulled it into scope as §3.5.)*
