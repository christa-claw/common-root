# Changelog

All notable changes to **Common Root?** will be documented here. The format is
loosely based on [Keep a Changelog](https://keepachangelog.com/) and the project
follows [Semantic Versioning](https://semver.org/) (with the pre-1.0 conventions
described below).

## Versioning convention

- **`0.0.x` — pre-alpha.** Rapid iteration; PATCH bumps for every feature or
  bug fix. Features and fixes share the same digit because the product is
  changing under the hood every commit.
- **`0.x.y` — alpha / beta.** Once the reader is feature-complete enough to
  share, `0.1.0` is the first beta. MINOR (`y` in `0.x.y`) ⇒ feature.
  PATCH (`x` in `0.x.y` after the dot we don't have yet) ⇒ bug fix on top of
  the current beta.
- **`1.0.0` — first stable.** From there, standard SemVer: MAJOR (breaking),
  MINOR (feature), PATCH (fix). The website went to 1.0.0 with the public
  launch of the phone app (the release after 0.12.9).

### The phone app's version (adopted 2026-11-19)

The app (`mobile/`, versioned in `app.json` and `package.json`) shares the
website's MAJOR.MINOR and keeps its own PATCH: **an app build takes the
MAJOR.MINOR of the website release it was built and tested against, and the
next PATCH not yet used for that MAJOR.MINOR.** App 1.0.1 was built against
website 1.0.0; if the website is at 1.3 when the app next ships, that build is
app 1.3.0. The app does not release just because the website did, so its
number jumps when it next ships, and its MAJOR.MINOR always says which website
it was tested with. Android orders builds by the separate `versionCode`, which
EAS increments (`appVersionSource: remote`), so the jumps never matter there.

### SNAPSHOT semantics

Between releases the pom version carries a `-SNAPSHOT` suffix (the Maven
convention for "in-development, not-yet-released"). The version badge in the
reader toolbar reads e.g. `v0.0.2-SNAPSHOT` so you can always tell at a glance
whether a running build is a tagged release or an in-progress build.

The per-release ceremony is small:

1. While developing: pom version stays at e.g. `0.0.2-SNAPSHOT`. Commits accrue
   under the `[Unreleased]` section at the top of this file.
2. To cut the release: bump the three poms to plain `0.0.2`, move the
   `[Unreleased]` entries under a new `[0.0.2] — YYYY-MM-DD` heading, **run
   `python3 docs/build_docs.py`**, commit ("Release 0.0.2"), tag `v0.0.2`, push
   both branch and tag.
   Then, still at the release commit, **`scripts/publish/publish_public.sh
   publish`** — it exports the allow-listed paths (`scripts/publish/public-paths.txt`)
   into the checkout of the public mirror (`../common-root`), sweeps the export
   for anything that must not leave, and makes the one public commit per release,
   "Release 0.0.2", tagged the same. It refuses on a snapshot version, a dirty
   tree, a missing tag or a sweep finding.
3. Immediately after: bump the three poms to `0.0.3-SNAPSHOT`, commit
   ("Bump to 0.0.3-SNAPSHOT"), push. A fresh empty `[Unreleased]` section goes
   at the top of this file.

**The documentation is rebuilt in every release.** `docs/build_docs.py` renders
the overview from the same prose the edition pages carry, so a release that skips
it ships a site saying one thing and a document saying another — and the
documents are what people forward to someone who will never open the site. It is
part of step 2, before the release commit, so the regenerated files land in that
commit rather than trailing after it. `git status --short docs/` should be clean
once it has run and been staged; anything still dirty means the build produced
changes nobody committed.

**A SNAPSHOT is never promoted to production.** Prod pulls `app:latest`, so
publishing a snapshot image under that tag deploys it whether or not anyone
meant to, and the badge in the toolbar then names a version that cannot be
checked out. Prod images are built from the release TAG, not from `main`:
`gh workflow run "Build and publish app image" --ref v0.6.8`. CI enforces this —
the build fails on a `-SNAPSHOT` version unless `allow_snapshot` is set, and a
snapshot built that way is never tagged `:latest` and never deployed. If a fix
needs to ship, it needs a release; that is the whole cost of the rule and it is
worth paying.

All three poms (`pom.xml`, `app/pom.xml`, `ingestion/pom.xml`) move in lockstep
— the two child poms reference the parent via `<parent><version>...`.

Each release gets a Git tag (`git tag v0.0.1 -m "..."`). The version is
filtered from `pom.xml` into `application.properties` at build time and shown
in the reader toolbar and About-page nav.

---

## [Unreleased]

## [1.3.18] — 2027-01-02

### Fixed
- **Claiming a channel can no longer be used to fill a channel's inbox.** Each press of
  "Send confirmation link" used to start a new claim and mail the channel again, even after
  its claim was proven or approved. Now an open link is shown again instead of resent, a
  channel gets at most one confirmation mail a day whoever asks, and a claim can't start for
  a channel the person already holds, or that someone else has claimed (ask its owner to be
  added), or while their claim waits for review. Approving a claim closes the claimant's
  other open claims for that channel, so none can reach review a second time.
- **Claim pages:** the review page says its times are UTC; the confirmation page no longer
  reads "…on Common Root?."; the code instructions name the "Check now" button.

### Added
- **A mail when you're added to a channel's team,** saying who added you. Adding someone
  already on the team is refused rather than repeated.
- **Phone app 1.3.3:** Settings has "Claim your channel on the website", opening the
  claim page, in all 14 of the app's languages. On /app and Google Play's open testing.

## [1.3.17] — 2027-01-02

### Added
- **The main passage of a Calvary Chapel Helsinki service.** The church teaches through
  the Bible book by book, so each Sunday service now has a comment on its main passage,
  attached to every verse of it and opening as one column, with the sermon's other points
  beside it. The first night added 938 entries.
- **Comments:** the nightly run of 2027-01-02 added 1,009 arguments.

### Changed
- **Alpha & Omega's answer shows no longer put the other side's words in James White's
  mouth.** On 16 recent shows the audio was split by voice, and the comments were
  re-extracted from White's own words, with the clips he answers kept apart: 79 comments
  replaced by 107. A clip played for minutes used to come out as his view (Steven
  Anderson's case against limited atonement, say).

## [1.3.16] — 2027-01-01

### Added
- **Comments:** the nightly run of 2027-01-01 added 851 arguments, plus 1,042 from the
  whole-transcript pass across the channels.

### Fixed
- **A comment citing consecutive verses opens them as one passage.** Matthew 3:1, 3:2 and
  3:3 used to be three buttons and, with "Open all", three columns. They are now one
  button, "MAT 3:1-3", opening one column with the three verses highlighted.

## [1.3.15] — 2026-12-31

### Added
- **Comments from two Helsinki churches:** Calvary Chapel Helsinki (176 comments) and
  Helsinki Vineyard (4), extracted from their sermons as Christian channels.
- **Comments:** the nightly runs since 1.3.14 added 186 arguments across the channels.
- **The canon legend in all 13 languages.** Its explanatory text is translated; the chip
  labels and marks stay in English until their wording is agreed.
- **Removed texts, and an answer for a copied link to one.** The King Fahd Complex
  declined on 2026-12-31 and asked that none of its editions appear on the site, so its
  eight riwāyāt came off it that day. A saved reader link to one used to open another
  edition with no word of why. Now the reader says which edition was removed, when and
  why; `/edition/<ABBR>` says the same instead of "page not found"; and `/texts` lists
  every removed text under "Removed texts", with the day and the reason. Only the name
  is kept. The list (`removed-editions.tsv`) also withdraws what it names, whatever
  `CORPUS_WITHDRAWN` says.

### Changed
- **The readings of the Qur'an page no longer links the Complex's editions.** Its 16
  side-by-side links open the verse once in the Uthmani text at Ḥafṣ's number, and it
  no longer says the site carries the eight riwāyāt.

### Fixed
- **Claiming a channel by email when the channel has two addresses.** PfanderFilms keeps
  two outreach addresses in one field; the mailer accepts one per recipient, so the
  confirmation silently failed. It now goes to each address, the claim page masks both,
  and the evidence names the mailboxes.
- **Jay Smith's arguments point at real verses.** 50 cards across PfanderFilms and The
  Jay Smith Show carried a reference beyond a chapter's length, mostly caption slips
  ("Genesis 3:8-9" as 3:89, "Song of Songs 5:16" filed under Psalm 5). Each was checked
  in the transcript and corrected or dropped; summaries repeating a wrong number now match.

## [1.3.14] — 2026-12-30

### Added
- **Corpus:** the Torah Temimah on the Torah (Barukh HaLevi Epstein, Vilna 1904),
  Hebrew, Public Domain: 2,754 comments on all five books, as `TORAHTEMIMAH-TOR-HE`.
  Promoted from staging into `religioustext` (184 texts). The fragmentary English
  community translation stays out.
- **Claiming a channel** (`/claim`, linked from the profile page). A person with their own
  account proves they speak for a channel, by a confirmation link sent to the channel's
  outreach address (confirmed with a button, so mail scanners can't confirm it) or by a
  one-time code put in the channel's YouTube description. Proven claims wait on a new admin
  page, `/admin/claims`, with their evidence; approving creates the channel's member group
  and access list with the claimant as owner, and the owner then adds their team. Channels
  still get a group and list only when a claim is approved. New table `channel_claims` (V34).

### Changed
- **Password reset no longer works for a channel's account.** It used to be the way to
  claim a channel, with no review and one shared login; claims now go through `/claim`.
- **Public mirror leak sweep:** no longer refuses "Christa" attributions. Christa
  Claw is the project's public pseudonym, already the author of record on every file.

## [1.3.13] — 2026-12-30

*Corrected after release:* an earlier version of this entry listed the Torah
Temimah on the Torah (Vilna 1904) under Added. The nightly fetch only entered it
in the commentary catalogue; it is not in the corpus yet, and the corpus is
unchanged at 183 texts.

### Added
- **Editing a topic's access from the topic itself.** An admin sees an
  `ACL: <name>` link under each topic's breadcrumb (`ACL: Islam`,
  `ACL: custom`, `ACL: custom (from Holy Spirit)`, `ACL: site default`);
  nobody else sees it. It opens an editor that says where the topic's access
  comes from and lists its grants. Changes are staged and applied together by
  **Save**, which first copies the ACL into the topic's own custom one, so
  only this topic and the subtopics inheriting from it are affected; Cancel
  discards them. **Use a shared ACL** points the topic at the system default,
  a religion's ACL or any named one, and **Reset to inherited** drops its own.
  `TopicAccess` had the copy-on-write and reset operations since 1.3.11, but
  nothing called them.
- **Topics translated:** the Messiah in Swedish, German, Spanish, French,
  Italian, Russian, Arabic and Hebrew.

### Changed
- **`/admin/acls` says what each ACL governs.** The topic group ACLs showed as
  "unattached", because the list only checked whether an org used an ACL as
  its default; topics reach theirs by machine key. They now read
  `Topics · N topics use this`. Org ACLs read `Comments · org` instead of
  `system`, and the editor's warning matches the ACL: only the system default
  warns about platform-wide permissions.
- **ACL labels without "default"** (V31–V33, only where the label is still the
  generated one): the topic groups are `Judaism`, `Christianity`, `Islam`,
  `Latter-day Saints` (were `Topics — <religion>`); an org's ACL is the org's
  name alone (was `<name> default ACL`); the system ACL is `System —
  permissions for anything without an ACL of its own`.

### Fixed
- **Editing a shared ACL chosen for a topic would have changed it for
  everything using it.** `TopicAccess.ensureCustomAcl` treated any ACL the
  topic pointed at as its own; it now copies every non-custom ACL first.
- **The dev test-data seeder gave Bible editions channel ACLs.** It
  provisioned every system account, which includes the editions' footnote
  accounts (World English Bible, 和合本 1919, KJV, Lutherbibel 1912). It now
  skips `*@editions.common-root.org`. Dev only; prod never runs it.

## [1.3.12] — 2026-12-29

### Fixed
- **1.3.11 could not start.** V29 declared `topic_acls.acl_id` as `CHAR(40)`.
  Every id column in this database is `VARCHAR(40)`, because every one is
  mapped `@Column(length = 40)`, which Hibernate validates as VARCHAR — and
  `ddl-auto=validate` makes that fatal rather than cosmetic: the
  SessionFactory fails to build, no EntityManager is created, and the
  application exits. V29 was written from V11 without noticing that **V12
  exists for precisely this reason** and had already converted the V11
  access-control columns, quoting the identical error. **V30** converts the
  column and the release boots. Prod ran 1.3.11 for about a minute before
  being rolled back to 1.3.10; the schema change itself applied cleanly and
  was left in place.
- **`topic_acls.acl_id` now carries its foreign key.** V29's header claimed it
  was a soft reference with no FK, "as V11". Wrong on both counts: V11
  declared `fk_comments_acl` and V12 recreated it, so a comment's `acl_id` is
  a real FK to `acls(id)`. V30 adds `fk_topic_acls_acl` with `ON DELETE
  CASCADE` — cascade rather than the comments' `SET NULL` because `acl_id` is
  `NOT NULL` here, so a topic with no ACL is a topic with no row, which is
  what inheriting means. Deleting a custom topic ACL in the admin editor now
  drops the pointer and the topic inherits again; before the constraint it
  left a row pointing at an ACL that no longer existed.

### Known gaps
- **Nothing in the test suite boots the Spring context.** There is no
  `@SpringBootTest` anywhere, so 696 passing tests say nothing about whether
  the application starts, and a schema-validation failure reaches production
  unopposed. That is the gap this release was caught by rather than protected
  from, and it wants a context-load smoke test against a real MySQL before the
  next migration.
- The gaps listed under 1.3.11 are unchanged: no topic-context editor, so a
  single topic cannot yet differ from its group; `orphanedAclNames()` is only
  logged; `ApiAuthFilter.guestMay` still refuses `/api/v1/topics/{slug}`.

## [1.3.11] — 2026-12-29

### Added
- **Topics take part in the one access-control mechanism.** 1.3.10 gave topics
  their own resolution by naming convention; this replaces it. A topic now
  points at an ACL the way a comment does, so both edit modes of
  access-control §4a work on it: edit in the topic's context and it is
  repointed at a copy-on-write custom ACL, leaving everything else that
  inherited the same ACL untouched; edit a shared ACL directly and every topic
  still inheriting it moves. The pointer needs somewhere to live — a comment
  carries `acl_id` on its own row, a topic is Markdown on the classpath with no
  row at all — so **V29** adds `topic_acls(slug, acl_id)` and nothing else.
  That side table is the whole concession: above it the model is unchanged,
  same `Acl`, same `Ace`, same `cloneAcl`, same resolution call.
- **Inheritance runs up the topic tree.** A topic's own ACL, else the nearest
  ancestor topic's by `TopicCatalog.trail`, else its group's
  `topics:<religion>`, else the system default. Speaking in tongues follows
  Gifts of the Spirit follows Holy Spirit, which is what a reader would expect
  and what 1.3.10's religion-only inheritance could not express.
- **The four group ACLs are provisioned at boot** and appear in the admin ACL
  editor, which is what 1.3.10 promised and did not deliver: nothing created
  them, so that screen listed only the system default.
- **PfanderFilms** (Jay Smith) in the channel map, with both of his addresses.

### Changed
- **Group ACLs are provisioned OPEN, at `world read`.** Deliberate, and more
  permissive than the site has ever been — a topic body has always needed an
  account. It puts the mechanism into service with every topic link working for
  a reader without one; `world` then drops to `browse` per group in the admin
  editor, leaving titles and summaries public and the bodies behind an account.
  Only a group's first boot writes its grants, so a restart never re-opens a
  group that has been lowered. Anything crawled while a group is open stays
  crawled.
- **`forkAclByName` is gone, replaced by `AclService.cloneAsCustom`.** 1.3.10
  shipped forks marked `custom = false` so they would show in the admin editor.
  That was a second mechanism beside the one comments use, which is exactly
  what this subsystem is supposed not to have. Per-object ACLs are custom again
  and hidden from that list, as a comment's are; what belongs in the list is
  the shared group ACL, and now is.
- **The provisioner creates no per-topic ACLs.** An earlier cut created one for
  every topic at boot. That would have retired the shared ACL on day one —
  every topic pointing at a private copy means editing `topics:islam` moves
  nothing.
- Build tarballs, pilot extractor output and editor swap files are ignored, so
  a stray `_build-src.tgz` can no longer fail the publish script's clean-tree
  check mid-release.

### Known gaps
- **No topic-context editor yet.** `ensureCustomAcl` is reachable from the
  service and from nothing else, so a single topic cannot yet be given access
  that differs from its group. Group-level control through the admin ACL editor
  is the whole of the UI for now.
- `orphanedAclNames()` is logged at boot but still has no other wiring. A
  topic's pointer is keyed on its slug, which is a filename; renaming a draft
  orphans it and the topic silently falls back to inheriting.
- `ApiAuthFilter.guestMay` still refuses `/api/v1/topics/{slug}` outright, so
  the phone app asks for an account where the website now does not. Unchanged
  from 1.3.10, and still a follow-up.

## [1.3.10] — 2026-12-29

### Added
- **Per-topic and per-group access control.** A topic's readability is now an
  ACL rather than a boolean: `topic:<slug>` overrides `topics:<religion>`, and a
  topic with neither resolves to the rule the site shipped with, so nothing
  changes until an ACL is created. `BasicLevel.browse` does what it has always
  meant — the breadcrumb, kind, title, summary and subtopic links, but not the
  body — and `read` adds the body. Access is keyed on the English topic, so a
  translation inherits the access of the page it translates. The index and group
  pages stop telling a visitor that reading needs an account once every topic
  they list is open to the world. The ACLs are named rather than custom, so they
  show up in the admin ACL editor and need no new screen.
  The API is deliberately stricter for now: `ApiAuthFilter.guestMay` still
  refuses `/api/v1/topics/{slug}` outright, so the phone app asks for an account
  where the website may not. Fail-closed, and a follow-up.
- **Copy-on-write ACLs for objects addressed by name.** `forkAclByName` clones
  whatever an object inherits into an ACL of its own (the object-context edit of
  access-control §4a), `removeAclByName` puts it back to inheriting, and
  `listByNamePrefix` lists a convention-named family. `createNamedAcl` now takes
  an explicit machine key. Unlike a comment's fork these are not marked custom,
  so they appear in the admin ACL editor: `custom` hides per-object ACLs because
  there may be millions of comment ones, where a topic's is one of a couple of
  hundred and has to be editable somewhere. On topics: `ensureOwnAcl`,
  `resetToInherited`, `hasOwnAcl`.
- **`TopicAccess.orphanedAclNames()`** — topic ACLs whose topic is gone. A
  comment's fork is keyed to an immutable id; a topic's is keyed to its slug,
  which is a filename, so renaming a draft silently drops its ACL and the topic
  falls back to its group. Where the ACL was restricting the page, falling back
  opens it. Nothing calls this yet; it wants wiring into a startup check before
  topic-level restriction is relied on.
- **Topic: concealing the faith under threat** (Judaism, comparison, also
  Christianity and Islam). Permitted concealment under persecution across the
  three traditions: Matthew 10:16 and the flight from city to city, the Hebrew
  midwives and Rahab, Peter at Antioch, the three Jewish exceptions, the Qur'anic
  dispensation, and Spain between 1492 and 1609, where the conversos, the Oran
  fatwa and Calvin's Nicodemites answered one pressure three ways.

### Changed
- **The taqiyya page carries Matthew 10:16 and 10:23.** It already set out the
  Christian material — the midwives, Rahab, Peter's denial, Augustine — but not
  the verse Christians cite for prudence in hostile settings, which sits in the
  same discourse as the denial warning it did quote. Those who allow concealment
  and those who forbid it both read Matthew 10, and the page now says so.
## [1.3.9] — 2026-12-27

### Added
- **Translated topics.** The site and the phone app now show a topic in the reader's language
  where it has a translation (Trinity, Atonement and the Shema, in 13 languages), with a note
  that it was machine-translated and not yet checked by a native speaker, and a link to the
  English. Every other topic stays in English. The notice itself is now translated into all
  14 languages, on topic, About and edition pages alike.
- **Subtopics in the phone app.** A religion's screen lists each topic's subtopics beneath it,
  a step in, as the website does (Gifts of the Spirit under Holy Spirit, the father, mother
  and children under the family).
- **Share in the phone app.** The verse and topic screens have a Share button that opens the
  phone's own share sheet (text messages, WhatsApp, email, Copy…) with the verse's words or the
  topic's title and its link on common-root.org, so it works for anyone, with the app or without.

## [1.3.8] — 2026-12-26

### Added
- **Topics:** The family, across the traditions, with three subtopics: the
  father, the mother, and sons and daughters. Each sets out the roles the
  scriptures give, whom each member submits to, and how authority in the
  home is to be used, with the readings that differ (headship or
  partnership, the readings of Quran 4:34, discipline, inheritance), each
  attributed. Sons and daughters opens with Jesus at twelve, "subject unto"
  Joseph and Mary (Luke 2:42–52).
- **Topics:** The gospel: what the New Testament calls the good news, Paul's
  summary in 1 Corinthians 15, and how the churches preach it, from penal
  substitution (the wrath deserved, borne by Christ) to satisfaction,
  victory and theosis, with the Latter-day Saint first principles and the
  Jewish and Islamic readings, each attributed.
- **Topics:** Repentance across the traditions: *teshuvah*, *metanoia* and
  *tawba* in the scriptures and in each tradition's practice, with three
  questions: whether repentance alone is enough, confession to God or to a
  priest or bishop, and whether any sin is beyond it.

### Changed
- **Android app page:** /app now sends readers to the app on Google Play,
  with the APK kept in its own section for phones without Google Play, and
  a note on moving from the APK to Google Play (14 languages).

## [1.3.7] — 2026-12-23

### Added
- **Subtopics.** A topic can now sit under another topic, any topic in any
  religion, with a `Parent: **slug**` line, to any depth: Speaking in tongues
  under Gifts of the Spirit under Holy Spirit. On a religion's page a
  subtopic shows as a tree of links beneath its parent's card instead of as
  a card of its own; a topic page lists its subtopics after its text, under
  "Subtopics" (in all 14 languages); the breadcrumb runs through the parents.
  The address of a page does not change. The topic API gives each topic its
  `parents`. A test pins that every parent named exists and that the tree
  has no loops.
- **Tables in topics.** A topic draft can now use a Markdown pipe table. The
  website draws it as a table that scrolls sideways on a narrow screen; the
  topic API gives each row as a paragraph (first cell in bold, then one
  `Column: value` line per column), so the phone app shows it without an
  update. The tables on Gifts of the Spirit, the five ministries, Fasting,
  Prayer and the manuscripts page showed as raw `|` text before.
- **Topics:** ʿĪsā (Jesus in Islam); Fasting, Prayer and Ruach ha-kodesh
  across the traditions; Gifts of the Spirit and Speaking in tongues, the
  first subtopics. Beneath Gifts of the Spirit, a page for each gift in
  Paul's lists (wisdom, knowledge, faith, miracles, prophecy, discerning of
  spirits, interpretation of tongues, helps, administration, serving,
  teaching, exhortation, giving, leadership, mercy), each saying which
  traditions hold that it ceased; Healing moves under it too.
  The five ministries of Ephesians 4:11 under The Church, with new pages for
  the prophet, the evangelist and the pastor; Teaching is listed there too.
  A subtopic from another category keeps its own place as well: the Apostle
  stays among the disciples and Healing under Sin and salvation, while both
  are listed under their parents.
  Latter-day Saint topics: the Restoration, the Book of Mormon, the
  priesthood, temples and eternal marriage, baptism for the dead, and sacred
  garments, each with the other traditions' readings beside it.
  The manuscripts of the scriptures: how early the surviving copies of the
  Hebrew Bible, the New Testament, the Quran, the hadith and the Book of
  Mormon are, how many survive, and how they compare with ancient historians.
  It sets out, attributed, Jay Smith's case that the Quran was still being
  shaped after Uthman, as a dated timeline beside the traditional account,
  with the answers of Muslim scholars and historians.
  The Shema in Arabic, Hebrew, German, Spanish, French, Swedish, Italian,
  Russian, Turkish and Hindi.
- **About:** the King Fahd Complex is credited in the list of sources.

### Fixed
- Topic citations of Sahih Muslim now give the familiar (Abd al-Baqi) number
  with the book and hadith, "Muslim 1406 (book 16, hadith 32)", in place of
  the site copy's running number ("our copy 3429"). All 38 were checked
  against sunnah.com; three had given the running number as the familiar
  one (165, 3608, 6633 → 43, 1456, 2605).
- Topic tables are drawn wider than the text column, up to 1280px.
- `[[ABBR|text]]` cross-links in an edition page's paragraphs render as
  links instead of raw brackets, and the Shia Four Books and Nahj
  al-Balagha pages link to each other again.
- A topic opened from another topic, or from a topics list, now starts at the
  top of the page; it used to open at the previous page's scroll position.
  Back, forward and reload still leave the position to the browser.

## [1.3.6] — 2026-12-21

### Added
- **Mutʿah (fixed-term marriage),** a new Islam topic under practice: the Qurʾān
  verse it rests on, the Sunni and Shia hadith on its permission and
  prohibition, and each side's reading attributed to those who hold it. Like
  every topic, reading it needs an account.
- **Info pages for the Shia collections** that went live in 1.3.5 (al-Kāfī, Man
  lā yaḥḍuruhu al-faqīh, Tahdhīb al-aḥkām, al-Istibṣār, Nahj al-balāgha), in all
  14 languages, each saying its English is a machine translation.
- **The Atonement in Arabic, Hebrew, Hindi, Japanese, Russian, Turkish and
  Chinese, and the Shema in Finnish,** as machine-translation drafts.
- **Terms of use at `/terms`,** public and in all 14 languages: reading, the
  texts' own licences, AI-generated audio and machine translations, accounts
  (16 and over), what a published comment may not contain, that what you write
  stays yours, and how reports and moderation work. The sign-up form links to
  it ("Creating an account means you accept the terms of use"), the privacy
  page and the terms link to each other, and it is in the sitemap. Google Play
  asks for its address.

### Fixed
- **Browsers no longer fill a saved login into the sign-up form.** With no hints
  to go by, a browser put a saved e-mail address into Display name and a saved
  password into Password. The sign-up, password reset and account forms now say
  what each field is (username, nickname, new or current password), so the
  browser offers a fresh password for a new account instead.

## [1.3.5] — 2026-12-18

### Added
- **Canon marks in the reader: which traditions hold the open book as
  scripture, and on whose authority.** A small bounded row under the
  navigation carries one mark per tradition — `Jud● Chr● Isl≈` on Genesis
  — with the standing shown by colour *and* by a glyph (`●` canonical,
  `◉` second tier, `○` disputed, `≈` confirmed as prior revelation,
  `·` outside the canon), so the row reads in monochrome and for a
  colour-blind reader. Tapping it opens the legend without leaving the text.
  - **A group gets one mark only when every tradition in it is recorded and
    all of them agree.** So the row is *longest* on exactly the books the
    traditions argue about: Genesis takes three marks, Tobit five, Revelation
    five. Where the table is silent about a tradition, no group speaks for it.
  - **Every cell cites its authority** — Trent session 4, Article VI, Bava
    Batra 14b, the Peshitta, the Ethiopian broader canon — and a group's mark
    keeps each member's own citation, because agreeing on a conclusion is not
    agreeing on a reason.
  - **Islam is recorded as Sunni, Shia and Ibāḍī** even though all three
    receive the same Qur'an and therefore always collapse to one mark today.
    They are stored apart because the hadīth canons genuinely differ, and that
    day should not need a schema change.
  - **Where the Qur'an names a prior book** — the Tawrāt, the Zabūr, the
    Injīl — the mark says *confirmed as prior revelation*, not canonical and
    not rejected. No claim is made about books it does not name.
  - Status vocabulary, the tradition axis and the table are in a new
    `org.religioustext.app.canon` package, keyed by book code rather than
    stamped onto every edition's documents.
- **Send feedback in the phone app's Settings.** It opens the phone's mail
  app with a message to info@common-root.org, its subject naming the app's
  version and its body ending in the app version, Android version, app
  language and screen size, so a tester's report can be acted on. Nothing
  about the account is added. Where no mail app opens, it shows the address.
  In all 14 languages; first in app 1.3.1.
- **The phone app 1.3.1 on `/app`:** About & help, Send feedback, topics
  for signed-in readers, and no statistics switch. The same build's bundle
  (versionCode 17) is the one for Google Play.
- **1,467 new arguments from the YouTube channels,** from two nights of
  extraction, and 619 earlier PfanderFilms arguments anchored to their
  passages.
- **More Strong's lexicon glosses,** Hebrew and Greek, in the 13 languages
  besides English.

### Changed
- **Reading a topic needs a free account; the list of topics stays open.**
  Anyone can browse `/topics` and each religion's page, with its line from
  Abraham and its list of topics. Opening a topic without signing in shows its
  title and a way to sign in or create an account, which brings the reader
  back to it. The API answers `403 sign_in_required` to a guest key for
  `/api/v1/topics/{slug}` (the index stays open), and the phone app shows a
  guest the topic's title and a "Connect my account" card. "Every topic in
  full" joins the list of what an account adds, on the site, in the app's
  About & help and in the Play listing, in all 14 languages.
- **Usage statistics no longer have an off switch.** The phone app's
  "Usage statistics" card is gone from Settings, and the privacy page no
  longer says the app's counting can be turned off, in all 14 languages. The
  counts stay what they were: screen, language and screen size to our own
  Umami, with no cookies, IP address, device ID or account. The Play
  listing texts and the Data safety draft now say the same.
- **The /app page's privacy paragraph** no longer says the counting can be
  turned off, in all 14 languages.
- **The Play listing's account paragraph matches what the app does,** in all
  14 languages: it now names the printed-book look, day or night colours and
  muting commenters, and no longer promises highlights or commenting, which
  are on the website only. "Day and night modes" is no longer listed as a
  feature for everyone, since only a signed-in reader gets them.

## [1.3.4] — 2026-12-16

### Added
- **The API serves the home page's explanations, `GET /api/v1/guide?lang=…`,**
  for the phone app's new "About & help" screen: the reading modes and orders
  and where they come from, where chapter and verse breaks distort the text,
  the Qur'an's own structure, what an account adds, the project and support.
  It reads the same translations as the home page, in all 14 languages, and
  leaves out what only the website has (its columns, the Qur'an's revelation
  order).
- **Topics: Isaac and Ishmael each have a page.** Isaac stays under The
  patriarchs; Ishmael has his own page under People. The old address
  `/topics/judaism/isaac-and-ishmael` forwards to Isaac.
- **644 new arguments from the YouTube channels,** from the nightly extraction.

### Changed
- **The patriarchs are Abraham, Isaac and Jacob,** on the Judaism and
  Christianity pages alike. Noah moves to People, and Joseph to The twelve
  tribes, beside his brothers.

## [1.3.3] — 2026-12-16

### Added
- **A public privacy page, `/privacy`.** It says what an account holds and
  where, the anonymous screen-view counts, dictation on the phone, how to
  download everything, and how to delete an account (`/privacy#delete`), in all
  14 languages. The app page links to it, and its own privacy paragraph no
  longer says the app needs no account. Google Play needs both links.
- **Report a comment.** Every published comment by someone else has a Report
  button, on the website and in the phone app (offensive, spam or other, with an
  optional note). Reports are kept in a new `comment_reports` table and mailed
  to moderation; signed-out readers can report too. The API gains
  `POST /api/v1/comments/{id}/report`, open to guest keys.
- **Sign in, create account and sign out in the header of every page,** and
  both signing in and creating an account return the reader to the passage or
  topic they were on.
- **Topics:** the readings of the Quran (qiraat), taqiyya, loving and hating
  for Allah's sake, captive women whose husbands were alive (Islam); the
  apostle (the Twelve and the other "sent ones"). The New Testament writers are
  listed on the Islam page too.
- **Every topic page links the other topics it names,** and each Old Testament
  passage in "Through the Bible" lists where the New Testament takes it up.

### Changed
- **The phone app's Settings say "Manage or delete your account"** instead of
  "Manage account".
- **`build_apk_local.sh --bundle`** builds the Play Store app bundle (`.aab`)
  from a new `playstore` EAS profile.

### Fixed
- **Search no longer shows a comment once it has been deleted or made
  private.** Comment hits are checked against the database before they are
  shown, so the search index can lag without leaking.

## [1.3.2] — 2026-12-14

### Added
- **The King Fahd Complex's eight Qur'an riwāyāt are public.** Ḥafṣ and Shuʿba
  from ʿĀṣim, Warsh and Qālūn from Nāfiʿ, al-Bazzī and Qunbul from Ibn Kathīr,
  al-Dūrī and al-Sūsī from Abū ʿAmr, each in the Complex's own font, read-only
  and unaltered, with an info page on its chain of transmission. They have been
  on prod, hidden, since 1.2.8; the Complex was told by letter of 2026-12-09
  that this update would include them, and any of them comes down within three
  days if it asks.
- **Topics: Judaism's and Islam's work lists are written.** New pages: the
  Covenant, Torah and the Commandments, the World to Come, the Jewish
  movements, Peoplehood; Noah, Abraham, Isaac and Ishmael, Jacob, Joseph;
  Isaiah, Jeremiah, Ezekiel, Daniel, the Twelve, Jonah; David, Solomon; and
  for Islam, the Hereafter and Prophethood. A new category, **The writers of
  the Hebrew Bible** (in all 14 languages), lists Joshua, Samuel, Ezra and
  Nehemiah (new pages) with Moses, David, Solomon and the prophets.
- **Topic translations:** the Trinity in Hindi, Japanese, Turkish and
  Chinese; the Atonement in German, Spanish, Finnish and Swedish.
- **The app page shows the notes screen with an account connected** to every
  visitor: the dark screenshot of a verse's notes is now a picture of its own,
  after the guest's view of the same screen, instead of a night version only
  signed-in readers saw. Its caption is in all 14 languages.
- **1 Enoch and Jubilees, a new "Books of the Ethiopian Bible" collection.** The
  two ancient Jewish books that the Ethiopian and Eritrean Orthodox Churches and
  the Beta Israel read as scripture, and that no other Bible in the corpus
  carries, in R. H. Charles's public-domain English translations (Enoch 1917,
  Jubilees 1913). Each opens in the reader as its own source, has its own card
  on the texts page and an English info page; 1 Enoch 1:9 can be read beside
  Jude 14–15, which quotes it. Search covers them once prod is reindexed.

### Fixed
- **The home page no longer invites a signed-in reader to create an account.**
  The "More with a free account" block, with its Create Free Account and Sign
  In buttons, now shows to visitors only.

## [1.3.1] — 2026-12-12

### Changed
- **The sign-up invitation lists what a free account gives.** The home
  page's "Share Your Insights" block is now "More with a free account":
  private notes, highlights, picking up where you left off, your own reader
  settings, comments that stay private unless you publish them, and one
  account for the website and the Android app. The Create Account page shows
  the same list.

### Fixed
- **The Create Account page is translated.** It was English in every
  language; its title, fields, buttons and error messages now follow the
  reader's language in all 14.
- **The Create Account page no longer cuts off its title** on short screens;
  it starts at the top and scrolls.

## [1.3.0] — 2026-12-11

The features that arrived in 1.2.8 (day and night, the texts page, the new
topics, the eight Qur'an riwāyāt held back for now) made that a minor release
in all but number; the version line now says so.

### Changed
- **New screenshots on the Android page.** Eighteen pictures from the phone,
  by day and by night, replace the ten from November. They now include
  search, topics, the edition picker and the Day-and-night setting. A
  signed-in reader who reads the site at night sees the night pictures.

## [1.2.9] — 2026-12-11

### Fixed
- **A withdrawn edition's page no longer names it.** While prod keeps the
  King Fahd Complex's riwayat hidden, their info pages already showed
  "could not navigate", but the HTML the server sent still carried each
  edition's title, description, link-preview tags and a crawlable copy of its
  facts, which search engines and link previews read. A withdrawn edition's
  address now gets the site's ordinary head, as an unknown address does.

## [1.2.8] — 2026-12-11

### Added
- **Day and night.** A signed-in reader gets a night page as well as a day
  one, on the website and in the phone app. It follows the device until they
  choose, and the choice is kept in their account (a header switch on the
  site, a Day and night row in Preferences, a Day/Night choice in the app's
  Settings), so it follows them to any browser and to the app. A signed-out
  reader always gets the day page. Schema: `user_preferences.reader_theme`
  (V27). The phone app has it from 1.2.2.
- **The King Fahd Complex's eight riwayat** (Arabic): Hafs and Shu'ba from
  'Asim, Warsh and Qalun from Nafi', al-Bazzi and Qunbul from Ibn Kathir,
  al-Duri and al-Susi from Abu 'Amr, each the Complex's Uthmanic Script text
  unaltered and shown in the Complex's own font, each with its own verse count
  (6236, 6214, 6220, 6218). Hidden by default on prod; the formal letter to the
  Complex's Secretary-General (2026-12-09) says that the update planned for
  the week of 14 December 2026 includes some of them. Verses are matched across
  editions by number, and the counts differ, so Warsh 2:255 stands beside
  Hafs 2:255, which is a different verse.
- **A page of every text, `/texts`**: one card per work, built from the
  corpus catalogue instead of written by hand, so a newly ingested text gets
  its card on its own and a withdrawn one loses it. It adds what the front
  page never listed: the eight riwāyāt and all 50 commentary works, grouped
  as Jewish, Catholic and Protestant. A commentary card opens beside the Bible
  it was written on, at the first book it comments on; where a Jewish
  commentary has an English translation, its Hebrew and English are one card
  and open side by side. The translation-lineage section moved there with the
  Bible cards. The front page now shows a one-line count linking to it
  ("See all 139 texts in 18 languages"), and every "All texts & languages"
  link goes there.
- **One info page can describe several documents** (`covers=` in its file):
  a commentary's Hebrew and English, and each hadith collection's Arabic and
  English, which also gives the reader's ℹ button to hadith columns.
- **Info pages for the eight riwayat** (English; translations to follow): each
  reading's chain of transmission, where it is read, its verse count, and what
  sets it apart in the Complex's own text (Maliki or Māliki at 1:4, where verses
  divide, al-Susi's assimilation across words). A page goes with its edition
  when the edition is withdrawn: the page answers 404 and leaves the sitemap.
- **Withdrawing an edition without a new corpus**: `CORPUS_WITHDRAWN` in the
  server's environment takes an edition out of the reader, the app's API,
  search and every link, and stops serving its font, on an app restart.
- **Miriam** (Judaism, The prophets, listed third; also Christianity and
  Islam): her story as the sister at the river, the prophetess of the song
  at the sea, her leprosy after speaking against Moses, and her death at
  Kadesh, through the Torah and the Prophets; common ground; and three
  questions, each reading attributed: who the "Ethiopian woman" was (Rashi,
  Calvin and Clarke, Rashbam), why Miriam alone was struck, and whether the
  Quran's "sister of Aaron" is Miriam (the Christians of Najran and the
  Prophet's answer in Sahih Muslim). Moses' sister in Islam; the key words
  *Miryam*, *neviah* and *Kushit*. Linked from the Moses, Aaron and Levi
  pages.
- **Elijah and Elisha** (Judaism, The prophets, listed fourth; also
  Christianity, Islam and the Latter-day Saints): the drought, Carmel,
  Horeb, Naboth's vineyard and the going up in the whirlwind; Elisha's
  mantle and works; the letter in 2 Chronicles, Malachi's promise, Sirach
  and 1 Maccabees, and the New Testament. Three questions, each reading
  attributed: whether Elijah died (Keil and Delitzsch, Clarke, Kimchi and
  Ibn Ezra as Lightfoot gives them, the Doctrine and Covenants), whether
  John the Baptist is Elijah (the church fathers in the *Catena Aurea*,
  Calvin, Lightfoot, the Latter-day Saints), and Elisha and the bears.
  Elijah and Elisha in Islam and in Latter-day Saint teaching; the key
  words *Eliyahu*, *Elisha*, "a still small voice" and "a double
  portion". Linked from the Moses, Healing, Resurrection, Baptism and
  James son of Zebedee pages.

### Changed
- **The home page's header is shorter**: it no longer repeats Topics, the
  Android app and the reader, which the buttons just below it already offer.
- **Romans 9:7 in the lineages**: Paul's reading of the line through Isaac
  now stands beside Genesis 17:20–21 and 21:12 in the Christian, Jewish and
  Islamic lineage pages, attributed to Paul.
- **The Messiah lives under Judaism.** The idea, and the word *mashiach*,
  start in the Hebrew Bible, so the page moves to Judaism, under The last
  things, and is listed under Christianity and Islam as well. Its address is
  now `/topics/judaism/messiah`; the old `/topics/across/messiah` redirects.
  "Across traditions" held only this page, so the group is gone from
  `/topics` and from the phone app; it returns if a topic is ever given
  `Religion: **other**`.
- **The phone app's Topics, folded.** A religion's screen opens on its
  headings, each category with its number of topics, and a tap opens one;
  the line from Abraham to today folds the same way. Christianity's 48
  topics fit one screen as nine headings. The Topics button in the reader is
  now a drawn page of writing, in place of the pilcrow (¶) that read as a
  broken character. In the phone app from 1.2.2.

## [1.2.7] — 2026-12-07

### Added
- **Aaron** (Judaism, The prophets, listed second; also Christianity, Islam
  and the Latter-day Saints): his story as Moses' spokesman, the first high
  priest, the calf and his death on Mount Hor, through the Torah, the
  Writings and the New Testament; common ground; and three questions, each
  reading attributed: who made the calf (Rashi and Ramban, Calvin and
  Clarke, the Quran's al-Sāmirī), where he died (Rashi, Calvin, Kennicott
  on the Samaritan Pentateuch), and what "like Aaron to Moses" means for
  Ali. Aaron in Islam, with *Hārūn* counted in the Quran (20 times); Aaron
  in Latter-day Saint teaching; the key words *Aharon*, *kohen*, and the
  Urim and Thummim. Linked from the Moses, Levi and Sunni and Shia pages.
- **Moses** (Judaism, The prophets, listed first; also Christianity, Islam
  and the Latter-day Saints): his story through the Torah, the Prophets,
  the Writings and the New Testament; common ground across the four
  traditions; and three questions, each reading attributed: who the
  prophet "like unto me" is (Rashi and Ramban, the churches and the Book of
  Mormon, Muslim scholars), why he did not enter the land (Rashi,
  Maimonides and Rabbenu Chananel as Ramban gives them, Calvin), and
  whether he died (Rashi, Alma 45:19, al-Bukhari 1339). Moses in Islam,
  with *Mūsā* counted in the Quran (136 times) and the hadith; Moses in
  Latter-day Saint teaching; the key words *Mosheh* and *qaran*, the
  shining or "horned" face. Quotations checked against the corpus; the
  rest listed as not yet checked. Linked from the Tawrat, Levi, Muhammad
  and Shema pages.
- **Sharia** (Islam, Practice and law): God's law as Muslims understand it,
  and *fiqh*, the jurists' working out of it. The verses that name the law
  and those the jurists draw on (judging, ease, food, family and wealth,
  penalties, leaving Islam); the hadith, with the gradings our copy records
  where later scholars grade a report weak; common ground with the Torah
  and the apostles' letter in Acts 15; and four questions, each reading
  attributed: God's law or the jurists' reading, its sources, the fixed
  penalties, and whether leaving Islam carries a penalty. *Sharīʿa*, *fiqh*
  and *ḥudūd* counted in the Quran, beside the Hebrew *halakha*.
  Quotations checked against the corpus; the rest listed as not yet
  checked. The Quran and Hadith pages now give the gradings of Ibn Majah
  1944 and at-Tirmidhi 3786 from our copy.
- **Hadith** (Islam, Scripture, listed second): the reports of what
  Muhammad said and did. The verses cited for following the Prophet and
  those cited for the Quran alone; the chain and the text, read from the
  Arabic of al-Bukhari 1; the hadith on lying about him, on writing and on
  passing reports on, the man on his couch, and the two things left behind
  in Muslim's, at-Tirmidhi's and Malik's forms. Four questions, each reading
  attributed: authority beside the Quran, whose hadith, the Sunnah where the
  Quran is silent or differs (stoning beside 24:2), and how far the chains
  can be trusted. *Ḥadīth* and *sunna* counted in the Quran, beside the Greek
  *paradosis*. Quotations checked against the corpus; the rest listed as not
  yet checked. The Sunni and Shia page now cites Malik's version of the two
  weighty things from our copy.
- **The Quran** (Islam, Scripture, listed first): the scripture of Islam,
  in what it says of itself: its names, how it came down, its keeping, the
  challenge, the books before it, clear and allegorical verses, abrogation,
  the unlettered prophet and recitation. The hadith of the first
  revelation, the gathering under Abu Bakr, Uthman's copies, the seven ways
  and the yearly review; and four questions, each reading attributed:
  created or uncreated, complete as it came down, how much was abrogated,
  and where its stories come from. *Qurʾān* beside the Hebrew *qara* and
  *miqra*. Quotations checked against the corpus; the rest listed as not
  yet checked. The Tawrat, Zabur, Injil, Tahrif, Islamic Dilemma and
  Muhammad pages link to it.
- **The Zabur** (Islam, Scripture): the
  scripture the Quran says God gave to David. Its three verses and the
  plural *zubur*, "scriptures"; David's praise with the hills and birds,
  beside Psalm 148; the hadith (David's recitation, which the Arabic calls
  *al-qurʾān*; the *mizmār* of David's family; the four books); and three
  questions, each reading attributed: whether the Book of Psalms is the
  Zabur, whether it held a law, and who will inherit the earth, with 21:105
  beside Psalm 37:29 in the Quran's Arabic, the Hebrew and the Smith & Van
  Dyck Arabic. Psalm 151 and Goliath. Quotations checked against the
  corpus; the rest listed as not yet checked. The Tawrat, Injil, Tahrif,
  Islamic Dilemma and Bible pages list it among their related topics.
- **A map on each tribe's page.** Under *The portion*, the land of the
  twelve tribes with that tribe's portion filled in: both halves of
  Manasseh, Simeon within Judah, Dan's later city in the north, and none
  for Levi, whose cities lay within the other tribes. The borders follow
  Joshua 13–19 as Bible atlases commonly draw them, and each caption says
  they are approximate. Drawn by `scripts/site/make_tribe_maps.py`.
- **Figures in topic pages.** A draft line of the form
  `![caption](/images/…)` now shows the image with its caption. Only the
  site's own `/images/` folder is allowed. The topics API sends it as an
  `image` block whose text is the caption, linked to the image, so phone
  builds that predate it show the caption as a link.

### Changed
- **The topic drafts are filed by religion, as the site addresses them.**
  `docs/topics/<group>/<slug>.md`, one folder for each group of
  `/topics/<group>/<slug>` (judaism, christianity, islam, lds, across); the
  addresses themselves are unchanged. The app pom packs the five folders,
  and `TopicFolderTest` fails if a draft sits in another religion's folder
  or is left loose in `docs/topics/`, where it would not be packed.
- **Topics are listed only under the religions that inherit from them.**
  Christianity inherits from Judaism, and Islam and the Latter-day Saints
  from both; Judaism from none. The Tawrat is no longer listed under
  Judaism, the Injil and the Islamic Dilemma under Christianity, or the
  Zabur under either: each is an Islamic teaching about an earlier
  scripture, not a doctrine of the earlier religion. They stay under
  Islam, and the Shema and Bible pages still name them among their
  related topics.
- **John, Peter and Matthew among the New Testament writers.** A topic may
  now be listed under more than one category (`Category: **disciples**,
  **writers**`, the first its home); the three stay under the disciples
  and now appear among the writers too, on the website and in the phone
  app.
- **Judas Iscariot and Matthias close the list of the disciples.** A draft
  may set `Order: **last**`; Judas comes last, with Matthias after him, and
  Matthias's summary now opens with his taking Judas's place.

### Fixed
- **A crawler can no longer slow the reader for everyone.** On 2026-12-07 a
  crawler using a new IP for every page opened about 400 reader pages a
  minute, in waves two hours apart. About 100 reader queries were then in
  BaseX at once, and a verse query that takes about 20 ms took 15–18 s (worst
  96 s) for every reader on the site. The app now lets at most six requests
  into BaseX at a time (`basex.max-concurrent`) and queues the rest in order,
  failing one only after 20 s (`basex.queue-wait-ms`).
- **The same passage is fetched from BaseX once.** Reader query results are
  kept in memory, up to 32 million characters (`basex.query-cache-chars`),
  the least recently used dropped first. The corpus does not change while the
  app runs, and the app restarts whenever BaseX does.
- **A visit is forgotten after 15 minutes idle, not 60.** Each visit holds a
  reader in server memory until its session expires, and a crawler never
  comes back: the crawler's waves held 2 GB for an hour each.

## [1.2.6] — 2026-12-05

### Added
- **A statistics event for each topic.** Opening a topic page sends a
  `topic-view` event to the site's Umami, with the topic's title, its home
  religion and its category, so each topic's reading can be counted on its
  own. As with the site's other events, nothing is sent where Umami is not
  set up.
- **The Tawrat** (Islam, Scripture; also Judaism): the Torah the Quran
  says God gave to Moses. Its eighteen mentions in sixteen verses, gathered
  by what they say; the hadith (written by God's hand, the verse of
  stoning, what Israel forbade himself, the Torah read in Hebrew, Ka'b
  al-Ahbar); and four questions, each reading attributed: whether the
  Torah of the Jews is the Tawrat, an eye for an eye (the Quran, Rashi and
  Matthew 5 side by side), why foods were forbidden, and the punishment
  for adultery. The mountain held over Israel at Sinai, in the Quran and in
  Rashi's midrash. Quotations checked against the corpus; the rest listed
  as not yet checked. Five pages list it among their related topics.
- **The Injil** (Islam, Scripture; also Christianity): the Gospel the
  Quran says God gave to Jesus. Its twelve verses in the Quran and what
  they say it held; the hadith (the bedtime prayer, the Fatiha, the
  workers paid till sunset, Waraqa, the Negus, the kings who altered it);
  the word, from the Greek *euangelion*, and "gospel" in the New Testament;
  and four questions, each reading attributed: what the Injil was, what
  became of it, the Gospel of Barnabas, and one Gospel or four. The seed of
  48:29 beside Mark 4:26–28. Quotations checked against the corpus; the
  rest listed as not yet checked. The Jesus Christ, Bible, Tahrif and
  Islamic Dilemma pages link to it.
- **Tahrif** (Islam, Scripture): the doctrine that the scriptures given
  before the Quran were altered. The Quran's four uses of the verb and the
  other words it uses for the charge (hiding, confounding, twisting the
  tongue, writing with their hands, exchanging); the passages the doctrine
  rests on and the hadith; how the doctrine grew, from the early
  commentators to Ibn Hazm, Ibn Taymiyya, Kairanawi and Deedat; and four
  questions, each reading attributed: text or meaning, whether the Bible's
  books are the Torah and Gospel of the Quran, whether a Muslim may read
  them, and whether the Quran itself was altered. Christian and Jewish
  readings, with Jeremiah 8:8 and 1 John 5:7 in two editions. Quotations
  checked against the corpus; the rest listed as not yet checked. The
  Islamic Dilemma, the Bible and Muhammad pages link to it.
- **The Islamic Dilemma** (Islam, Scripture; also Christianity): the
  argument Christian critics of Islam make from the Quran's words on the
  Torah and the Gospel, that Islam fails whether those books were preserved
  or altered. Set out in eight forms, each with the verses it rests on and
  the Muslim answer: "that which ye possess", "let the People of the Gospel
  judge", "question those who read the Scripture", "none can change His
  words", when the books were altered, Muhammad "described in the Torah and
  the Gospel", the followers of Jesus set above the disbelievers, and the
  hadith (the Torah on the cushion, Waraqa). Then the four Muslim answers,
  attributed, and the argument's medieval forerunner. Quran, hadith and
  Bible quotations checked against the corpus; the rest listed as not yet
  checked.
- **Muhammad** (Islam, The prophets): the Quran's passages on him in the
  order of his life; his life in the hadith of our corpus, with his
  marriage to Zaynab, the slaves and captives the hadith name, the
  Night of the Jinn and the Zutt (with the report in Ahmad's *Musnad*
  that they "began to ride" him, its grading, and the Christian and
  Muslim readings of the word), and the poisoned meat at Khaybar and
  his words in his last illness, with the reports that differ on whether
  the woman was killed; and the early sources, attributed and
  dated, with the reports that differ on his age at death and his years in
  Mecca. Eight questions, each reading attributed: the Seal of the
  Prophets and the Ahmadiyya, his protection from sin, whether he could
  read and write, the Night Journey and whether he saw God, whether the
  Bible foretells him (Deuteronomy 18, John 14:16), Aisha's age, what 33:37
  says he hid, and slavery. Christian, Jewish and Latter-day Saint views of
  him under other traditions, and the argument from 69:44–46 on the poison
  with the Muslim answer. Quran, hadith, Bible and commentary
  quotations checked against the corpus; the rest listed as not yet
  checked.
- **The rest of the disciples and the New Testament writers** (Christianity):
  Andrew, James son of Zebedee, John, Philip, Bartholomew, Thomas, Matthew,
  James son of Alphaeus, Thaddaeus, Simon the Zealot, Judas Iscariot and
  Matthias under The disciples, and Paul, Mark, Luke, James the Lord's
  brother and Jude under People. Each page gains a new section, **Mission
  and death in tradition**: what later writers report, attributed and
  dated, earliest first, with conflicting reports set side by side; Peter's
  page now has it too (Rome, the upside-down cross, and "Babylon" in
  1 Peter 5:13). The questions include whether John died, who wrote the
  Johannine books, the letter of James and Hebrews, whether Bartholomew is
  Nathanael and Matthew is Levi, Thaddaeus's three names, how Judas died
  and whether he was beyond mercy, whether the twelve were meant to
  continue, whose son James was, the ending of Mark, the "we" of Acts, and
  what Jude quotes from Enoch. The less prominent apostles are brief. The
  Fathers are quoted through Adam Clarke, Albert Barnes, Calvin, the
  Jamieson-Fausset-Brown commentary and the *Catena Aurea*; Quran 4:157
  stands on Judas's page and Doctrine and Covenants 7, 3 Nephi 28 and
  Joseph Smith—History on John's, Matthias's and James's. Side by side:
  John 20:28, Matthew 10:3–4, Luke 6:16, Mark 6:3 and the end of Mark 16
  in four editions.
- **The rest of the twelve tribes** (Judaism, also listed under
  Christianity), in the shape set by Reuben: Simeon, Levi, Judah, Dan,
  Naphtali, Gad, Asher, Issachar, Zebulun, Ephraim, Manasseh and Benjamin,
  and **The lost tribes**. Each follows the son's story, then the
  promises, the conquest and the portion; Gad, Asher, Issachar and Zebulun
  are brief. The disputed readings each have a question: why Simeon is
  missing from Moses' blessing and Dan from Revelation 7; whether the
  Levitical priesthood continues (Jewish, Christian and Latter-day Saint
  answers); who or what "Shiloh" is; whose is the light in Galilee; what
  Ezekiel's two sticks are; who Benjamin's wolf is; and whether the ten
  tribes will return. Joseph's place goes to Ephraim and Manasseh, a page
  each. Levi, Judah, Ephraim, Manasseh and the lost tribes are also listed
  under the Latter-day Saints. Rashi throughout, with Ramban, Rashbam,
  Bekhor Shor, Sforno and Ibn Ezra where they bear on a question, and
  twelve verses side by side in four editions, among them "until Shiloh
  come" in the JPS 1917 ("as long as men come to Shiloh") and the Vulgate,
  and Judges 18:30's "Manasseh" or "Moses".
- **Reuben**, the first page under The twelve tribes (Judaism, also listed
  under Christianity), and the shape for the rest: the son's story, then
  the promises (Jacob's and Moses' blessings), the conquest (the land east
  of the Jordan, the altar Ed, Deborah's "searchings of heart") and the
  portion, to Ezekiel 48 and Revelation 7. What his sin with Bilhah was, as
  Calvin reads the verse and as the Talmud and Rashi read it; *pachaz*,
  "unstable as water", in the KJV, the JPS 1917, the Septuagint and the NIV
  side by side.
- **Peter**, the first page under The disciples (also listed under the
  Latter-day Saints): his life from the call by the lake to "Feed my
  sheep" and the letters under his name; what Catholic, Orthodox,
  Protestant and Latter-day Saint teaching hold "this rock" and the keys to
  be, with Augustine's two readings, Chrysostom, Calvin and Adam Clarke;
  and who wrote 1 and 2 Peter. With Matthew 16:18 in the Textus Receptus,
  the Vulgate, the KJV and the Douay-Rheims side by side, *agapaō* and
  *phileō* in John 21:15–17, and the Quran's unnamed disciples.
- **Healing**, a Christian topic (under Sin and salvation, also listed
  under the Latter-day Saints): from "I am the LORD that healeth thee" to
  the leaves "for the healing of the nations"; whether bodily healing is
  promised in the atonement; whether the gifts of healing continue; the
  anointing of the sick as sacrament, priesthood ordinance or prayer; and
  faith and medicine. With Isaiah 53:4 in the KJV ("griefs"), the JPS 1917
  ("diseases"), the Septuagint ("sins") and the NIV side by side, *sōzō* in
  James 5:15, Rashi and Ibn Ezra, and the Quran and Bukhari on healing.
- **The Final Judgment**, a Christian topic (under The last things, also
  listed under the Latter-day Saints): from "Shall not the Judge of all the
  earth do right?" to the great white throne; what people are judged by
  (faith alone, faith working through love, works and the desires of the
  heart); those who never heard; whether punishment is without end
  (everlasting, destruction, restoration of all, degrees of glory); and
  purgatory. With Matthew 25:46's one word rendered "everlasting" and
  "eternal", 2 Maccabees 12 in the Douay-Rheims and the KJV side by side,
  Ibn Ezra on Isaiah 66:24, and the Quran's Day of Judgment.
- **The Resurrection**, a Christian topic (under The last things, also listed
  under the Latter-day Saints): from Abraham on Moriah and Ezekiel's dry
  bones to "the first resurrection"; what body is raised (the same body
  glorified, flesh and bone restored to its frame, or a spirit body); where
  the dead are until then (with Christ, asleep, or in the spirit world); and
  one resurrection or two. With Job 19:26 in the KJV ("in my flesh"), the
  JPS 1917 ("without my flesh") and the Septuagint side by side, Ibn Ezra,
  Rashi and Radak, and the Quran on the raising of the dead and of Jesus.
- **The Lord's Supper**, a Christian topic (under Church and sacraments,
  also listed under the Latter-day Saints): the meal from Melchizedek's bread
  and wine and the Passover to the marriage supper of the Lamb; how Christ is
  present (the change, sacramental union, a memorial, spiritual presence,
  emblems renewing the covenant); whether it is a sacrifice; and bread and
  wine, water, or grape juice. With *koinōnia* in 1 Corinthians 10:16 in the
  Greek, KJV, Douay-Rheims and NIV side by side, Rashi on Genesis 14:18, and
  the Quran's table spread from heaven (5:112–115).
- **Baptism**, a Christian topic (under Church and sacraments, also listed
  under the Latter-day Saints): baptism from Naaman in the Jordan to the
  letters; what it does (new birth, the believer's answer, the covenant's
  seal, a saving ordinance by authority); infants or believers only, or from
  the age of eight; and immersion or pouring. The Septuagint's *ebaptisato*
  in 2 Kings 5:14, Mark 7:4's "washing of cups", and Acts 8:37, which most
  modern Bibles leave out.
- **The Church**, a Christian topic (under Church and sacraments, also listed
  under the Latter-day Saints): the assembly from Sinai to the bride of the
  Lamb; where the one Church is to be found (Catholic, Orthodox, Protestant,
  Latter-day Saint); whether the ministry is handed on in an unbroken line
  from the apostles; and what Christ gave to Peter. Tyndale's "congregacion"
  beside the KJV's "church", and Rashi and Ramban on "a kingdom of priests".
- **The Bible**, a Christian topic (under Scripture, also listed under the
  Latter-day Saints): how the Bible speaks of its own writings; which books
  belong (the wider canon of the Catholic and Orthodox churches, the Hebrew
  canon of the Protestants, with the books each Bible on this site holds);
  Scripture alone or with Tradition, and the Latter-day Saints' further
  scripture; and how far the Bible is without error.
- **The Holy Spirit**, a Christian topic (a person, also listed under the
  Latter-day Saints): the Spirit from Genesis 1:2 to Pentecost and the
  letters; whether the Spirit is a person and God (creedal, Oneness, Jehovah's
  Witness and Unitarian, Latter-day Saint); the Filioque; whether tongues,
  prophecy and healing continue; and whether the baptism in the Spirit is a
  second experience. Rashi's dove over the waters, the Quran's "holy Spirit",
  and "Comforter" to "advocate" across ten English Bibles.

### Fixed
- **No more sign-in page in the second after a restart or deploy.** Spring
  Boot opens the port before it starts the Vaadin servlet, and until it has,
  Vaadin's security check cannot tell a public page from a private one: for
  about a second every page — the landing page, the reader, every topic — was
  sent to `/login`. A startup gate now answers those requests with a `503`, a
  `Retry-After: 1` and a page in the visitor's language that reloads itself;
  the API is never held.

## [1.2.5] — 2026-12-04

### Changed
- **Heavenly Father and Holy Spirit.** The topics titled "God the Father"
  and "The Holy Spirit" are now "Heavenly Father" and "Holy Spirit", so the
  God category no longer repeats "God" and the Holy Spirit card loses its
  article. Heavenly Father's address follows, `/topics/christianity/heavenly-father`,
  and the other topics' related-topic lists use the new names.
- **Jesus Christ on the Latter-day Saints' page.** The page is now listed
  under the Latter-day Saints too, with a new closing section, "Jesus in
  Latter-day Saint teaching": the Son as a being separate from the Father,
  the Firstborn, Jehovah, Gethsemane and the visit to the Americas, from
  their scriptures in our corpus. As with the Quran's Jesus, "Same Jesus, or
  another?" gives each side's answer, attributed: many Christian churches
  hold their Jesus to be other than the Christ of the creeds; the
  Latter-day Saints hold him to be the same Christ, taught again. The
  summary says so too.
- **The New Testament writers, a category of their own.** Paul, Mark, Luke,
  James the Lord's brother and Jude move from "People" to "The New Testament
  writers", shown just before the disciples, with Paul first. The name is in
  all 14 languages. Matthew, John and Peter, who also wrote, stay with the
  disciples.
- **The twelve tribes last on Christianity's page.** The fourteen tribe
  pages are Judaism's, listed under Christianity too; there they now come
  after every other category instead of between the patriarchs and the
  prophets, so the Christian topics lead. Judaism's and the Latter-day
  Saints' pages are unchanged. The topics API gives each religion's category
  order, which the phone app follows from its next build (older builds keep
  the shared order).
- **The God category in its own order.** Heavenly Father, Jesus Christ and
  Holy Spirit now lead it in that order, before the topics listed by title.
  A draft sets its place with `Order: **n**` in its preamble; topics without
  one follow alphabetically, as before. The phone app gets the same order
  from the topics API.
- **The phone app's Topics as on the website.** The Topics screen now shows
  one tile per religion, with its count and first titles; a tile opens the
  religion's screen, with its line from Abraham to today and its topics under
  the category headings. Links in the lineage open the reader or the topic, as
  on a topic page. New strings in all 14 of the app's languages.
- **`/app` offers the phone app 1.2.1**, with Topics by religion.

### Fixed
- **A topic's version now includes its category**, so a phone that keeps a
  topic offline notices when only its category changes, and files it under
  the new heading.

## [1.2.4] — 2026-12-03

### Changed
- **Christianity's line from Abraham, fuller.** The New Testament is dated
  to the apostles' lifetime (c. 50–100) as tradition holds, with historians'
  views beside it, and kept apart from the gathering of the canon (2nd–4th
  centuries), which had read as if the books were written then. The
  Reformation sets out Luther's objections with the passages he cited, and
  the later churches say which tradition each grew from. Chalcedon's "in two
  natures" is set against the Oriental Orthodox "from two natures".
  Luther's German Bible links to the Luther Bible of 1545 on this site, and to
  Romans 3:28 beside the KJV, where his "allein" ("alone") stands.
- **"Testament" glossed as covenant.** Where a topic quotes the KJV's "new
  testament" in Christ's words at the Last Supper, it notes the Greek
  *diathēkē*, "covenant", as modern translations have it. Atonement's bare
  references to Romans 5:10, Colossians 1:20, Hebrews 9:26–28 and 10:10 now
  each say what the passage says.

### Added
- **Jesus Christ**, a Christian topic: the creeds' articles traced through
  the Bible, what the Catholic, Orthodox and Protestant churches confess in
  common, and where they differ: one nature or two (Chalcedon and the
  Oriental Orthodox), Mary's perpetual virginity, and the millennium. The
  Quran's Jesus (*Isa*), a prophet and not the Son of God, is set out apart,
  with the Muslim and Christian answers to whether he is the same Jesus.
- **Salvation**, a Christian topic: grace, faith and repentance as the
  churches agree on them, and where they differ: faith alone or faith and
  works (Catholic, Orthodox, Reformation and Latter-day Saint positions),
  whether God chooses who will be saved, and whether salvation can be lost.
- **Propitiation**, a Christian topic: the *hilastērion* words from the mercy
  seat to Romans 3:25 and 1 John 2:2, and the three readings of them (the
  mercy seat, God's wrath turned away, sin wiped away), with how every English
  Bible on the site renders Romans 3:25, from Tyndale's "seate of mercy" to
  the NIV's "sacrifice of atonement". Atonement's key words link to it.
- **The Wrath of God**, a Christian topic: wrath through the Bible, from the
  golden calf to Revelation's cup; what wrath is (God's holy anger, or God
  giving people up to what they choose); whether all are born under it; and
  whether Christ bore the Father's wrath on the cross (Orthodox, Catholic and
  penal-substitution readings of the cup of Gethsemane). Rashi on "slow to
  anger", and the hadith "My Mercy overpowers My Anger".
- **God the Father**, a Christian topic (a person, also listed under the
  Latter-day Saints): God as father from Exodus 4:22 and Isaiah 63:16 to
  "Abba, Father"; whether the Father is the one God or one person of him
  (creedal, Oneness, Unitarian and Jehovah's Witness, Latter-day Saint);
  whether he has a body; and whose Father he is (by adoption, of every spirit,
  of all alike). The Quran's "He begetteth not nor was begotten", and the
  Lord's Prayer from Tyndale to the NIV.
- **A breadcrumb on topic pages.** "Topics › Christianity › God › God the
  Father" replaces the "All topics" link: every step but the page itself is a
  link, and the category opens the religion's page at that heading. On a
  religion's page it reads "Topics › Christianity". The label for screen
  readers is translated into all 14 languages.
- **Topics grouped by category.** Each religion's page now groups its topics
  under headings: God, Scripture, Sin and salvation, Practice and law, Church
  and sacraments, The last things, The patriarchs, The twelve tribes, The
  prophets, The disciples, People, Traditions and divisions. A draft names its
  category in its preamble; the names are translated into all 14 languages,
  and the topics API carries them. The work list is arranged the same way.
- **"Person", a third kind of topic.** Jesus Christ is labelled a person, not
  a doctrine, in all 14 languages.

## [1.2.3] — 2026-12-03

### Changed
- **`/topics` opens on the religions.** The index shows one tile per religion,
  with how many topics it holds and the first few titles, instead of every
  topic under every religion; a tile opens that religion's page of topics.
  The count is translated into all 14 languages.
- **Every scripture reference on a topic page is a link.** Atonement and Sunni
  and Shia had none; the other topics had plain references in their summaries
  and lists. Links name no translation: a Bible verse opens in the reader's own
  Bible, a Quran verse in Arabic with the reader's translation beneath (196
  links had named Pickthall). Only links whose point is an edition name one:
  the side-by-side comparisons, and Quran verses quoted from Yusuf Ali.
- **Hadith citations are links** to the hadith in our copy, Arabic with the
  English beneath.
- **"The Trinity explained" is now "The Trinity".** Topics document what each
  tradition states; they do not explain doctrine in the site's own voice. The
  spec now holds every topic, not only comparisons, to attributed readings.

### Added
- **Each religion's line from Abraham**, at the top of its page on `/topics`:
  a timeline from Abraham to the religion's present forms, as the tradition
  tells it, each step linked to the passages it cites (106 links across
  Judaism, Christianity, Islam and the Latter-day Saints). Where historians
  date or read an event differently, the step says so. The topics API
  carries it too, for the phone app.
- **The Plan of Salvation**, the first Latter-day Saint topic: life before
  birth, the council in heaven, the Fall, mortality, the spirit world, the
  degrees of glory and exaltation, through the four standard works, with the
  creedal churches' readings beside them.
- **Latter-day Saints** on `/topics`, a fifth group, holding Atonement and the
  Trinity (both set out the Latter-day Saint position). Translated into all 14
  languages.

### Fixed
- **Links to the Latter-day Saint scriptures** (`/reader?c1.ref=ALM.11.42`)
  opened at the start of the book, or in a Bible: the reader knew those books
  only by number. The codes in `docs/link-format.md` now work without naming
  the work. The phone app, which has no Latter-day Saint texts, opens such a
  link on the website.

## [1.2.2] — 2026-12-02

### Changed
- **New screenshots on `/app`**: ten from the current app, among them search,
  Topics, a verse's commentary and a signed-in reader with the printed page;
  new captions in all 14 languages.
- **The home page no longer lists every topic.** 1.2.0 added a band of topic
  cards under the hero, which pushed the rest of the page down; it is gone.
  Topics are reached from the header's "Topics" link and the hero's "Browse
  topics" button, as intended. The band's two strings are removed from all 14
  languages.

## [1.2.1] — 2026-12-02

### Changed
- **The app page offers the phone app 1.2.0** (Topics, search, grouped
  pickers), in place of 1.1.1.

## [1.2.0] — 2026-12-02

A minor release for Topics, on the website, in the API and in the phone app
(app 1.2.0).

### Added
- **Topics.** `/topics` sets out core ideas of the faiths through the
  scriptures: what the traditions share, then where they differ, each
  position with the passages its holders read, attributed and never in the
  site's own voice. Grouped by religion (Judaism, Christianity, Islam, Across
  traditions) at `/topics/<religion>/<slug>`; a topic may also be listed
  under other religions (the Shema under Judaism and Christianity). Seven
  drafts: the Shema, Atonement, the Trinity, Sunni and Shia, Tawhid, the
  Five Pillars of Islam and the Messiah. Linked from the header and the home
  page, in all 14 languages.
- **Topics in the phone app (app 1.2.0).** The ¶ beside the search lens in
  the reader opens Topics, grouped by religion as on the site (the Shema also
  under Christianity, labelled with its home). A topic is drawn natively in
  the reader's look; a Bible or Qur'an reference opens the chapter at the
  verse, in the edition being read when it is of that scripture, else the one
  the link names. The list and every topic opened are kept on the phone, so
  they read without a signal, with a quiet note saying so; a newer version on
  the server replaces the kept copy.
- **Topics API.** `GET /api/v1/topics` (every topic and its groups, names in
  `?lang=`) and `GET /api/v1/topics/{slug}` (the page as headings,
  paragraphs and list items of styled text runs; reader links carry `ref` and
  `src`). Each topic has a `version`, also the `ETag`.
- **A commentary beside the reader.** A Commentary button on a Bible column
  opens a commentary written against that edition (or a related one) beside
  it, scrolling with it.
- **`GET /api/v1/search`** for API clients and the phone app: the reader's
  search, verses and approved public comments, with matches marked.
- **Search and grouped pickers in the phone app (app 1.2.0).** The magnifier
  in the reader header searches every edition and the public comments, as the
  website's search does. The book and translation pickers are grouped into
  sections (testaments, tens of surahs; editions by kind or language) with a
  filter box, instead of one long list.
- **Info pages for the Glossa Ordinaria (GLOSSA), the Patriarchal Text of
  1904 (BYZ1904) and the Robinson–Pierpont Byzantine Textform (GRCMT)**, in
  all 14 languages.
- **Info pages for five more editions**, in all 14 languages: the Jewish
  Publication Society's 1917 Holy Scriptures (JPS1917) and Isaac Leeser's 1853
  Bible (LEE); the American Standard Version with its New Testament conformed
  to the Byzantine text (ASVBT); the English Darby Bible of 1890 (DBYEN); and
  the Majority Standard Bible (MSB).

### Fixed
- **Topics: no stray line breaks.** A line of a draft that began with an
  italic word or title (*shema*, *Institutes*) broke the paragraph there, as
  the labelled lines (*Held by:*, *Sources:*) are meant to; seven such breaks
  on five topic pages now run on.
- **The English Qurans say "God" where the printed text does.** The digital
  feed had put "Allah" in place of "God" throughout Pickthall and Yusuf Ali
  ("there is no Allah save Him"); both are restored to the printed wording
  of 1930 and 1934, in the corpus image deployed with this release.
- **Phone app: the last row of a picker is no longer hidden** behind the
  system bar, and the book look is for signed-in readers only, as on the
  website (a guest could choose it in the View sheet).
- **Finnish edition pages say "kreikankielinen" for a text in Greek**, not
  "kreikkalainen", and no longer capitalise words mid-sentence ("psalmi 23"),
  across 25 pages.

### Changed
- **A reader link without an edition opens in the reader's own.**
  `/reader?c1.ref=JHN.1.1` already opened in the signed-in reader's default
  Bible (else one in the interface language, else the NIV). Now a Qur'an
  reference with no edition, `/reader?c1.ref=Q.112.1`, opens in the Qur'an,
  with its translation beneath, instead of in a Bible. `docs/link-format.md`
  documents it: `src` is optional.
- **The app page no longer promises "side by side".** The phone shows other
  editions under each verse, not in columns, so `/app`'s opening line drops
  the phrase, in all 14 languages.

## [1.1.2] — 2026-11-26

### Added
- **The Bible in Basic English has its info page.** `/edition/BBE` tells the
  story of S. H. Hooke's 1949 translation in Ogden's 1,000-word Basic English,
  and what our copy holds, in all 14 languages.
- **App 1.1.1 on `/app`, with the printed-page look.** The website's "book
  look" for a signed-in reader comes to the phone app: EB Garamond (Ezra SIL for Hebrew,
  Scheherazade New for Arabic), justified and hyphenated at 18 on 1.75, the
  chapter number as a two-line drop cap in the accent colour, and a book opening
  with its name between rules and, for English editions, its traditional long
  title. The View sheet gains Reader look (Book / Classic), the five accents and
  "Show traditional book titles", in all 14 languages. On once signed in, as on
  the website; a guest keeps the classic reader unless they choose otherwise.

## [1.1.1] — 2026-11-26

### Changed
- **New screenshots on the app page.** `/app` shows eight pictures of the
  current app instead of five from 1.0.2: the reader, notes, comments, compare,
  cross-references, and now the Words tab, the View sheet and a chapter with
  other editions and the Greek under each verse. The three new captions are in
  all 14 languages.

### Added
- **12 new arguments** from Elijah Johnson Apologetics, anchored to the verses
  they discuss.

## [1.1.0] — 2026-11-25

### Added
- **72 commentaries in the library.** Public-domain and CC0 commentaries in
  English, Hebrew, Latin and Dutch — Matthew Henry, Adam Clarke, John Calvin,
  Rashi, Ramban, Ibn Ezra and more — from Sefaria, CrossWire SWORD modules and
  CCEL, converted to the schema's new v1.5 commentary shape (`<comment>` on a
  verse or a range, book and chapter introductions, inline emphasis, notes and
  references). They read through the same API as the phone app's Commentary
  tab.
- **Commentary columns in the reader.** A commentary opened beside a Bible
  shows one block per commented verse, synced to the Bible columns by book,
  chapter and verse: a range label when a comment covers several verses,
  collapsible introductions, and references that open where they point.
- **Edition info pages for Young's Literal Translation and Webster's Bible**,
  in all 14 languages.
- **Strong's lexicon glosses** in more of the reader's languages, for further
  ranges of the Hebrew and Greek entries.

### Fixed
- **A reader behind a filtering proxy now gets a message instead of a blank
  page.** When the browser reaches the site but something between the two
  refuses the JavaScript bundle, the served HTML had nothing visible in it, so
  the page went white with no notice at all — and the reader could not tell a
  block from a broken site, nor could we. The HTML now carries a hidden,
  inline-styled message that reveals itself when a `/VAADIN/` script or
  stylesheet fails to load, or when nothing has rendered after eight seconds,
  naming a network filter, firewall or proxy as the usual cause and pointing at
  info@common-root.org. It references nothing external, because in this failure
  nothing external loads, and a one-rule `<noscript>` stylesheet un-hides the
  same element when scripting is off entirely. Served in the request's language
  (`?lang=` first, then Accept-Language); English, Finnish and Swedish are
  written and the other eleven locales fall back to English. Reported from
  behind her institute's proxy by Maria Lehtonen (Kotus), whose description of
  the symptom is what made it diagnosable.

### Added
- **Reading orders in the phone app.** The View sheet gains "Reading order"
  for Bibles: Bible order, chronological (the order the events happened),
  Tanakh (the Hebrew Bible's order) and as written (the order the books were
  written), the site's four orders. The book picker lists the books in that
  order, and Previous / Next, swiping and the narration's page-turn follow it:
  chronologically, Next after Genesis 11 is Job 1. The app moves a chapter at a
  time, so a chapter the site's plan splits sits where reading first reaches it.
- **Reading modes in the phone app.** The View sheet gains "Reading mode", the
  site's five: Scriptio Continua, Scriptio Continua (simplified), Chapters
  (1227), Verses (1551) and Titles, with the site's labels and notes in all 14
  languages. The first three run the chapter on as one paragraph without verse
  numbers; Titles shows the edition's section title above the text.
- **Commentaries in the phone app.** A verse gains a Commentary tab: what the
  library's commentaries say about it, one at a time, opening on the last one
  read when it has something on this verse, else the first in the app's
  language. A comment on a range shows on every verse of it, with the range
  above it; references in it open in the reader; Hebrew commentaries read right
  to left. Commentaries stay out of the edition picker.
- **API: `GET /commentaries/{book}/{chapter}/{verse}`**, every openly licensed
  commentary on a verse, as paragraphs of plain runs rather than markup.
- **API: verses carry `title`,** the section heading the edition gives them
  (NIV, NASB, NBLA), for the Titles mode.
- **API: `/texts/{token}/books?order=`** with the reader-link tokens `canon`,
  `chrono`, `tanakh`, `writing`, answering with the books in that order and,
  for `chrono`, `sequence`: every chapter as `CODE.N` in reading order.
- **Buy Me a Coffee in the phone app**: a "Support the Project" card in
  Settings, in the site's own words, and a ♥ beside Settings on the reader,
  like the ♥ in the site's reader toolbar. Both open the page in the phone's
  browser.

## [1.0.5] — 2026-11-23

### Fixed
- **Phone app: the player's buttons were under Android's own bar.** The app
  is drawn edge to edge, and nothing kept room for the gesture line or the
  three navigation buttons, so the listen bar's stop button sat behind them.
  The player now rises above that bar, and every screen's last item (the
  reader's next-chapter button, Sign out in Settings, the end of a picker or
  the View sheet) scrolls clear of it. In phone app 1.0.4,
  which `/app` now offers (versionCode 6).

### Changed
- **Phone app: the `listen` statistic says what was played.** Besides the
  edition it now carries the book, the chapter and the passage (`JHN.3`), so
  Umami can show which chapters are listened to. The Qur'an counts as book `Q`
  with the surah as its chapter. In phone app 1.0.4,
  which `/app` now offers (versionCode 6).

## [1.0.4] — 2026-11-23

### Fixed
- **The phone app's statistics were never sent.** The builds lacked the Umami
  website id, so the app's anonymous screen counts went nowhere. Umami now has
  its own "Common Root? app" website, and phone app 1.0.3 (versionCode 5),
  offered on `/app`, is the first build that reports to it. Settings still
  switches it off.

### Added
- **Screenshots on `/app`.** A cover-flow carousel of five pictures from a
  real phone sits beside the install steps (under them on a phone): a chapter
  with the Greek beneath each verse, a verse compared across editions, its
  cross-references, its comments, and a private note. The picture in focus
  stands in front at full size, the others smaller and behind it on either
  side; it wraps round. Tap a side picture, swipe, use the arrow keys or the
  ‹ › buttons and dots to move; tap the middle one to open it full size. The
  caption under it is in all 14 site languages. About 180 KB in all.
- **Info pages for three more editions** — the Italian Diodati 1885
  (DIO1885) and Riveduta 1927 (RIV1927), and the German Textbibel 1906 (TKW) —
  in all 14 languages, on
  the site and behind "About" in the phone app's edition picker.

## [1.0.3] — 2026-11-23

### Changed
- **`/app` offers the phone app 1.0.2** (versionCode 4), the first APK with the
  edition descriptions from 1.0.2: "About {abbr}" in the edition picker.

## [1.0.2] — 2026-11-20

### Added
- **Edition descriptions in the phone app.** The edition picker has an "About
  KJV" button (for whichever edition is open) that shows the same description
  as the website's info page for it: who made it, when, from what, and the
  facts. It comes in the app's language where the page is translated, else in
  English with a note saying so. Served by a new
  `GET /api/v1/texts/{token}/about`; edition records carry `about` so the app
  offers it only where a page exists (75 of 91 texts today; both halves of a
  hadith pair share the collection's page).

## [1.0.1] — 2026-11-20

### Added
- **`/app` shows a QR code to visitors who are not on an Android phone**, beside
  the advice to open the page there. It leads to `/app` itself, not the APK, so the
  phone gets the install steps too and the code never goes stale.

## [1.0.0] — 2026-11-19

The first stable release, with the phone app's public launch.

### Added
- **Phone app 1.0.1 on `/app`** — the build with sign-in and shared settings.
  1.0.0 cannot sign in (the browser and crypto modules it needs are native), so
  readers update by installing 1.0.1 over it.
- **The phone app signs in through the website.** Settings → Sign in opens the
  site's own login page; the app gets a key of its own (PKCE, `/app/sign-in`,
  `POST /api/v1/auth/token`), listed under API keys and revoked by Sign out. No
  more pasting keys; the password never reaches the app.
- **Shared settings.** `GET`/`PUT /api/v1/me/preferences`: language, default
  edition, comment and cross-reference markers, muted voices and the resume
  position are the same in the app and on the website. `GET /api/v1/me` names
  the account.
- **The app's Settings edits the account's own settings:** the display name
  (`PUT /api/v1/me`), "Continue where I left off", and the muted commenters,
  plus a "Manage account on the website" link for password, email, API keys and
  deleting the account.

### Changed
- The app's Server field shows only in the test build.

### Security
- **Java4Shell (CVE-2026-114938) workaround.** The app's JVM starts with
  `-XX:-UseBASE64Intrinsics`, which turns off the x86-64 Base64 decoder intrinsic
  that a crafted Base64 string can make corrupt memory on AVX-512 VBMI CPUs. No
  fixed Temurin 21 image (21.0.13.1) existed yet; drop the flag once the image has one.

### Fixed
- Resuming where you left off no longer overwrites the saved place. Opening a saved
  position or a shared link saved Genesis 1 first (each column passes through its
  edition's start on the way), and the save of the chapter actually shown was then
  dropped by the five-second throttle. In a narrow column, whose controls wrap into
  a tall bar, the reader also took the chapter before the one shown as the one being read.

## [0.12.9] — 2026-11-19

### Added
- **API: comments, verse cross-references and Strong's numbers** — what a separate client (a
  phone app) needs beyond the text.
  - `GET /api/v1/comments?ref=…&kinds=channel,translator,personal&src=…` — comments by
    reference, one appearance each with all their references. `channel` is the public comments
    with channel and video link; `translator` is one edition's translator notes (needs `src`,
    public-domain editions only); `personal` is the key owner's own comments, drafts included,
    plus their private notes, never cached.
  - `GET /api/v1/channels` — the voices that have public comments.
  - `GET /api/v1/crossrefs/{book}/{chapter}/{verse}` — one verse's cross-references.
  - `GET /api/v1/texts/{token}/{ref}/words` — a passage word by word with Strong's numbers;
    `GET /api/v1/strongs/{id}` — the lexicon entry (`?lang=`);
    `GET /api/v1/strongs/{id}/occurrences?src=…` — where an edition uses a number.
  - Writing, for the key owner's own rows only: `POST /api/v1/comments`,
    `PUT`/`DELETE /api/v1/comments/{id}`, `PUT`/`DELETE /api/v1/notes/{ref}`. A comment is a
    private draft unless `"public": true`, which needs the contributor role as on the site.
  - Dictation, for spoken notes and comments: `POST /api/v1/dictation/tidy` cleans up a
    transcript the phone made; `POST /api/v1/dictation/transcribe` takes a recording when the
    phone cannot transcribe. Nothing is stored. Both call outside services and are off until
    configured (`ANTHROPIC_API_KEY` for tidying, `DICTATION_SPEECH_URL` for transcription),
    with a per-account daily cap (`DICTATION_CALLS_PER_DAY`, default 50). Tidying uses Claude
    Haiku 5.5 by default (`DICTATION_TIDY_MODEL`).
  - A `dictated` marker on notes and comments (migration V25), set through the write routes and
    shown only to the author, so the device holding the recording can offer playback. The
    recording itself is never stored. Included in the account data export.
  All behind the key and the request counter like the rest of `/api/v1`.
- **The Android app, 1.0.0, on the site** — `/app` offers the APK of the Common Root? phone
  app with its size, minimum Android version (7.0) and SHA-256, the steps past Android's
  "unknown apps" prompt, how updates work and what the app collects, in all 14 languages.
  Linked from the home page header and hero and from the shared page header. The APK is
  served by Caddy off disk at `/downloads/android/`, not from the image;
  `android-release.properties` names the current file. It is not on Google Play yet.
- **Guest keys** — `POST /api/v1/guest-keys` gives a read-only key without an account
  (migration V26), limited to 5 an hour per address and 300 an hour in all. Guest keys read;
  they do not write, download whole editions or dictate.
- **The phone app reads every edition**, licensed ones included, a passage at a time, as the
  website does: up to 300 passages of licensed text per key per UTC day
  (`api.app.licensed-reads-per-day`), then 429 until midnight UTC. Licensed text is sent
  `Cache-Control: private`. Whole-edition downloads stay public domain only, for everyone.
- API additions for the app: chapter audio (`audio {mp3, offsets}`) on chapters and editions;
  `?lang=` on `/texts/{src}/books` (local book names) and on `/words` (lexicon glosses);
  `GET /comments?view=counts` (per-verse public comment counts); `/audio/*` answers CORS.
- Edition info pages for JFB, LXXE, VULC and LSG in all 14 locales.

### Fixed
- The About page's lineage chains list every recorded parent again (DRA down to its witness,
  TYN, CUV, VULC, LXXE, SYN, LUT1912, AGR1548's Vulgate branch).
- The shared page header wraps on a phone instead of cutting off its last links.

## [0.12.8] — 2026-11-11

### Added
- **Documentation for the study features.** The overview (English and its nine translations) gains
  sections on lineage rungs, cross-references and Strong's numbers — what each shows, how to switch
  it on, where the data comes from and its limits (witness rungs marked `≈`, unnumbered words
  rather than guessed ones, machine-translated lexicon text with English fallback) — and the short
  notes paragraph becomes "What a free account adds": the private study layer, contributing, and
  export/deletion. The technical document gains the matching sections on the lineage attributes,
  the `cross_reference` table, the `words` layer and lexicon, and the account-owned tables.
- **Edition info pages** for LXX, PGP and TYN, in all 14 locales; Finnish and Swedish corrections to
  the BOM and DC pages.
- Corpus fetches: Or HaChaim, Kli Yakar and Haamek Davar on the Torah.
- Nightly argument refreshes (2026-11-04 to 2026-11-10); new channels in `channels.properties`.

### Fixed
- Spanish and Turkish interface string corrections.

### Changed
- Nightly content job and anchored extractor adjustments (`scripts/automation/nightly_content.sh`,
  `scripts/channels/02b_extract_anchored_ollama.py`).

## [0.12.7] — 2026-11-04

### Added
- **Edition info pages** for BOM and DC, in all 14 locales; FB1776's page updated.
- Nightly argument refreshes (2026-11-02, 2026-11-03) and a refresh of `transcripts/arguments.json`.

### Changed
- **Claude project config restructured.** `CLAUDE_NOTES.md` is now an index over `docs/notes/`;
  standing policies moved to path-scoped `.claude/rules/`; a `PreToolUse` guard hook enforces the
  `hub`-only push, no `git add -A`, and prod-data rules. Development tooling only; no runtime change.

## [0.12.6] — 2026-11-02

### Changed
- **Umami events tidied.** `column-language-change` is one `change` property (`from->to`);
  `reader-view` no longer sends the bare `chapter` property; `reader-option` is no longer sent for
  mode or order; `edition-info-open` is removed (reader and About); `xrefs-toggle` now carries a
  `passage` (book chapter, plus the verse when the column was opened at one).

### Added
- **Edition info page** for DEH, in all 14 locales.
- Nightly argument refreshes and corpus fetch (Malbim on Ketuvim).

## [0.12.5] — 2026-11-01

### Added
- **Arrow-key navigation** in the active column (the one last clicked): Left/Right step chapters,
  Up/Down step verses. While audio is running it follows: a chapter step starts the new chapter's
  player and a verse step seeks to that verse's offset. Ignored while typing, in menus and dialogs,
  or on the audio controls. Up/Down no longer scroll the column natively.
- **Edition info pages** for NAS, NAW, QUD, ABD, TIR, IBM and MAL, in all 14 locales.
- Channels: The Jay Smith Show and HeartCry Missionary Society added to the fetch list.
- Nightly argument refreshes and corpus fetches (Malbim on Torah and Neviim, Rabbeinu Bahya on Torah).

## [0.12.4] — 2026-10-29

### Added
- **Edition info pages** for Sahih al-Bukhari (BUK) and Sahih Muslim (MUS), in all 14 locales.
- Nightly argument refreshes (Belle Liu, Elijah Johnson Apologetics, Bob of Speaker's Corner).
- `scripts/phonon_compare.py`, a listening test of Ollama Phonon against the Azure chapters.

### Changed
- Finnish: the translator's final wording for the About and reader copy, and the reading-lineage
  term "puola" is now "askelma" throughout.
- Weekly living-documentation refresh.

## [0.12.3] — 2026-10-25

### Fixed
- The Comments panel no longer lists translator notes (such as 和合本 1919) as a commenter, in its list or
  its filter. Notes belong to their edition's text and still appear under that column.

## [0.12.2] — 2026-10-25

### Added
- Edition info pages for the Qur'an translations Q-YA and Q-SAB, in all 14 interface languages.
- `scripts/channels/drop_channel.py`: takes a whole channel off the site (ledger entries, fetch block,
  transcripts moved aside rather than deleted) so a removal cannot be undone by the nightly backfill.

### Changed
- One channel removed from the site: 1,426 ledger entries (755 seedable comments). The comments
  on prod are cleared by the seeder's orphan sweep on this deploy.
- Nightly refresh: 23 new arguments, and one new corpus fetch.

## [0.12.1] — 2026-10-24

### Changed
- **`ui-language-change` now sends one coupled property, `from-to`** (for example `en → fi`),
  instead of separate `from` and `to`. Umami breaks each property down on its own, so apart they
  say little (`fi` a hundred times: people leaving Finnish, or arriving?); together the most
  common switches rank as one row each. To allow the hyphen, event property names are now written
  into the script as quoted keys; names are still validated strictly and anything that could
  break out of the quotes is refused. Checked in a real browser on all three delivery paths
  (immediate, debounced, and queued across the language reload).
- **The public-mirror check explains the cache problem it can hit.** It compiles every module
  offline, so after a dependency bump a module never built locally fails with "Cannot access
  central in offline mode", which looks like a real compile error. 0.12.0 was refused that way; the
  script now says what to run (`mvn -q compile` once, online). 0.12.0 was published to the mirror
  afterwards but never deployed: 0.12.1 is the first release of the upgraded stack to go to production.

## [0.12.0] — 2026-10-24

### Security
- **The whole Java stack moves past the point where fixes stopped arriving.** Spring Boot 3.2.5 →
  3.5.16 (Spring Framework 6.1.6 → 6.2.19, Spring Security 6.2.4 → 6.5.11, Hibernate 6.4 → 6.6,
  Flyway 9 → 11, Logback 1.4 → 1.5, MySQL Connector/J 8.3 → 9.7) and Vaadin 24.4.4 → 24.9.18.
  Jackson (2.21.7) and Netty (4.1.137) are pinned one patch above what Boot manages, for advisories
  published after it was cut; the Tomcat 10.1.61 pin from 0.11.7 stays. Measured against the
  shipped jar with the OSV database: **184 advisories (17 critical, 64 high) before, 4 after (none
  critical, one high)**. Fixed along the way: Spring Security's "headers not written" advisory
  (only fixed from 6.5.9) and Vaadin's `/VAADIN` filter bypass (CVE-2026-2742). The four left are
  jsoup (used here only to adjust the HTML head of pages Vaadin generates, never to parse hostile
  XML), commons-lang3 and log4j-api. 180 of the 226 shipped libraries carry coordinates the scan
  can read, so this is strong evidence, not a proof.
- **Vaadin is held at 24.9.18 on purpose.** Flow 24.9.22 and later (Vaadin 24.9.19+) check a Vaadin
  license for Flow itself at runtime: in development mode the app will not start without a
  validated account or a paid maintenance key, and production builds need a server key. 24.9.18
  bundles Flow 24.9.21, the newest without it, and already carries both Vaadin fixes. Vaadin's core
  stays Apache 2.0; the way past 24.9 without a subscription is Vaadin 25, which needs Spring
  Boot 4. The reasoning sits next to `vaadin.version` in the parent pom so nobody bumps it blind.
- **An unused dependency is gone.** The eXist-db client (`exist-core`) was imported nowhere and had
  been pulling about a hundred libraries into the jar: cglib, Jetty 9.4 (end of life), Lucene, LDAP
  and Apache MINA, which accounted for the six critical MINA deserialization advisories. It also
  made the Vaadin 24.9 frontend build fail (it supplied ASM 7.1). Removed from the app; the
  separate `ingestion` module still declares it. The shipped jar is 114 MB, down from about 180.

### Added
- **A daily, validated MySQL backup.** There was no scheduled backup and the newest was three days
  old, while user comments are irreplaceable source data. `scripts/automation/mysql_backup.sh`
  (launchd, 03:40) streams a consistent dump of both databases over SSH, compresses it on the
  Mac, and keeps it only if it validates: gzip-intact, mysqldump's completion marker, at least 30
  tables, the schema-history table present. A failed run leaves the old backups untouched and
  says why in `~/Library/Logs/commonroot/mysql_backup.log`; pruning to the newest 30 happens only
  after a good new backup exists. Nothing is written on the server.

### Changed
- No application source changed for the upgrade. It was checked against a copy of production's
  data on MySQL 8.3 with `ddl-auto=validate` (Flyway 11 validates all 25 migrations, Hibernate 6.6's
  schema validation passes), the 413 tests pass, and in a real browser against the production jar:
  registration, verification, sign-in, comments, cross-references, Strong's numbers, search, the
  language switch and every analytics event.
- **`app/node_modules` is no longer tracked.** 22,942 files of the frontend toolchain were committed
  by accident in 2026-05; nothing reads them from git (the Docker build installs the frontend from
  `package-lock.json`) and every dev run left about 23,000 files showing as changed. They are
  ignored now, along with the production build's cached `app/src/main/bundles/`.
- **The About page's "what's next" paragraph now says what is true.** It claimed full-text
  search across "every text and comment" and listed cross-reference links as still to come.
  Search currently covers every comment and five Bibles (the King James and four Finnish
  editions), not the Qur'an, Hadith or LDS texts, and cross-references have been live since
  0.10.x, so it now reads: *"…cross-references link related Bible passages, and full-text search
  covers every comment and a growing number of the texts. Commentary integration is next."*
  Commentary is the one item genuinely still ahead (the corpus holds no commentary texts yet).
  All 14 interface languages were updated together. Seven of them (ar, de, es, it, ru, sv, zh)
  still said the Qur'an and Hadith were upcoming and have caught up; the Finnish keeps its
  native-reviewed first half. The new clauses in all 13 translations are machine drafts awaiting
  native readers, like the rest of the interface.

## [0.11.7] — 2026-10-23

### Security
- **Embedded Tomcat 10.1.20 → 10.1.61.** Spring Boot 3.2.5 ships Tomcat 10.1.20, which the OSV
  database lists 34 advisories against (7 critical, 16 high): HTTP request smuggling, multipart
  and HTTP/2 denial of service, and several authentication and constraint bypasses. 10.1.61 is
  the current 10.1.x release and has none. Most of those need configuration this app does not
  use (HTTP/2, `web.xml` security constraints, Digest or FORM authenticators, WebDAV), so this
  reduces exposure rather than closing a known hole; the multipart denial of service, reachable
  through Spring's default multipart handling, is the one that plausibly applied. The three
  `tomcat-embed` artifacts are pinned in the parent pom's `dependencyManagement`, ahead of the
  imports: the pom imports the Spring Boot BOM rather than inheriting from the starter parent,
  so the usual `tomcat.version` property is ignored.
- **Not fixed by this, and why.** Spring Security 6.2.4 (the "headers not written" advisory),
  Vaadin 24.4.4 (an unauthenticated `/VAADIN` request skipping the Spring Security filters,
  availability impact only) and Jackson 2.15 have fixes only on newer minor lines, so they need
  the Spring Boot and Vaadin upgrade, planned as its own change rather than a patch bump.

## [0.11.6] — 2026-10-23

### Changed
- **Finnish interface: the first native-speaker review.** A native Finnish reader went through
  the machine-translated interface and 25 wordings were corrected across 16 strings, in the
  reading-order descriptions, the chapter-and-verse "problem" pages and the Qur'an section.
  Mostly naturalness rather than accuracy: "silmiä avaavaa" for "paljastava harjoitus", book
  names capitalised as titles (Psalmit), and sentences split where the machine had run two
  clauses together. One suggestion was deliberately not applied: *arvovaltainen* to
  *autoritaarinen* in the paragraph on how the Qur'an was standardised. The English says "an
  authoritative written text", which *arvovaltainen* carries; *autoritaarinen* means
  authoritarian, a different and loaded claim on that page, and it reads as a false friend
  rather than a judgement. It has been raised with the reviewer.
- **One quotation style throughout the Finnish interface.** The file mixed `»…»` (32), straight
  `"…"` (10) and `”…”` (4) — each correct Finnish alone, incoherent on one page. All 42 are now
  `”…”`, the Kielitoimisto primary form. No key was added or removed, and every placeholder is
  unchanged.

## [0.11.5] — 2026-10-23

### Added
- **Umami events for language, edition info, sharing, search and columns**, to show which
  parts of the site are used and in what languages. Like the others they fire only on a
  person's own action, never when a control is set in code or restored from a link.
  - `ui-language-change` (`from`, `to`): the interface language. The switch reloads the
    page, so the event is queued in `sessionStorage` and sent by the next page once its
    tracker has loaded; sent before the reload it would be lost as the page unloads.
  - `column-language-change` (`from`, `to`): the language a column reads in.
  - `edition-info-open` (`edition`, `from` = `reader` or `about`): opening an edition's
    info page from the reader's (i) button or an About-page card.
  - `link-copy` (`columns`, `ranged`): copying the link to the current view.
  - `column-add` (`columns` after, `via` = `button` or `passage`) and `column-remove`
    (`columns` after, `edition`): the second is a column opened from a cross-reference,
    a Strong's occurrence, a search hit, a comment's reference or the open-passages box.
  - `search-run` (`hits`, `verse_hits`, `comment_hits`, `length`, `language`): one event
    per search, sent once the box has been still for 1.5 s, because it searches as a
    person types and "ala", "alam", "alamainen" are one search. **The query text is not
    sent** unless `religioustext.analytics.search-text=true`, which is off: what a person
    looks up is the most personal thing the site sees, so collecting it is a decision, and
    the About page should say so if it is made.
  - A shared `Analytics` helper builds the calls (property names checked as identifiers,
    values always bound as parameters, null values left out). The queued-event replay
    script must contain no `&`, `<` or `>`: the app shell HTML-escapes inline content, and
    an `&&` reached the browser as `&amp;&amp;`, a syntax error on every page load.
- **Umami events for sign-in, contribution, audio, reader options and the site's own health.**
  The same rules: only a person's own action, nothing about the person.
  - Sign-up funnel: `register-complete`; `register-failure` (`reason` = `email-taken` or
    `error`, never the address); `email-verified`; `email-verify-failure` (`reason`);
    `login-failure`; `login-success`. A sign-in is a form POST answered by a redirect, so there
    is no page to report from: `LoginAnalytics` marks the session when Spring Security
    announces the login, and the next page reports it once and clears the mark. Events raised
    while a page is still loading use `Analytics.trackWhenReady`, which waits for the tracker.
  - Contribution: `comment-post`, `comment-edit`, `comment-delete`, each with `kind` (`own` or
    `channel`); a post also carries `public`, `extra_refs` and `link`, an edit `public`. The
    comment's text is never sent.
  - Audio: `audio-complete` (a chapter played to its end) and `about-listen` (`locale`,
    `section`, read from the file's path), beside the existing `audio-play`.
  - `reader-option` (`option`, `value`, `edition`): one event name for the column controls a
    person changes: `mode`, `order`, `companion`, `rungs` (signed ladder depth), `comments`,
    `numerals` and `sync`. Selects count only a person's own pick.
  - From the edition info page: `edition-open-reader` and `print-link-click` (`abbr`, e.g. KJV),
    the step from reading about an edition to reading it, or ordering it printed.
  - Health, so a broken deploy shows in the dashboard before a reader writes in:
    `edition-empty` (a column loaded an edition and got no books; `order` tells a missing
    corpus from a reading order the edition has no stamps for), `audio-error` (`kind`, `file`,
    the browser's error `code`), `strongs-lookup-failed` (once per number per page load) and
    `search-unavailable` (debounced like `search-run`).

## [0.11.4] — 2026-10-22

### Added
- **German, French and Italian Bible book names.** `booknames_de` (Loccum forms), `booknames_fr`
  (Segond) and `booknames_it` (CEI) replace the English fallback, so editions in those languages
  show their own book names, and the full names parse in the reference box. They are drafts for
  native-speaker review (issues #63, #55, #58), with the open naming questions noted in each file.
- **French book abbreviations.** `bookabbrev_fr` (Gn, Ex, Mt, Ap and the rest) so French readers can
  type references the way they write them; "Mc" is Marc and "Jn" is Jean for French users.
- **Two new editions' info pages**, PDDPT and VBL, in all 14 locales.
- **Contributors on the About page.** A short "Contributors" block thanks the people who have
  improved the site, linked to their GitHub profiles, translated into all UI languages. Names
  are added in `Contributors.java` with a matching `about.contributors.<handle>` string.
- **Lexicon translation, one language a night.** The Strong's translation job gains `--locale` and
  `--pick` (least-complete lexicon/language first), so a nightly run translates one language at a
  time; procedure in `docs/lexicon-translation-job.md`.

### Fixed
- `/docs/api` and `/docs/api/` (without `index.html`) returned a 404 / login redirect because
  Vaadin's router caught them before the static Javadoc; they now forward to the API reference.
  Thanks to @slsgzs-cloud (#65).

### Changed
- `DocsRedirectControllerTest` is a standalone MockMvc test (it no longer boots the whole app and
  its databases), and it now pins the trailing-slash case.
- The weekly corpus-fetch notes no longer list `Gill`, `Geneva` or `Family` as SWORD commentary
  sources (not in the repository, or no distribution licence).

## [0.11.3] — 2026-10-20

### Added
- **Verse highlights.** A signed-in reader can tint any verse in one of five colours, from the
  verse-number dialog (the comment editor, which is private until published, with a colour row above it; the same row is in the private-note editor). A
  highlight belongs to the verse, so it shows in every edition and column, and recolours in place.
  Private to the account; a reader preference switches highlights off; included in the data export
  (migration V24, `highlights`).
- **Account self-service: download your data, delete your account.** The profile page offers a
  JSON export (profile, preferences, notes, saved searches, comments, API-key labels — never key
  hashes) and a password-confirmed, permanent account deletion that removes everything the
  account owns, public comments included. System and admin accounts cannot self-delete. Deleted
  comments leave the search index at the next reindex. The delete dialog carries an optional
  download link for a last copy, and its button names what is lost.
- **Account self-service: change password, change email.** The profile page now has both,
  each re-asking for the current password. An email change mails a confirmation link to the
  *new* address (and a notice to the old one); the sign-in address only changes once the link
  is clicked, and the old session is asked to sign in again (migration V23).
- **Saved searches.** Signed-in readers can star a query in the search dialog to keep it; the
  empty dialog lists their saved searches to re-run or remove. Private to the account
  (migration V22, `saved_searches`).

### Fixed
- The saved-search strings were only in the English bundle; they are now in all locales.
- The ✝ cross-reference toggle is greyed out on Qur'an, hadith and LDS columns, where there are no
  cross-references to show, instead of inviting a click that did nothing.
- Signing out no longer ends on an "Invalid JSON response from server" screen. The logout handler
  sent a plain redirect into the page's own server request; it now answers in the form the
  Vaadin client expects, and still lands the reader back where they were.
- Verses with inline cross-reference markers (RVR09 carries them mid-verse) are no longer cut
  off at the marker: the references are removed and the surrounding text kept. Shipped in the
  next release.

## [0.11.2] — 2026-10-19

### Added
- **Edition info pages** for NASB, YTC, LSV and NBLA in all 14 locales.
- Nightly argument refresh: 857 new arguments (873 anchored).

### Changed
- The About page's "Additional Qur'an translations" coming-soon badge is localised
  (English and Hebrew; other locales fall back to English), and the Hebrew interlinear-editions
  header and note are added.

## [0.11.1] — 2026-10-18

### Added
- **Strong's numbers for the Greek New Testament.** The ⓝ toggle now also numbers the Textus
  Receptus (`bible-grc-tr`) — in its own column and as the Greek rung under every Bible — and a
  double-click on a `G####` number opens the same window as for Hebrew (lexicon entry, "Used N
  times in the Greek New Testament", the passages, each expandable in place with the reader's Bible
  beneath). Numbers come from STEPBible's TAGNT (CC BY 4.0, Tyndale House) matched to the corpus's
  own TR words: 139,970 of 141,041 words (99.24%) carry a number; the stored verses are untouched.
  The Greek lexicon is `i18n/lexicon/greek.properties` (5,523 entries from STEPBible's TBESG, built
  on Abbott-Smith), translated per locale by the same nightly job as the Hebrew one
  (`check_lexicon_translations.py --lexicon greek`). Endpoint `GET /lexicon/greek/{G####}?lang=`.
- **Edition info pages** for IRVHIN, SYN and SV1917 in all 14 locales.
- Nightly argument refreshes: about 1,400 more anchored arguments, including 161 new ones
  from Belle Liu Apologetics (not yet reviewed card by card).
- Belle Liu Apologetics and Elijah Johnson Apologetics recorded as vetted in
  `docs/channel-vetting.md`.

### Changed
- The Strong's toggle is shown from the start, drawn like the cross-reference one.

### Removed
- The 12 auto-flagged Elijah Johnson Apologetics arguments (the summary voiced the position the
  apologist was refuting) are tombstoned in the ledger; they will not be re-extracted. Cards
  already seeded on the site are removed separately.

## [0.10.1] — 2026-10-13

### Added
- **NIV edition info page** in all 14 locales.
- **Belle Liu Apologetics** added to the tracked YouTube channels
  (`channels.properties`), and the argument ledger grew by about 1,200 entries from
  the latest extractor runs.
- **Umami events for cross-references and Strong's numbers**, so feature use shows up
  next to the traffic. All fire only on a person's own click or hover, never when a
  toggle is restored from saved preferences or a shared link. Passages are English
  labels ("Genesis 1:1", "Proverbs 8:22-30") built from the USFM code, so one passage
  is one value whatever the language or edition.
  - `xrefs-toggle` and `strongs-toggle`: the ✝ and ⓝ column toggles, with `state`
    (on/off) and `edition`.
  - `xref-open`: opening a verse's cross-references, with `edition`, `book`, `chapter`,
    `verse`, `source` (the verse) and `count` (the number of cross-references).
  - `xref-follow`: choosing a cross-reference in that dialog, with `edition`, `source`
    and `target`. The target only exists at this second step, which is why it is its
    own event; set against `xref-open` it gives the follow-through rate.
  - `strongs-lookup`: viewing a Strong's entry, with `strongs` (e.g. H430), `via`
    (`tooltip` or `window`) and `source`, the verse the number sits in. The tooltip
    reports once per number per page load, so a pointer sweeping over the same word
    counts once; a double-click opens the full window and reports it as well.
  - `strongs-follow`: choosing a passage in the Strong's window, with `strongs`,
    `source` (where the lookup began) and `target`.
## [0.10.0] — 2026-10-12

### Added
- **Strong's numbers on the original-language text** (Hebrew first). A new ⓝ toggle in
  the column header, beside the comment and cross-reference ones, opens every rung —
  so the Hebrew (WLC) line under each verse is showing — and puts a small number beside
  each Hebrew word. Switching it off only hides the numbers. The Hebrew column itself has
  the toggle too, and `cK.strongs=1` restores it from a link (`docs/link-format.md`).
  The words come from the Open Scriptures Hebrew Bible (CC BY 4.0) and live in their own
  BaseX database, `words` (305,507 words, 299,556 numbered), shipped in the corpus image
  beside the editions; where the database is absent the toggle is simply hidden. Numbers
  appear only on verses whose text matches the source exactly (23,175 of 23,213), so a
  number never sits on text that is not on the page. The corpus's own text is untouched.
- **Strong's tooltip.** Hovering, focusing or tapping a number shows the pointed lemma,
  transliteration, gloss and definition, a machine-translated label where the text came
  from a translation, and the CC BY credit, from one shared opaque tooltip
  (`GET /lexicon/hebrew/{H####}?lang=`, public, cached a day). The lexicon text is
  `i18n/lexicon/hebrew.properties` (8,674 entries from the Open Scriptures Hebrew Lexicon,
  CC BY 4.0, with the KJV-renderings "usage" line left out) plus one
  `hebrew_<lang>.properties` per other interface language, with English per-key fallback.
- **Strong's window.** Double-clicking a number opens the whole entry, how often the word
  occurs in the Hebrew Bible and its first 200 passages. A passage expands in place — the
  whole Hebrew verse with the word highlighted and the other words numbered — and, under it,
  the same verse in the Bible being browsed (else the preferred Bible), found through OSHB's
  Hebrew-to-KJV verse map and per-edition numbering tables; an edition with unknown numbering,
  or a chapter whose verse count differs from the KJV's, gets no line rather than a wrong
  one. The window is in the interface language, with book names from `booknames_<lang>`.
- **Lexicon translation job.** The recurring translation task gains a second duty:
  `scripts/strongs/check_lexicon_translations.py` reports coverage, prints the next batch
  (most frequent words first — the top 400 cover 73.5% of tagged words) and gates the
  files; the procedure is `docs/lexicon-translation-job.md`. The 25 most frequent glosses
  are translated into all 13 locales as a pilot.
- **Native chapter and verse numerals**: Eastern Arabic-Indic digits for Arabic and Hebrew
  letter-numerals for Hebrew, per column language, with a № toggle per column to switch back
  to Western digits.
- `scripts/strongs/`: the normaliser for OSHB's augmented lemmas, the words builder and
  importer (`words-oshb.xml`, `schema/words.xsd`), the verse-numbering and chapter-difference
  generators, and previews, and `scripts/bibles/check_oshb_alignment.py`.
- SVD-E and ONAV info pages in all 13 other interface locales; the updated Brenton English
  Septuagint (LXXUP) marked done.

### Changed
- **CI:** `-XX:+EnableDynamicAgentLoading`, so the order of the tests no longer decides
  whether Mockito works, and the print builder now kills its whole process tree on a
  timeout. The nightly audio job narrates `fi-1933` from an explicit book list that drops
  ESG (its chapter 12 is empty).

## [0.9.6] — 2026-10-10

### Added
- **Cross references in the reader.** OpenBible.info's cross references (CC BY 4.0, about
  340,000 rows, mostly from the Treasury of Scripture Knowledge) are seeded at boot from a
  zip in the jar (Flyway V20 `cross_reference`, V21 `show_xref_markers`), gated by the
  file's sha256 and upserted on the natural key. A cross badge after a verse opens a dialog
  (top 10 by votes, Show all, Open all, the CC BY credit and a statement of the changes
  made). Markers are hidden by default: a per-column toggle, a saved preference, and
  `cK.xrefs=1` in reader links (`docs/link-format.md`). A column opened from a reference
  or a comment's passage link inherits the origin's marker toggles. The API serves them at
  `GET /api/v1/crossrefs/{book}/{chapter}`. Interface text is translated in every locale.
- **Cross references in a printed Bible**, in the outer margin (the wide one-column
  format) or inline after each verse in smaller type, one to five per verse, with the
  credit and changes statement in the rights package. Left-to-right editions with book
  names are supported; chapters whose numbering differs from the KJV get none.
- **"Create print package" on the order page**, for administrators, where the server has
  the project and the print fonts (`/designer/package`, off on a production build).
  Where it cannot build, the button saves a **print order file** instead: a reference
  (`CR-XXXXXXXX`), the settings and a spec id, which `build_package.py --order FILE
  [--order-id N]` rebuilds into the package, stamping the printer's order number into it.
- **"How an order would work"** on the order page, with an example order file, and
  `?xrefs=` in the link to the page. Page estimates are re-anchored to measured runs.
- `build_package.py --body-size`, and a final `RESULT {json}` line for programs.
- Japanese info page for KJV; `versification-ledger.tsv` classifying each edition's
  verse numbering against the KJV.

### Changed
- **The search reindexer is additive and per edition** and defaults to every edition in
  BaseX, so a run without `SCRIPTURE_EDITIONS` no longer leaves prod's index holding only
  KJV; memory holds one edition at a time.
- The About page's reading-orders section is translated into the 13 other interface
  locales, and audio narrates About text only in its own language.
- The nightly backfill processes chapter-only windows.
- **The reader-view event carries a combined `passage` property** ("Ephesians 5")
  alongside edition, book and chapter. Umami's Properties tab breaks each property
  down separately, so a chapter number alone was meaningless without its book. The
  book is the English name, so one passage counts as one value across every edition
  and language.

## [0.9.5] — 2026-10-07

### Fixed
- **The public-mirror leak sweep passes again.** `tts_about.py` defaulted its output
  directory to an absolute path on the maintainer's machine; it now takes `tts_build`'s
  default (`COMMONROOT_AUDIO_DIR`, else `./audio`), as its sibling does, so a run on the
  maintainer's machine needs that variable set or `--out` passed. A comment in the
  anchored extractor that named the maintainer now says "the maintainer's list". The
  sweep refused both, which held back the mirror's 0.9.3 and 0.9.4 releases; 0.9.5 is the
  first mirror release since 0.9.2. No application code changed, so prod stays on 0.9.4.

## [0.9.4] — 2026-10-07

### Added
- **The About page can be listened to.** Each essay section has a Listen button,
  narrated from the interface bundles in every language. `tts_about.py` shares the
  chapter job's ledger and budget accounting, with `about/<locale>/<section>` keys
  that cannot collide with chapter keys; a separate `about-index.json` manifest
  (`commonroot.audio.aboutIndex`) tells the page which sections have audio, and
  `about.listen` was added to all 15 UI bundles.
- **Reader chapter views reach Umami**, as an event carrying the edition, book and
  chapter. It rides the scroll controller's existing, already-debounced chapter-change
  callback, so it fires once per column on a genuine change rather than on every scroll,
  and it resolves the source token to the catalogue's display name.
- **The chapter audio play button is tagged for Umami.** It counts engagement with the
  control (first play, every pause or resume, auto-advance), not distinct completed
  listens.
- Japanese info page for FB1642.

### Changed
- **Reader links stay short and the address bar is left alone.** `history.replaceState`
  is gone, so the URL is no longer rewritten under the reader. Copy-link now keeps the end
  of a ranged open (`EPH.5.24-28`), and `ReaderLink.build` omits `cols`, `sync` (unless a
  multi-column `sync=0`), `mode=verses`, and `lang` when it matches the first edition's
  language. The short form is documented in `docs/link-format.md` and covered by
  `ReaderLinkShortFormTest`.
- **The technical document is brought up to date.** The Web API section is rewritten as
  shipped, and interface localization, Flyway migrations and production deployment are
  documented, along with Quran, Hadith and LDS sourcing and the per-language audio
  segment limits. The ingestion table's Language column, blank for every Bible because the
  generator read `@lang` rather than the schema's `bcp47Language`, now fills in, and the
  channel list is summarised as counts per tradition.

## [0.9.3] — 2026-10-06

### Added
- An always-visible play control for chapter audio, next to the book selector — starting
  playback no longer requires scrolling back up to the chapter heading.
- **Every Bible in the corpus gets an About card.** 39 were hand-listed before; every other
  ingested Bible now gets one too, derived from its catalogue row. French Ostervald (OST)
  is the first new ingestion to rely on it — ingested earlier, uncarded until now.
- Japanese info page for AGR1548.

### Changed
- **Arabic print books and the order-page preview use Arabic-Indic digits** (٠-٩, in the
  script's own face) for verse numbers, chapter numerals, folios and running heads,
  matching the 1872 printing the eBible Van Dyck was compared with. Hebrew and the Latin
  front-page text are unchanged.
- The About page's translation cards sort themselves by language then abbreviation, so a
  newly added edition lands in the right place automatically.
- The SVD and CUV info pages' 13 translations now say what the English pages already did:
  the corpus holds more than one Arabic/Chinese Bible each.

## [0.9.2] — 2026-10-05

### Added
- **Smith & Van Dyck (eBible text) can be printed.** The 1865 Arabic translation, from
  eBible.org, fully vowelled. Its wording was compared with the Internet Archive scan of
  the 1872 London printing (Genesis 1:1-5, Psalm 23, John 3:16-21, Romans 8:1-4: 276 of 279
  words identical, the rest modernised spelling); the evidence and its limits are in the
  rights registry. The older Van Dyck card on About is now labelled "older text" and is not
  offered for printing, because its electronic source cannot be traced.
- **Arabic front pages.** The title and about pages of an Arabic book, and the same pages in
  the order page's preview, are in Arabic instead of English, with the licence notice for
  ONAV. The wording is a draft that an Arabic reader still has to check before a copy is
  printed.
- Japanese info pages for BES and FBV.

### Fixed
- **A space before punctuation in 916 KJV verses** ("the LORD ."), left by the first
  footnote repair, and in 359 of its note anchors. The USFM converter turned every
  character marker into a space; it now keeps the spacing around markers, and
  `09_extract_inline_notes.py --respace` repairs text and anchors an earlier run left.

### Changed
- The order page's preview and print list now follow the registry of printable editions,
  which includes the eBible Van Dyck.

## [0.9.1] — 2026-10-03

### Added
- **Open New Arabic Version (ONAV) can be printed.** It is the first licensed,
  right-to-left edition on the order page: the book carries Biblica's credit and
  its CC BY-SA 4.0 licence, and a rearranged order says so on its rights page.
  The rights package now supports licensed editions and right-to-left binding.
- **The order page's preview is set from the edition you choose.** It fetches
  real passages of that edition from the new `/designer/sample` endpoint — the
  opening, a book boundary and the closing page, in the chosen order — with the
  edition's own book names and script. The "Example text" toggle, and the
  embedded WEB, Hebrew and Arabic samples behind it, are gone.
- The KJV's translator footnotes now come back as comments under the KJV column.

### Fixed
- **KJV verse text.** Translator footnotes had been flattened into 5,844 verses
  ("…and it was so.1.30 life: Heb. a living soul"). They are taken out of the
  text, using eBible's KJV 1769 USFM as the witness, and kept as 6,959 notes.
  Anything printed from the KJV before this has them in the text.
- The stamp scripts (chronological, Tanakh, writing) refused chapters that hold
  several verses with the same number, which left 5,328 verses of the Septuagint
  without a sequence. A repeated number is now addressed by its occurrence.

### Changed
- The print list is kept in one place on the server (`PrintEditions`); the info
  pages' print link and the preview endpoint both follow it.

## [0.9.0] — 2026-10-03

First tagged as 0.8.12, then re-released as 0.9.0 before it was deployed: print-ready
Bibles and a second reading order are a feature release, not a patch. 0.8.12 was
never deployed and has the same content.

### Added
- **Print this Bible.** An order page (`/edition-designer.html`) that previews
  real page spreads and produces a print-ready PDF package for the printer: PDF
  generator with our own typography (two columns, drop caps, balanced columns,
  book rules across the page, running heads), a rights registry that records
  each edition's provenance (public domain by age, or its open licence), and a
  package with RIGHTS, SPEC and MANIFEST files. Reached from an edition's info
  page, shown only for editions that can be printed; defaults come from a
  signed-in user's preferences.
- **Writing order**, a second chronological order beside the event order: each
  book at the midpoint of the date range scholars give for its final form
  (critical consensus). Available in the reader, downloads, About and print.
- **Book look for signed-in users.** The reader takes the printed book's look
  (EB Garamond, drop caps, an accent colour with a picker) from new user
  preferences; anonymous readers keep the existing reader.
- **Right-to-left printing** for Arabic and Hebrew (shaped, mirrored columns,
  drop cap and gutter on the right) and **Chinese printing** (Noto Serif TC
  subset, front pages in Traditional Chinese — a draft awaiting a native reader).
- **Three new editions:** the Chinese Union Version in its 1919 form (from
  Chinese Wikisource, with footnotes), the Arabic Van Dyck in the fully vowelled
  eBible.org text, and Biblica's Open New Arabic Version (CC BY-SA 4.0), each
  with an English info page and an About card. Japanese info pages for RV, WEB
  and WLC.
- Self-hosted OFL fonts for the book look and for printing, with licence files.

### Fixed
- **Page margins in generated PDFs.** The gutter was on the outer edge from
  page 2 on; every PDF built before this release has it and must be rebuilt.
- WEB footnotes that had truncated verse text are moved to the notes ledger and
  the verses repaired.
- The print links on info pages no longer fail with "Could not navigate".
- The USFM converter accepts a bridged verse written after a right-to-left mark.

### Changed
- The SVD and CUV info pages (English) no longer claim to be the only Arabic or
  Chinese Bible in the reader; their translations follow in the next wave.
- The nightly content job runs from launchd at 22:00.
- Database migration V19 adds the reader-look columns to user preferences.

## [0.8.11] — 2026-09-22

### Added
- **Edition info for the Geneva Bible (GNV) in Japanese**, completing all
  fourteen interface languages for that edition.

## [0.8.10] — 2026-09-21

### Added
- **Verse-anchored whole-transcript extraction.** The extractors only ever saw
  the first 3,000 characters of a transcript. The median is ~5k but the mean is
  ~24k and p90 ~74k, so on a long debate the model was summarising the intro —
  46% of useful entries carried no verse reference at all. `verse_scan.py` now
  scans the whole transcript by regex, with no model, for spoken citations and
  clusters them into windows; only those windows go to the model, which emits
  several timestamped arguments per video with `&t=` deep links. Measured on a
  500-video random sample: 2.1× the model calls for 7.2× the verse references,
  where a blind chunked sweep would have cost 8–10× for the same coverage. The
  pass is additive — existing entries and their minted permalink ids are never
  touched, verified byte-identical over a pilot run.
- **Edition info for the Reina-Valera 1909 (RVR09) and the Smith–Van Dyke (SVD)**,
  English plus thirteen translations, and the **Vulgate (VUL) in Japanese**.

### Fixed
- **Chapter audio never actually played.** Three bugs stacked. `/audio/**` was
  missing from SecurityConfig's permitAll list, so every mp3 and offsets JSON
  redirected to `/login`: the `<audio>` element got HTML and stayed silent, and
  the offsets fetch failed its JSON parse into an empty catch, so the text did
  not highlight either — one root cause, two symptoms. Behind it,
  `ResourceHttpRequestHandler` threw on an attribute only the DispatcherServlet
  sets, and there is no DispatcherServlet on that route by design; the servlet
  now sets it from `getPathInfo()`. And the player's host div shrink-wrapped to
  the 24px play button, so its `width:100%` resolved to 24px. Verified: mp3 200,
  offsets 200, Range → 206, traversal refused, player 287px, verses highlighting
  in step.
- **Japanese and Turkish rendered without flags in the language pickers.**
  `LocaleUtil.LOCALES` listed fourteen locales while `LanguageSelect.LABELS` held
  thirteen, so Japanese fell through to `Locale.getDisplayName()`; ReaderView's
  separate flag and name maps were missing `tr` entirely, so Turkish showed as a
  bare language code.
- **Timestamped deep links would have been dropped at seed time.** `video_link`
  sat on the entry, but DataSeeder reads it per reference — it now sits on the
  ref. Chapter-only citations ("Romans 9", no verse) are no longer emitted as
  refs either: the seeder skips `verse==0`, so they would have created comments
  attached to nothing, and they were 57% of anchors on one dry run. They still
  locate windows and still inform the summary.
- A `--dry-run` summary printed "Output: arguments.json", claiming a write that
  never happened.

### Changed
- **Per-voice speaking rate; Hebrew slowed 20%.** `build_ssml` emitted no
  `<prosody>`, so every voice ran at its factory default — measured across
  generated chapters, Finnish at 118 wpm and Arabic at 113, against
  `he-IL-AvriNeural` at 180, a news-reader pace where everyone else is unhurried.
  The rate map is keyed by voice rather than language, since it is the voice that
  varies; voices absent from it emit byte-identical SSML. The 97 Hebrew chapters
  made at the old rate were discarded and regenerated.
- **The TTS queue now takes one public-domain bible per language** — he, ru, de,
  fr, es, it, sv, en — superseding the traffic ordering, with fi-1933 moved last
  to be finished after the eight rather than abandoned.
- JFB 2026 recorded in the lineage YEARS map, which had been reading the value
  from BaseX rather than being its source of truth.


## [0.8.9] — 2026-09-18

_Released as 0.8.9, not 0.8.8: `v0.8.8` was tagged on a commit whose poms still
read `0.8.8-SNAPSHOT`, so it is not a releasable tree. That tag is left in place
and superseded by this release._


### Added
- **Japanese (ja), the fourteenth UI language.** Full interface bundle with no
  key gaps against the English base — something the other twelve locales cannot
  currently claim, each still missing the same eight keys. Book names, reference
  parsing, the language select's flag and native name, social-preview `og:` tags
  and a 2,500-character TTS segment size all landed with it. The Japanese
  scripture text ships in the BaseX image, not this one.
- **Edition info for the Luther 1912 (LUT1912)**, English plus twelve
  translations. As with any edition, the page is half the shipment: the text
  lives in BaseX and both images must reach prod together.
- **Static serving for chapter audio.** `AudioStaticConfig` registers a resource
  handler for the on-disk audio directory that prod bind-mounts read-only, so
  audio still never enters the app image.

### Changed
- **Donations moved from GitHub Sponsors to Buy Me a Coffee.** The Sponsors
  enrolment was never completed, so `github.com/sponsors/christa-claw` resolved
  to the profile page rather than a sponsor button — every donate link in the
  app, the docs and the README pointed at a dead end. All of them now go to
  `https://buymeacoffee.com/christaclaw`: the reader toolbar ♥ link, the About
  nav link, the About support callout and the About footer (`SPONSOR_URL` is
  now `DONATE_URL` in both `ReaderView` and `AboutView`), plus `README.md`,
  `.github/FUNDING.yml` and the Support section of all ten `docs/src/overview`
  files. The call to action is translated in all thirteen UI bundles
  ("♥ Buy me a coffee", "♥ Offrez-moi un café", "♥ 请我喝杯咖啡", …) and the
  supporting copy now says *your support* rather than *sponsorship*.

## [0.8.7] — 2026-09-16

### Added
- **A chapter audio player in the reader.** A play control sits beside each
  chapter heading for editions with generated audio, and the text follows the
  voice from the per-verse offsets the generator already writes. The highlight
  is scoped to the column root, because verse ids repeat across columns; one
  player runs at a time; both the wrapped (rungs/companion) and flat verse DOM
  shapes are handled. The manifest now carries each book's directory, so the
  reader never has to know the naming convention.
- **Edition info for the World English Bible (WEB)**, English plus twelve
  translations. This completes the Phase 3 lineage rung above ASV — WEB was the
  last leaf on the corpus's longest chain (WEB → ASV → RV → KJV → GNV) without a
  page, and the ASV page already promised a reciprocal rung back to it. The page
  explains the blank year rather than asserting one (the WEB has no single
  edition date), draws the Yahweh/Jehovah contrast against our ASV directly, and
  states plainly that our copy carries 80 books including 3 and 4 Maccabees and
  Psalm 151 but not Baruch — which looks like an ingestion gap on our side,
  worth a separate look.

### Fixed
- **Newly generated chapters were invisible on prod.** `nightly_tts.sh` shipped
  `index.json` under `--ignore-existing`, so the server kept serving a manifest
  frozen at its first copy while the mp3s kept arriving. The manifest is now
  shipped separately. This is the known gap recorded in the deploy checklist.

### Changed
- **Audio book folders are numbered by canonical position** per edition
  (`01_GEN`), so a directory listing sorts in reading order. The numbering comes
  from each edition's own book order rather than a fixed table — DRA has 72
  books.
- Arabic moved ahead of Finnish in the TTS queue.
- Small-batch printing contact added to the printer outreach notes.

### Known issues
- **The scheduled edition-page task's pending guard is stale.** It greps the
  `EditionInfo.java` diff for `PAGES.put`, but page content now lives in the
  `i18n/editions` property bundles, so it always returns 0 and the cap can never
  trip. Its `\uXXXX` escaping rule is stale for the same reason.

## [0.8.6] — 2026-09-14

### Added
- **Chapter audio.** A nightly job generates one mp3 per chapter with a JSON of
  per-verse millisecond offsets, from SSML `<bookmark>` events, rationed against
  Azure's free tier and a lifetime character cap. Chapter-level rather than
  per-verse: a file per verse gives every verse a terminal falling contour and
  an mp3 padding gap. Offsets are shifted by the joined file's true `ffprobe`
  duration, not the SDK's reported speech length. Audio never enters an image —
  prod serves it from disk, additively, so a half-finished book is a book that
  gains chapters each night.
- **Audio markers** in the source and book selectors, from a manifest rebuilt by
  scanning the audio directory. Never derived from the generator's ledger: the
  reader must not offer a file that 404s. Book coverage is partial by nature, so
  the marker means "some" and the tooltip carries the count.
- **A machine-translation notice** on About and edition pages in any language no
  native speaker has read through. It fails toward showing — only an explicit
  `i18n.status=reviewed` suppresses it — and it is bilingual, because a notice
  that is itself machine-translated would otherwise undermine its own claim.

### Fixed
- **The chapter label read "章 1" in Chinese**, where the number belongs first
  (第1章). `reader.chapterAbbrev` becomes `reader.chapterLabel`, a pattern;
  twelve languages keep their exact previous rendering.
- **Reference lists ignored non-ASCII separators.** The Chinese placeholder
  shows `约翰福音 1:1、罗马书 9:5` and the Arabic one uses `،` — typing what the
  field asked for parsed nothing. Full-width and ideographic commas and both
  semicolons now separate references.
- **Six Chinese keys fell back to English mid-interface**, including
  `reader.group.commentary` inside the otherwise-Chinese source dropdown, and a
  preferences helper that quoted a settings label which does not exist.

### Changed
- Corpus schema **v1.4**: a `commentary` text type, and `book/@code` and
  `verse/@globalTanakhSeq` declared — both already written by every importer and
  read by the app, so the schema had been describing a narrower corpus than the
  one on disk.

### Thanks
- **u/LiuMarife** and **u/plantcount** (r/ChineseLanguage, r/translator) for
  reading the Chinese strings, and for the finding behind the machine-translation
  notice: the short UI strings mostly survived machine translation, the long
  prose largely did not.
- **u/Sungodatemychildren** and **u/JosephEK** (r/hebrew) for the Hebrew review.

## [0.8.5] — 2026-09-08

### Added
- **Downloads through the API** (#1): `GET /api/v1/texts/{token}/download`
  serves a whole edition as the authentic corpus XML — the same document the
  old route served — behind the key, metered against the key's monthly byte
  allowance (429 `bytes_quota_exceeded`), licence-gated like every text route,
  with a strong ETag `"{id}@{corpusHash}"` so a repeat pull with
  `If-None-Match` is a 304 that counts nothing. XML only; whole editions carry
  no attestation tag (a 31,000-verse bundle cannot be verified under the
  `/verify` caps — chapters and passages remain the attested surface).
  Documented on `/api/docs#downloads`; five Postman requests (D1–D5).

### Removed
- **The anonymous download** (#2): `/download/{key}` answers 410 Gone with a
  pointer to the API; the `/download` index stays as a plain-text pointer
  because it is bookmarked. The ⤓ XML buttons are gone from the About-page
  cards and the "Take the texts with you" paragraph now describes the keyed
  route, in all 13 bundles in the same release. Reading the site still needs
  no account; only taking the corpus away does.

### Changed
- `docs/api-spec.md` §0 records the download as built; deliberation phrasing
  in the public documents replaced by "the maintainer", and the export sweep
  now flags it.

Closes #1, closes #2.

## [0.8.4] — 2026-09-08

### Added
- **Current location.** A signed-in reader's position is now recorded from
  the first chapter they read — no visit to Preferences needed — and the reader
  opens there on the next bare `/reader`. Preferences shows it under "Current
  location", one line per column with localised book names ("KJV · Genesis
  12:3", "Q-AR · Surah 2:255"), an *Open* link that replays it and a *Forget*
  button for starting a new read-through. Unticking "Continue where I left off"
  still stops the recording and forgets the position. Preferences also gained a
  *Profile* button — there was no way back.
- `CONTRIBUTING.md` in the public mirror: PRs are applied to the working
  repository and appear in the next release commit; issues are the backlog.
- Public issue tracker at github.com/christa-claw/common-root/issues, seeded
  with the open items from the engineering notes and design documents, plus
  one "Verify … texts" issue per interface language.

### Changed
- `publish_public.sh` compiles the export (`mvn -o compile`, both modules)
  before pushing and refuses a tree that would not build from a clean clone.
- Public repository settings: Actions, Wiki and Projects off (nothing is built
  there), Dependabot alerts on, head branches deleted on merge, and a ruleset
  that blocks deleting or moving `v*` tags. Dependabot alerts on for the
  working repository too.

## [0.8.3] — 2026-09-08

### Changed
- **Edition information pages dual-licensed** AGPL-3.0-or-later / CC BY-SA 4.0
  (`i18n/editions/LICENSE.md`, `NOTICE`), so the prose can be reused the way
  encyclopaedic text is, with attribution and share-alike.

## [0.8.2] — 2026-09-08

### Changed
- **Licence: GNU Affero General Public License v3.0 or later.** The public
  mirror's first export (0.8.1, 2026-09-08) went out under Apache-2.0 and was
  relicensed the same morning; that one release stays available under the
  terms it carried, everything from 0.8.2 is AGPL-3.0-or-later. Every Java,
  Python and shell source now opens with an SPDX line and copyright notice;
  `pom.xml` declares the licence; `NOTICE` spells out the section-13
  obligation for anyone running a modified instance as a service.

## [0.8.1] — 2026-09-08

### Added
- **Public mirror of the code** at github.com/christa-claw/common-root, under
  Apache-2.0. `scripts/publish/publish_public.sh` exports an allow-list of
  tracked paths (`scripts/publish/public-paths.txt`) as one commit per release
  — the public history is the sequence of releases, nothing else. Design
  notes, correspondence, audits, the argument and note ledgers, the channel
  registry and the automation plists stay private; the Docker build gets
  empty placeholders for the data files it expects. `check` mode runs a leak
  sweep (gitleaks when installed, plus pattern greps and a dangling-reference
  list) and is what `publish` refuses on.

- The Postman collection (`docs/api-postman-collection.json`) is served at
  `/docs/api-postman-collection.json` and linked from `/api/docs`; its default
  `baseUrl` is production. The stale September-4 duplicate is gone.

### Changed
- Reader Preferences shows the unabbreviated reading-order names
  (`order.full.*` in all 13 bundles); the toolbar keeps the short forms.
- Machine-specific paths removed from code and scripts: the local bible-api
  clone is `$BIBLE_API_SOURCE` (default `~/bible-api-source`) for the
  ingestion service and `03_ingest_originals.py`; `02_extract_ctl.sh` and
  `make_og_image.py` find the repo relative to themselves. Point
  `BIBLE_API_SOURCE` at the clone before running either.
- Code comments no longer cite the private engineering notes by file name.

## [0.8.0] — 2026-09-07

### Added
- **Web API v1** (`/api/v1`, docs at `/api/docs`; design in `docs/api-design.md`,
  spec in `docs/api-spec.md`, test obligations in `docs/api-test-cases.md`).
  Read-only and key-authenticated — reading the site itself still needs no
  account; the API is not a reading surface.
  - **Keys** (`crk_…`, hashed at rest, shown once, up to five live per account,
    header-only — a key in a query string is refused even when valid) with two
    monthly allowances per key (requests and download bytes, calendar month
    UTC) plus a per-key burst limit; `X-RateLimit-*` on every metered response,
    `429 + Retry-After` past the line. Managed from the profile page.
  - **Editions** (`/texts`, `/texts/{token}`, `/texts/{token}/books` — the
    table of contents with the chapters that actually exist), **passages**
    (`/texts/{token}/{ref}` as JSON or corpus XML; `/passages?refs=` for
    scattered verses across books and editions, `kjv:1JN.5.7,web:1JN.5.7`),
    all addressed by the reader-link vocabulary (tokens, `JHN.3.16`, `Q.2.255`).
    JSON verse text is the reader's display text; XML is the raw corpus element.
  - **Attestation**: every passage response carries an HMAC over a canonical
    form of the texts (edition, ref, cleaned verses, corpus label, mint time,
    build) — never the wire bytes — so a saved response verifies later via
    `POST /verify`, which answers `valid` plus `corpus: current | superseded`
    and never says why a bundle failed. XML responses embed it as a processing
    instruction; a saved file is self-validating.
  - **Licence gate**: licensed editions (NIV, NASB, …) are 403 on every API text
    route whatever key is presented — the About page's "not redistributed
    outside the platform" made true for the API too. Metadata stays open.
  - `GET /api/v1/health` (no key): 200/503 with a per-subsystem breakdown — the
    uptime signal the thirteen-day Meilisearch nap showed we lacked.
- V18 migration: `api_keys`, `api_usage`.
- **Edition info pages for three more editions, each in all 13 interface
  languages:** the Berean Standard Bible (BSB), Darby 1885 (DBY) and
  Diodati 1649 (DIO). Agricola 1548 (AGR1548) revised in all 13 languages.

### Changed
- `nightly_content.sh` runs `03_enrich_arguments.py` after extraction, so new
  arguments carry per-verse timecodes (`&t=`) — the "Watch the argument" link
  had been landing at the top of the video for everything extracted since July.
- `transcripts/arguments.json` re-enriched: 21,354 of 21,364 refs now carry a
  video link, 7,965 a timecode (was 3,449 / 1,112).

### Not yet
- Downloads through the API (`/texts/{token}/download`) and the retirement of
  the anonymous `/download` route with its About-page sentence: next release.
  `/download` is unchanged in this one.

## [0.7.5] — 2026-09-01

### Added
- **Edition info pages for seven more editions, each in all 13 interface
  languages:** the Geneva Bible (GNV), Douay-Rheims (DRA), American Standard
  Version (ASV), the 1938 Korean Revised Version (KR3338), Elberfelder (ELB),
  the Chinese Union Version (CUV) and the Modern Hebrew Bible (HEBM).
- **Two new channels indexed:** Towards Eternity and Maybe God Podcast join
  the argument corpus with 276 newly extracted arguments between them, on top
  of the nightly refreshes.

### Changed
- **Edition info pages moved out of Java into properties files** — the prose
  now lives beside the other i18n resources instead of inside view classes,
  and a build-time check script enforces the class-size rule that motivated
  the move.
- ELB's Chinese page uses the house term for the Textus Receptus.

### Fixed
- **Scroll position is kept when switching language** instead of jumping back
  to the top of the reader.

## [0.7.4] — 2026-08-28

### Added
- **Language-specific URL paths for every interface language.** `/fi`,
  `/reader/he` and friends are now first-class routes for all 13 locales,
  registered on the Vaadin router from the same `LocaleUtil.LOCALES` list the
  language dropdown uses — a locale added there gets its routes, its security
  whitelist entry and its sitemap rows automatically. The legacy `?lang=`
  format keeps working unchanged, and both land on identical pages with the
  rest of the query string handled identically.
- **Localized link previews.** OpenGraph/Twitter title and description are
  served in the language the URL names — both formats — with new translations
  for Finnish, Swedish, Russian, Chinese, Italian and Turkish (drafted, worth
  a native-speaker pass). Portuguese was removed: it was never an interface
  language.
- **Sitemap lists the language editions with reciprocal hreflang clusters.**
  Each variant of `/` and `/reader` carries `xhtml:link` alternates for every
  language plus `x-default` at the English base page, so the editions are
  marked as translations of one page rather than competing content.

### Changed
- **The language dropdown now prefers the path form.** On `/`, `/reader` or an
  existing language path it navigates to `/{lang}` / `/reader/{lang}`
  (preserving the rest of the query string); only routes with no language path
  variant fall back to `?lang=`.
- **`<html lang>` follows the active language** in the bootstrap HTML and
  after client-side switches; text direction handling is unchanged.
- **`/en` and `/reader/en` canonicalise to `/` and `/reader`** and are not
  listed in the sitemap — same English pages, and two self-canonical URLs
  would split ranking between duplicates.

### Fixed
- **`?lang=` link previews were always English.** The query string was being
  parsed out of `getPathInfo()`, which never contains one; the language
  parameter is now read from the request directly.

## [0.7.3] — 2026-08-28

### Added
- **Edition info pages for seven more editions, and two of them complete in
  every interface language.** The Textus Receptus and the Latin Vulgate now have
  a `/edition/:abbr` page in all thirteen locales; Diodati, Douay-Rheims,
  Elberfelder, the Free Bible Version, the Geneva Bible and the Hebrew Bible have
  their English page, with translations to follow. The Vulgate page is the
  lineage root the Douay-Rheims rungs point back to, which is the reason it was
  taken before the leaves.

  Translations are checked mechanically rather than by eye: `scripts/site/
  check_edition_info.py` compares every translated entry against its English
  original on fact count, hero-paragraph count, cross-link targets, reader href
  and every date carried over in any numeral form, and reports per-edition
  locale coverage. A page that silently loses a paragraph in one of twelve
  languages is exactly the failure nobody would catch reading it. Findings that
  are correct — a date written out in words, or in a language's own idiom — live
  in an acknowledged list, so a non-zero exit means something new drifted.

### Changed
- **Prod pins the app image by version instead of pulling `:latest`.** The compose
  file now reads `app:${APP_TAG:-latest}` and `.env` on the server carries
  `APP_TAG=<version>`, so a deploy pulls a tag the box has never seen. Three things
  follow. Staleness stops being possible rather than merely unlikely — `docker
  compose pull` did re-resolve `:latest` correctly, but nothing on the box could
  tell you which build was running, which is what the corpus block's `rm -sf` +
  `rmi` dance exists to answer. `docker compose ps` and `.env` now name the running
  version without asking the app, so a mislabelled badge can be checked against the
  box. And rollback becomes `APP_TAG=0.7.0` plus `up -d app` — a pull, since CI has
  been tagging every image with its pom version all along.

  This is also the structural half of the SNAPSHOT policy added in 0.6.8. That gate
  stops a snapshot being BUILT as `:latest`; pinning removes the ambiguity that made
  the gate necessary, because prod no longer follows a moving tag at all. `basex`
  still rides `:latest`: `build_basex_image.sh` pushes only that, so pinning the
  corpus needs the script to tag its image and a decision about what to version it
  by — the corpus has no pom.


## [0.7.2] — 2026-08-24

### Added
- **The Emphatic Diaglott interlinear (DIAGIL) joins the corpus**, in a new
  *Interlinear & Study Editions* section of the About page rather than in the
  grid of Bibles. Benjamin Wilson's 1864 volume prints two English texts, and
  they disagree at John 1:1 — the sublinear gloss reads *"and a god was the
  Word"*, Wilson's own Emphatic Version *"and the LOGOS was God"*. What is
  ingested here is the gloss, which is the column that gets cited, so it is
  labelled as a gloss and kept apart from the reading editions: a word-for-word
  alignment aid records how the Greek is assembled, not how the translator
  judged it should be read. Following its Griesbach base the edition omits
  Acts 8:37 and Luke 17:36; the numbering leaves those two places empty rather
  than closing the gap, so references still line up verse-for-verse against
  every other edition. 27 books, 7,955 verses.

- **Edition info pages for CUV, DBY and DIAGIL**, continuing the one-batch-at-
  a-time fill of `/edition/:abbr`. The **Chinese Union Version** (1919) —
  commissioned by the 1890 Shanghai missionary conference, twenty-nine years of
  committee work, the English Revised Version as its working base, and the only
  Chinese Bible here, so a Chinese interface reaches it through the catalogue
  scan rather than a curated pick. The **French Darby** (1885) — the Pau–Vevey
  Bible, finished three years after Darby's death, sibling to the Elberfelder
  already in the corpus and the text his English Old Testament was afterwards
  built from. And the **Diaglott**, carrying the John 1:1 divergence and the
  Watch Tower Society's acquisition of the plates in 1902 in the same terms the
  About page uses. No sitemap work needed: `SitemapController` generates
  `/sitemap.xml` from `EditionInfo.PAGES`, so a new entry is routable and listed
  at once.

- **Two ingest-QA tools**, both prompted by defects this import surfaced that a
  contiguity check cannot see — five chapter-end verse merges and two
  source-renumbered omissions. `scripts/bibles/compare_chapter_lengths.py` diffs
  per-chapter verse counts against a reference edition and should be run for
  every future ingest; `scripts/bibles/show_verses.py` prints a range from
  several editions side by side.

### Fixed
- **The served API docs were shipping incomplete.** The
  `javadoc-to-served-resources` goal exited 1 on an `<h2>` used inside a *method*
  comment in `SourceCatalog`, where javadoc's implicit preceding heading is
  `<h3>`; the eight other `<h2>` uses in the tree are class-level and legal.
  Neither `mvn compile` nor `mvn test` sees this, because javadoc only runs
  under `-Pproduction` — the same gap that let a stale `@param` ship green on
  0.6.0. Caught by running the production build before tagging.

- **The Finnish footer no longer leaves *public domain* bare.** It read
  *"Pyhät tekstit ovat public domain tai lisensoituja"*, an uninflected English
  noun phrase in the predicative slot beside a properly inflected partitive
  plural; it now uses *vapaasti käytettävissä (public domain)*, the phrasing the
  file had already settled on elsewhere. *tekijänoikeudeton* was considered and
  rejected — a third Finnish term for one concept, heavier in register, and it
  says "has no copyright", which is wrong for texts whose copyright was waived
  rather than absent.

## [0.7.1] — 2026-08-22

### Fixed
- **FB1776 now says what it actually is.** Both Finnish philologists who have
  read the site asked which 1776 this was before they asked anything else, and
  the answer is that it is not the 1776. `@source` on the edition is a
  SourceForge project; the decisive test is the letter **w**, which old Finnish
  orthography uses for *v*: FB1642 has it in 26,862 verses and AGR1548 in 7,612,
  while FB1776 has it in **1 of 31,102**. The pages now carry a "Text used here"
  row — the row AGR1548 and FB1642 always had and this one conspicuously did not
  — naming it a modernised text of unrecorded editorial history, and a closing
  paragraph that gives the count, says plainly that 1776 modernised 1642 and
  this text was modernised again afterwards, and points to the National Library's
  page images of the real thing. All 13 languages. Raised independently by
  **Tanja Toropainen** (Turun yliopisto) and **Maria Lehtonen** (Kotus).

### Added
- **1685 and 1758 were not spelling reforms, and the chain now says so.** All 13
  FB1776 pages named only "the Florinus revision of 1683–85" as the step between
  1642 and 1776, which read as an orthographic staging post. The "Preceded by"
  row now names both intervening editions — 1685 (Florinus) and 1758 (Lizelius)
  — and the prose records that Henrik Florinus, provost of Paimio, knew Hebrew
  and Greek and *"korjasi Raamatusta niin kieltä kuin asiasisältöä"*: he moved
  the wording further than the orthography. That is the opposite of what the page
  implied. From Lehtonen, who supplied facsimiles of both editions; the claim
  that the intervening editions translated from the original languages is
  attributed rather than asserted, since VVKS confirms it of Florinus but is
  silent on Lizelius.

- **Agricola was not the first Finnish written, only the first printed.** All 13
  AGR1548 pages now name the four manuscripts that carry Finnish Bible passages
  — Codex Westh, Uppsala codex B 28, the Kangasala missal, the Uppsala fragment
  — and Pirinen's 1988 demonstration, from their Swedish sources, that parts of
  them predate anything Agricola printed, perhaps written in the 1530s. The same
  pages now note that Swedish scripture had been in print since the Swedish New
  Testament of **1526**, so a Swedish rendering was at hand from the first — the
  page previously named only Vasa's Bible of 1541. Both from Lehtonen.
- **The Sorolainen committee joins the 1642 story.** All 13 FB1642 pages record
  the translation committee appointed in **1602**, probably under Ericus Erici
  Sorolainen, Bishop of Turku, which produced drafts that were never assembled
  into a Bible and are largely lost, though the work is thought to have told on
  the 1642 translation. From Lehtonen; verified against VVKS, whose own hedges
  (*todennäköisesti*, *ilmeisesti*) are carried over rather than flattened.

- **Type a chapter number instead of clicking through.** The chapter label
  between ‹ and › is now the jump box: click it, type 23, press Enter. Asked for
  by **Maria Lehtonen** (päätoimittaja, Vanhan kirjasuomen sanakirja, Kotus),
  who could only reach the site on a phone, where stepping arrow by arrow
  through a long book is the alternative and the verse-search box at the top
  does not announce what it is for. The typed number is checked against
  `chapterNumbersForBook`, so typing 1 into Agricola's Exodus says the edition
  does not print that chapter rather than doing nothing — the same failure the
  book dropdown had before 0.7.0. It stays a label at rest and swaps to a field
  on click, because a text box sitting between two arrows looks like a form.

- **A line of thanks on the pages an outside reader improved.** A quiet italic
  line under the facts strip, in the page's own language, on the 41 pages that
  have been corrected from outside — AGR1548, FB1642 and FB1776 in all thirteen
  languages, KR3338 in two. It is a THANKS and not a credential: no titles, no
  institutions, no "reviewed by". They sent corrections, not endorsement. The
  wording is generic until Toropainen and Lehtonen have each been asked whether
  they would rather be named; the field takes the finished sentence, so agreeing
  is a one-line change per page and declining costs nothing.

- **The lineage ladder now runs both ways.** A column could open the texts its
  edition stands on, beneath each verse; it can now also open the texts that
  stand on IT, above. Reading Agricola, the newer Finnish Bibles appear over him
  in the order they were made — so the column reads down the page as time runs
  forward, with the chosen edition keeping its place in the middle.

  **One signed axis, the same two chevrons** (Christa's design): `rungDepth`
  runs from −descendants to +ancestors, ▾ increments and ▴ decrements. So ▴
  closes the open ancestors one at a time and then, once they are all shut,
  carries on in the same direction into the newer translations. No third and
  fourth button in a header that already holds eleven controls, and nothing to
  learn — the gesture means "move up the ladder", not "operate a widget".

  **The original-language floor is deliberately NOT inverted.** Walking down,
  every Bible is also shown the WLC and the TR as unattested *witnesses*, marked
  as such, because every translation ultimately stands on the Hebrew and the
  Greek. Mirrored, that would make the WLC the ancestor of nearly the whole
  corpus and turn an honest hedge into a false claim, so descendants follow
  recorded `@basedOn` only. Every rung on that side is therefore attested, and
  the marked rendering never appears there.

  Fan-out was the other risk and the data settles it: inverting the curated map
  gives TR four children, LUT1545 three, WLC three, and one or none for
  everything else — the full descendant walk from TR is 11 rows across four
  generations, the same order as the ancestor side.

  **Known limitation:** the link grammar's `companion=N` is `>= 1`, so a
  descendant depth has no representation in a shareable URL. It is dropped
  rather than encoded as its opposite — a link that opened the wrong half of the
  ladder would be worse than one that opens none of it. Widening the grammar is
  a separate decision.

---

## [0.7.0] — 2026-08-20

> Released as 0.7.0, not 0.6.8. `v0.6.8` had already been tagged at a
> `-SNAPSHOT` commit earlier the same day and was built and deployed from there;
> GitHub's tag protection refuses to move a tag once pushed, so the number was
> retired rather than rewritten. `v0.6.8` remains in the history, pointing at
> the FB1642 fix with a snapshot version in its poms. The minor bump also
> reflects the size of 0.6.7 and this release together — muted voices, Agricola's
> 685 liturgical verses, and downloads that are authentic copies.

### Fixed
- **Only a release version can be published as `:latest`.** Prod pulls
  `app:latest`, so whatever CI tags `:latest` is effectively deployed — and
  between releases the poms carry `-SNAPSHOT`, which meant a routine
  `--ref main` run would publish in-development code to the public site under a
  version number that identifies nothing. The workflow now reads the pom version
  and refuses the build unless it is exactly MAJOR.MINOR.PATCH. An allow-list
  rather than a block on `-SNAPSHOT`, because a block-list only stops the
  spellings you thought of — a pom typo'd `0.7.1-SNAPSOT` is not a snapshot by
  that test, and would have been published as `:latest` and deployed. Prod images
  are built from the tag (`--ref v0.7.0`). A deliberate throwaway image is still
  possible via the new `allow_snapshot` input, which publishes the version tag
  ONLY — never `:latest` — and skips the deploy step, so prod cannot pull it
  even by accident. Written down as policy in the versioning notes below and in
  COMMANDS §6, because a rule that lives only in a habit is not a rule.

- **FB1642 no longer claims a step that moved to Agricola.** The facts strip's
  "In this corpus" row read "the third rung of the Finnish chain, and the point
  where it crosses into German" — true until AGR1548 was inserted below it in
  0.6.5, after which the crossing is AGR1548 → LUT1545 and Agricola's own
  "Preceded by" row says so. Two pages were claiming the same step. All 13
  variants now carry the chain, as their AGR1548 and FB1776 siblings already did.
  The prose had been corrected in 0.6.5; only the facts row was missed.
- **Agricola's Exodus is 15, 19, 20 and 32** — a chapter number guessed from a
  count rather than read from the data, corrected in the 0.6.7 notes and in the
  `ColState` javadoc.

---

## [0.6.7] — 2026-08-20

### Added
- **Agricola gains 685 verses — and Genesis.** Tanja Toropainen pointed out that
  *Mikael Agricolan kieli* (SKS 1988) lists Bible passages Agricola rendered
  outside his scripture volumes; the material turned out to be sitting in the
  saved VKS pages already. The converter now GAP-FILLS from his Rukouskirja
  (1544), Käsikirja and Messu (1549) and Abc-kiria under two rules that keep it
  honest: a liturgical reading is used **only** where the scripture volumes have
  no verse at that address, so a translation is never displaced by its
  liturgical use; and **only** from a run of three or more consecutive verses,
  since continuous scripture comes in runs while a verse quoted inside a prayer
  stands alone. That admitted 685 verses in 58 runs and rejected 56 isolated
  quotations. AGR1548 is now **13,616 verses across 71 books** (was 12,931/53),
  including the chapters printed as "Genesist mutomat Lughut" — Genesis 1–4, 22,
  28 and 32 — plus 2 Samuel 22, Leviticus 26, Nehemiah 9, Song of Songs 2 and a
  good deal of the deuterocanon. Every borrowed verse is listed with its source
  work in `agricola_flat-gapfill.json`.

- **Readers can mute a voice.** Any commenter — an imported channel or another
  reader — can be silenced from the card it speaks on, and the mute holds across
  the inline verse bubbles and the comments panel alike, so the voice stops being
  encountered rather than merely filtered out of a list. Preferences shows the
  whole list at once and is where a mute is taken back off it. Stored per account
  as a newline-separated list of display strings (V17) rather than a join table:
  a channel is not a row anywhere, so a renamed one should simply stop matching
  instead of dangling a foreign key, and newline rather than comma because
  channel names contain commas and apostrophes ("DAWAH BRO'S PODCAST") but never
  a line break. Two invariants live in code rather than in the schema — a
  reader's own comments are never muted, and an explicit `?comments=<channel>`
  deep link overrides the mute for that visit, so a channel's own outreach link
  never opens an empty reader.

### Changed
- **Downloads are now authentic copies.** `/download/{id}` strips three
  attributes from every document it serves: `@globalCanonicalSeq`,
  `@globalChronologicalSeq` and `@globalTanakhSeq`. Those are dense per-edition
  counters this site stamps onto each verse after ingestion (scripts/bibles/04–06)
  so the reader can open a verse window, keep two columns in step, and offer the
  chronological and Tanakh reading orders. No editor, translator or printer put
  them there, and their values encode our ordering decisions rather than anything
  about the text — so shipping them handed people a Lutherbibel with our numbering
  baked in and no way to tell it was ours. Whoever downloads a text now gets the
  text; a reading order is theirs to choose. Everything else stays, `@basedOn`
  lineage and source metadata included, because those are claims about the edition
  rather than about our plumbing. The strip is an XQuery `copy … modify delete
  node … return` against the attribute nodes, so the stored corpus is untouched
  and nothing inside verse text that merely looks like an attribute can be caught
  by it.

### Fixed
- **The Agricola pages no longer say Genesis is absent.** All 13 variants: the
  second paragraph is rewritten to explain the liturgical supplement and its two
  rules, name the Genesis chapters, and state plainly which books remain missing
  entirely (Judges, Ruth, 1 Chronicles, Esther). The "Contains" row of the facts
  strip follows. The old claim — that the book list "simply starts at
  2. Mooseksen kirja, because that is where Agricola's printing began" — was
  true when written and is now false.
- **Ezekiel 18:1 had a chapter argument glued to its front** since the original
  import ("Lue Ezech . xvj . Cap . Jalon Wertauxen Sanan…"). It now reads "Ja se
  HERRAN sana tapactui minulle / ia sanoi ." The bold-as-separator rule written
  for the gap-fill caught it; it was the only one of the 12,931 existing verses
  that changed, and `--no-gapfill` reproduces the previous file byte-for-byte.
- **Choosing a book did nothing for 25 of Agricola's 71 books.** The book
  dropdown opened every book at chapter 1 and stepped through chapters by
  counting to `count(rt:chapter)`. Both assume a complete Bible. Agricola printed
  selections: his Exodus is chapters 15, 19, 20 and 32, so chapter 1 resolved to
  no verse, `seqForBookChapter` returned -1, and the listener returned in silence
  — pick Exodus, nothing happens, no error. Reported by Christa, who found that
  going down the list from Genesis the first book that responded was **Nehemiah**;
  that is exactly the first book after Genesis that has a chapter 1. Stepping was
  broken by the same assumption from the other end — chapter 15 tested as past the
  end of a four-chapter book, so *next* leapt to the following book and *previous*
  asked for a chapter number that was really a count. The book list now carries
  each book's real chapter numbers, a book opens where it starts, and prev/next
  walk the chapters that exist. `hasBookCode` replaces a "does chapter 1 have
  verses?" test that made lineage rungs step over books they do have.

- **Agricola gains its chronological and Tanakh reading orders.** AGR1548 had
  `@globalCanonicalSeq` on all 13,616 verses but neither of the other two — steps
  05 and 06 were never run after the re-import, so both alternate orders fell back
  to canonical. Now stamped: 13,405 verses chronological, 13,370 Tanakh. What
  stays unstamped is honest and falls back to canonical by design — the
  deuterocanon, which the chronological plan does not cover, and **Habakkuk 4**,
  which is not an import error: Agricola's Habakkuk runs to four chapters, modern
  chapter 2 being split after verse 4 (ch.2 = vv.1–4, ch.3 = vv.5–20) so that the
  prayer lands as ch.4. The 1642 Biblia divides it identically, and the verse
  numbering stays modern throughout, so nothing is lost or doubled.

- **NBLA had no canonical sequence at all** — 31,090 verses, every one unstamped,
  while its chronological and Tanakh stamps were both present. Canonical is the
  default order, so every verse collapsed to the flat `10000000` in `seqLet` and
  the edition opened wherever the tie-break landed: the GNV-opens-at-1-Peter bug,
  live, on an edition nobody had thought to re-check. Found by counting all three
  attributes across all 36 bibles while chasing the Agricola question. Now
  stamped 1..31090.

- **The chronological book list no longer scrambles unstamped editions.** In
  chronological mode the sidebar ordered books by `@globalChronologicalSeq` with
  no fallback, so an edition whose verses carry none — `xs:integer(())` is the
  empty sequence, and every book ties — was listed in whatever order the tie-break
  surfaced. It now falls back to `@globalCanonicalSeq`, as the chapter-chunk and
  streaming paths already did and as the Tanakh branch beside it already did. The
  stampers resolve book names through an English and Spanish map only, so this is
  the normal case for the Finnish editions, AGR1548 among them.

- **Round-2 review corrections** (Toropainen, 2026-08-15). All 13 FB1642 pages
  now date Agricola's Old Testament pieces to the 1550s. All 13 FB1776 pages
  name **Anders (Antti) Lizelius** as the reviser, and his earlier Bible of
  1758. Finnish-only: a missing comma on fi/FB1776, and *työskenteli* → *työsti*
  on fi/KR3338.

---

## [0.6.6] — 2026-08-13

### Fixed
- **Agricola's page corrected by an Agricola scholar.** Tanja Toropainen
  (Turun yliopisto, co-compiler of *Agricolan sanakirja*) reviewed the AGR1548
  page and sent six comments; three were factual and are now applied to all 13
  language variants, prose and facts strip alike:
  - **The Rukouskirja of 1544 joins the story.** The page jumped from the
    ABC-kirja straight to the New Testament; the prayer book sat between them,
    was substantial, and already carried psalm translations — so Agricola was
    rendering psalms seven years before the 1551 Psalttari.
  - **Erasmus's Latin, not only his Greek.** The *Novum Instrumentum* printed
    Erasmus's own Latin beside the Greek and Agricola worked from both. The
    lineage stamp is unchanged — TR remains the Greek witness, VUL the Latin
    one, and Erasmus's Latin is not a corpus text.
  - **Kustaa Vaasan Raamattu 1541** — the complete Swedish Bible, not "the
    Swedish New Testament" as the page had it. This also brings AGR1548 into
    line with the FB1642 pages, which already named Vasa's Bible correctly.
  Two further fixes are Finnish-only, being points of Finnish usage: the
  original title is no longer inflected (*Uuden testamentin (Se Wsi
  Testamenti)*), and *häneltä* is now *Agricolalta*. Her one compliment —
  that the page credits Agricola's Turku circle rather than casting him as a
  lone worker — is left exactly as it stood, in all thirteen languages.

---

## [0.6.5] — 2026-08-10

### Added
- **AGR1548 edition pages in all 13 UI languages** — the all-13 rule honoured
  on day one. The pages tell the story the corpus now shows: the first printed
  Finnish, the honest Genesis gap, and the triangulated parents. The About-grid
  info icon appears on the Agricola card in every language, and the generated
  sitemap gains the 13 URLs automatically.

### Fixed
- **The neighbours now tell the truth about Agricola.** All 13 FB1642 pages:
  "the chain here records only the Luther" corrected (it records Agricola's
  Finnish beside him), the "Preceded by" fact now links to [[AGR1548]], and the
  closing paragraph — which claimed FB1642 → LUT1545 was the corpus's only
  vernacular-to-vernacular step — rewritten, since that distinction moved one
  rung down to Agricola. KR3338 (en, fi) chain walk-down updated; every
  "FB1642 → LUT1545" chain string across the pages now reads
  "FB1642 → AGR1548 → LUT1545" (15 sites).

---

## [0.6.4] — 2026-08-10

### Added
- **Agricola in the corpus — the oldest printed Finnish there is.** Mikael
  Agricola's translations from the Kotus VKS corpus: the complete Se Wsi
  Testamenti (1548), the Dauidin Psaltari (1551, all 150 psalms), the Weisut
  ja Ennustoxet selections and Ne Prophetat (1551–52) — 12,931 verses across
  53 books, imported as `bible-fi-1548` / AGR1548. No Genesis, because he
  never translated it: coverage gaps are the historical record, per the
  2026-08-05 decision, so the book picker honestly starts at 2. Mooseksen
  kirja. New converter `02_convert_vks_agricola.py` handles the A-volume
  marker scheme, bold-set chapter arguments (except Ps 72:20, the one all-bold
  verse), the title-page rhyme, and Agricola's chapter divisions drifting from
  modern versification.
- **The Finnish lineage ladder is now SIX rungs**: KR3338 ← FB1776 ← FB1642 ←
  AGR1548 ← LUT1545 ← {TR, WLC}. FB1642 gained Agricola as its main-line
  parent (the 1642 committee revised his Finnish), and AGR1548 records the
  triangulation his prefaces describe: Luther's German, Erasmus' Greek and
  the Vulgate. About page: AGR1548 card added and the lineage-chains display
  now shows the full Finnish chain.

---

## [0.6.3] — 2026-08-09

### Added
- **Biblia 1642 and Luther 1545 in the corpus.** The first complete Finnish
  Bible (Kotus VKS corpus, 35,545 verses incl. 12 deuterocanonical books,
  authentic 1642 orthography and virgule punctuation) and the 1545 "Ausgabe
  letzter Hand" Luther (gratis-bible OSIS, modernised spelling, 31,170 verses).
  The Finnish lineage ladder now runs five rungs:
  KR3338 ← FB1776 ← FB1642 ← LUT1545 ← {TR, WLC} — and the German ladder gained
  LUT1912 ← LUT1545. New generic OSIS→flat converter
  (`02_convert_osis_flat.py`) and VKS converter (`02_convert_vks_biblia1642.py`).
- **Translator notes as comments — the LUT1912 footnotes.** The OSIS converter's
  `--notes` flag writes the `<note>` subtrees it strips out of scripture to a
  ledger (`transcripts/notes-lut1912.json`, 85 notes, deterministic `cmt_` ids
  from `mint_note_id`); the new `NotesSeeder` seeds them as comments owned by a
  locked "Lutherbibel 1912" system account, through the same V14 merge as
  arguments. V16 adds `comments.seed_ledger` so each seeder's merge and orphan
  sweep touch only its own ledger's rows — without it the two seeders would
  delete each other's comments on every boot. Notes are edition-BOUND on the
  read side: a 1912 gloss renders only under a LUT1912 column, while user
  comments and channel arguments keep their V5 edition-independence.
- **Edition info pages, written.** WLC in all 13 UI languages; FB1776, FB1642
  and LUT1545 in all 13 from day one (the all-13 rule); KR3338 in Finnish. The
  About-grid info icon now links to the current UI language's page when it
  exists, falling back to English (`EditionInfo.slugFor`).
- **`/admin/accessors`** — master-detail admin over users and groups: invites
  via claim-by-reset link, the role ladder, group CRUD with label and
  description (V15; `AccessorAdminService`).
- **`sitemap.xml` is generated** (`SitemapController` + test) from
  `LandingPage.PAGES` + `EditionInfo.PAGES` — every page family added since the
  static file was written had been silently missing from it; the static file is
  retired.
- **Edition info pages are per-language.** `/edition/WLC` stays English with no
  language segment (so published URLs need no redirects) and a translation lives
  at `/edition/fi/WLC`. `EditionInfo` gained `lang` and `slug`, `PAGES` is keyed
  by the slug — so `forPathInfo` is unchanged, because the path remainder IS the
  key — and `variantsOf(abbr)` groups an edition's languages. `LandingSeoListener`
  builds the canonical from the slug and emits an hreflang cluster with
  `x-default`, but only where an edition exists in more than one language: a lone
  self-referencing alternate says nothing, and non-reciprocal hreflang is worse
  than none. Settled before the pages exist, because moving thirty URLs later
  means redirects and re-indexing.
- **`SiteHeader`** — the wordmark, version pill, environment chip and language
  selector, shared by `LandingPageView` and `EditionInfoView`. Four views had
  grown their own nav bar and drifted: the landing and edition pages carried
  neither the version pill (contradicting `BuildInfo`'s own contract, "the build
  identity every page shows") nor a language selector, which would have been
  absurd the moment a translated page existed. `ReaderView` keeps its own
  toolbar — it is not a content page.
- `EditionInfoPathTest` — path resolution, trailing slash and query handling,
  every map key reachable at its own slug, and `LandingPage`/`EditionInfo`
  claiming disjoint paths (the `/read/hi/` hole, pinned).
- `docs/printer-send-2026-08-04.md` — the five enquiries written out per
  recipient with per-time-zone send times.

### Fixed
- **About roster corrections** — FB1642 and LUT1545 cards added; BSB renamed to
  its actual "Berean Standard Bible"; licence chips corrected (BES CC BY 4.0,
  PDDPT and VBL CC BY-SA 4.0).
- **`/edition/:abbr` ignored `?lang=` entirely.** `LocaleInitListener` honours
  the parameter app-wide, but `EditionInfoView` never called `getTranslation` —
  every string was an English literal, so even the navigation stayed English.
  Now bundle keys (`edition.allTexts`, `edition.openReader`).
- **`/edition/fi/WLC` would have 404'd** whatever the map said: a plain
  `HasUrlParameter<String>` matches one segment. Now `@WildcardParameter`.

### Notes
- `COMMANDS.md` gained the third false-failure trap: `-Dtest=` from the repo
  root needs `-Dsurefire.failIfNoSpecifiedTests=false`, because the reactor also
  builds `ingestion` and a filter matching nothing there fails the build after
  `app`'s tests have passed.
- Poms bumped to `0.6.3-SNAPSHOT`. The post-release bump was missed after v0.6.1
  AND again after v0.6.2 — twice in one day, so it belongs in the release
  checklist rather than in anyone's memory.

---

## [0.6.2] — 2026-07-31

### Added
- **`cN.hl` — highlight passages in other books.** A reader link could already
  flash a range (`c1.ref=ISA.52.13-53.12`), but a `ref` carries one book code,
  so it could not say "open at Deuteronomy 34 and also light up Psalms 90 and
  91". `hl` is a separate comma-separated list of references, painted with the
  same flash and never scrolled to, so the anchor still decides where the column
  lands. It exists for the reordered editions: the passage worth pointing at is
  the one that MOVED, which is by definition in a different book from the one
  the link opens at — and widening `ref` into a cross-book range would have been
  forced to paint the anchor as well, which is the part that did not move.
  Capped at 12 spans; unparseable entries are dropped rather than fatal.
- **`/edition/:abbr` bibliographic info pages** (`EditionInfo`,
  `EditionInfoView`) — "who translated this, when, where, from what", reached
  from an ℹ️ on that edition's About card, shown only where an entry exists.
  A plain data map like `LandingPage`, and kept in its own route namespace so
  the two never tangle: landing pages are built to rank for a language-level
  query, these are interstitials for someone already browsing. First entries:
  **WLC** and **TR**. Filling the rest is a recurring one-at-a-time task,
  scheduled weekdays 09:00.
- **`scripts/build_edition.py`** — pours a whole edition, in any stamped
  ordering, into a printer's own template: InDesign Tagged Text, an HTML shell,
  or a .docx with their styles. IDML is refused by design (generating one means
  authoring their document rather than filling it). `--self-test` exercises
  every writer without BaseX or a template, so a later failure is provably the
  corpus or their file. Docs: `docs/printer-templates.md`.
- **`docs/printer-outreach.md`** — printer targets, both enquiry emails, and a
  send log.

### Fixed
- **`EditionInfo` was package-private** while both SEO listeners import it from
  other packages, so the tree did not compile. Written but never built — the
  third time this project has had Java that no build had seen.
- **`docs/link-format.md` was stale**: `cK.order` did not list `tanakh`, and the
  range section did not say a range needs a start verse — so `DEU.33-34` reads
  as "open Deuteronomy 33", not as a range. Both now documented, along with the
  constraint that highlighting needs a numbered mode, since the `v-CODE-CH-VS`
  span ids only exist when verse numbers are shown.
- **Printer's sample layout** (`scripts/build_print_sample.py`): two-column
  setting restored (`column-fill: auto` collapsed it to one), the credit note
  moved above the columns (a note after a fragmented multicol is always pushed
  to a fresh sheet), and chapter headings bound into the verse paragraph as a
  full-width inline-block, because Chrome ignores `break-after: avoid` inside
  multicol.
- **Cover claim withdrawn.** "Three Bibles you cannot buy" was false: chronological
  Bibles are a retail category and reader's editions without verse numbers are a
  mainstream line. Now "set to order", naming the competition and claiming only
  what is actually ours — the combination and the licence position.

### Notes
- `COMMANDS.md` gained a Tests section: `-Djacoco.skip=true` is required
  alongside `-Dtest=`, since the coverage gate measures the whole project and a
  filtered run always trips it; and `mvn compile` does not prove a production
  build.
- The post-release bump after v0.6.1 was skipped, so this work had been
  accruing against an already-tagged version number. Cut as 0.6.2 rather than
  moving the v0.6.1 tag, which is already pushed.

---

## [0.6.1] — 2026-07-29

### Added
- **Luther Bibel 1912** (German, public domain), 31,102 verses, with its About
  card and a `YEARS` entry. It had been configured in `bible-sources.yml` and
  sitting in the coming-soon badges since before the badges were written, never
  ingested. No `LINEAGE` entry: Luther worked from Erasmus's Greek and the
  Hebrew, neither present as his attested source, so the original-language floor
  is the honest ladder — the same shape as the NIV and NASB.
  First entry completed from `docs/bible-queue.tsv`, and the cheapest of the
  Tier 2 wins: Luther stands behind the German line and, through Gustav Vasa and
  Agricola, the Nordic ones, so it unlocks four future chains rather than adding
  one card.

### Fixed
- **`docs/bible-queue.tsv` rows were a column short.** Fourteen of eighteen
  omitted the `source` field, so `parents` slid into `source` and the notes slid
  into `parents`. Harmless while every affected row was `manual` and skipped, but
  the first one promoted to `ebible` would have finished by asking for a
  `LINEAGE` entry of "TIER 1. The KJV translators' instructed base text…".

### Notes
- The ingester builds document ids as `bible-<abbreviation>-<year>` and ignores
  the `id:` field in `bible-sources.yml` entirely. LUT1912 is the only edition
  whose abbreviation already contains its year, so it landed as
  `bible-lut1912-1912`. Cosmetic, and left alone: renaming means an XQuery update
  against the corpus or 1,190 more API requests, and nothing depends on the id —
  cards, source tokens and `/download` all key on the abbreviation.
- `stamp_chronological.py` reports 91 more verses stamped than an edition holds,
  on every edition. Confirmed benign: the plan interleaves parallel accounts
  (Chronicles beside Samuel and Kings, the Gospels against each other), 91 verses
  are covered twice, and the second position wins. Verified on LUT1912 —
  31,102 verses, 31,102 distinct sequences, highest sequence 31,193. The gaps do
  not affect ordering.

---

## [0.6.0] — 2026-07-29

### Added
- **Translation lineage has its own section on the About page.** The rungs were
  the site's most distinctive feature described in its least prominent
  typography — one 12px caption. The section now covers why translations are not
  independent witnesses, what the controls do, the year chips, the recorded
  chains as a monospace block, and the two things the caption omitted: that rungs
  render only in Verses and Titles modes (the likeliest way to conclude the
  feature is broken), and which editions actually have an ancestry.
- **NASB 2020** (API.Bible licensed slot 2), 31,073 verses, with its About card
  and a `YEARS` entry so its rung chip reads properly. No `LINEAGE` entry: like
  the NIV it works from critical editions not in this corpus, so the
  original-language floor is the honest ladder.
- **Download any public-domain edition as the corpus XML.** `GET /download` lists
  what is available; `GET /download/{id-or-abbreviation}` returns the document
  exactly as stored — books, chapters, verses and all three reading-order
  sequences, against `religious-text.xsd`. Not an export format and not a
  conversion: someone who wants the whole World English Bible as structured XML
  should not have to scrape it out of a web UI. Each public-domain card carries
  a `⤓ XML` chip; the About page explains it in plain language.
- **Qur'an — Yusuf Ali** now has a card. It was ingested and uncarded.
- **A ladder-first corpus expansion plan** (`docs/bible-expansion-plan.md`), a
  machine-readable worklist (`docs/bible-queue.tsv`) and a daily ingest job.
  The principle: the next text to add is the one that puts a rung under the most
  editions we already have.

### Fixed
- **The download gate refuses jurisdictionally qualified public domain.** Yusuf
  Ali is recorded as "Public domain in EU/life+70 & Pakistan …; US URAA copyright
  to 2033" — a prefix match on "public domain" would have served worldwide a text
  still in copyright in the United States. The endpoint cannot know where the
  requester is, so it now accepts unqualified public domain, or public domain
  followed by a parenthetical attribution, and refuses anything qualified by
  jurisdiction. Licensed texts could never be served; this closes the harder case.
- **The Sources table no longer names translations the corpus does not hold.** It
  read "NIV, NASB, NBLA (licensed)" when only the NIV had ever been ingested.
  Replaced the enumeration with a pointer to the per-card licence label, so it
  cannot drift again.
- **The card download chip stays inside its card.** It was positioned against a
  wrapper that stretched to the grid cell while the card sized to its content, so
  it drifted into the gutter on any card shorter or narrower than its column.

---

## [0.5.0] — 2026-07-28

### Fixed
- **Canonical URLs are self-referencing** — `SocialPreviewInitListener` emitted one
  hardcoded `<link rel="canonical" href="https://common-root.org">` on *every*
  route, so `/reader` — listed in `sitemap.xml` at priority 0.9 — declared itself a
  duplicate of the homepage. Google reported it under "Alternate page with proper
  canonical tag" and never indexed it: the sitemap asked for indexing, the canonical
  forbade it, and the canonical wins. The canonical and `og:url` are now built from
  the request path.
- **No more duplicate head tags.** `configurePage` and `SocialPreviewInitListener`
  both wrote a description and a full og:/twitter: set, so every non-landing page
  shipped two conflicting `<meta name="description">` tags (Google picks one at
  random) and a duplicate og: block. The app shell now sets only `<title>`; the
  listener owns the rest. Vaadin's `AppShellSettings.addMetaTag` can only write
  `name="og:..."`, which OpenGraph parsers ignore — those tags were dead weight
  that existed only to collide with the correct `property="og:..."` ones.
- **Auth and account routes are `noindex`** (`/login`, `/register`, `/forgot`,
  `/reset`, `/verify`, `/profile`, `/preferences`, `/admin/**`) instead of being
  canonicalised to the homepage, which was a *wrong* canonical rather than merely a
  redundant one. `/reset` and `/verify` carry single-use tokens that have no
  business in a search index.
- **The two SEO listeners can no longer clobber each other.** Both are unordered
  `VaadinServiceInitListener` beans and Vaadin's Spring integration collects them
  with `getBeansOfType(..)`, which does not honour `@Order` — so the landing pages
  kept their own canonicals purely by component-scan luck, the same failure mode
  found on 2026-07-26. They now have disjoint path domains resolved by one shared
  method (`LandingPage.forPathInfo`), so order is irrelevant. That also closed a
  hole where `/read/hi/` (trailing slash) was claimed by neither listener and got
  no canonical or preview tags at all.

### Added
- **Open Passages recognises Qur'an references** — a generic marker word
  ("Q 19:21", "Sura 2:255", "Surah 19:21") means "the numbers that follow are
  surah:ayah", so a Qur'an reference typed into the box now resolves instead of
  being looked up as a Bible book. Language-independent: the markers are a flag,
  not localized book names. Surah NAMES ("Al-Baqarah 2:255") still need a
  114-entry lexicon and are filed as a follow-up.
- **Landing pages are readable without JavaScript** — Vaadin Flow serves an app
  shell, so until now a `/read/:code` page reached any crawler that does not
  execute JS as a title and a meta description over an empty body. The single
  `Baiduspider-render/2.0` visit in the access log (2026-06-25) aborted part-way
  through fetching the Flow import bundle, so it almost certainly never rendered
  anything. Each landing page's heading, prose, script sample and reader link now
  ship in a `<noscript>` block in the served HTML.
- **`/read/zh` — Chinese Union Version landing page.** 和合本 (Simplified),
  written in Chinese, linking into the reader with `&lang=zh` so a Chinese-speaking
  visitor does not land in an English interface. Added to `sitemap.xml`.
- **Translation lineage rungs** — Bible columns can open, one rung per click,
  the translations the edition stands on beneath each verse (Christa's ladder
  idea via the Qur'an-companion mechanism): curated `@basedOn` chains
  (`patch_lineage.py`; WEB→ASV→RV→KJV→GNV→TR/WLC, DRA→VUL, KR3338→FB1776),
  an original-language floor (≈-marked WLC/TR witness rungs for every Bible,
  incl. chainless ones like NIV), content-aware stepping (silent rungs skipped
  per current book), per-verse pruning, cross-language ref-axis alignment, and
  `cK.companion=N` in links (legacy `1`/`true` unchanged). New
  `versesByCodeChapter` query; `SourceCatalog.Rung`; year-stamped rung chips
  ("GNV 1599", "≈ WLC 1008" — `@year`, `patch_lineage.py`) + attribution
  marks; tests for generations, floor, diamonds, cycles, link depth.

---

## [0.3.10 – 0.3.11] — 2026-07-24

*(spans two tags: the 0.3.10 ceremony skipped the changelog move, so its
entries accumulated here alongside 0.3.11's)*

### Added
- **Turkish (Türkçe) UI** — Turkish added as a new interface language
  (`LocaleUtil.TR` + `LOCALES`, `LanguageSelect` 🇹🇷). Full
  `translations_tr.properties` (all 277 keys) plus Turkish Bible book names
  and reference abbreviations (`booknames_tr` / `bookabbrev_tr` — modern
  Kutsal Kitap naming, with older Kitab-ı Mukaddes forms as parse alternates).
  About page gains a Turkish language label and a Kitab-ı Mukaddes (1941)
  text card. NOTE: the Turkish Bible text (`bible-tr-1941`) still needs the
  local BaseX ingest — command in CLAUDE_NOTES handover.
- **About-page text cards link into the reader** — every card in the
  "Available Texts" listing is now an anchor opening the reader on that
  source (`/reader?c1.src=<token>`, the source abbreviation lowercased).
  Hadith cards link to the Arabic base with the English companion visible
  (`buk-ar` + `c1.companion=1` — their displayed "BUK" label is not a corpus
  abbreviation). New `about.texts.openInReader` tooltip key (English base
  only) and a hover lift on the cards (`.text-card-link` in styles.css).
- **About-page mode cards and problem examples link into the reader** — each
  display-mode card opens the reader on John 1 in that mode
  (`/reader?c1.ref=JHN.1&c1.mode=<token>`), and each "When Divisions Distort
  the Text" reference chip opens its passage with the WHOLE context span
  highlighted, not one verse (Isaiah 52:13–53:12, Romans 7:21–8:2,
  Philippians 4:10–13, Jeremiah 29:10–14, John 11:32–37). All src-less links.
- **Reader links accept verse ranges** — `cK.ref=ISA.52.13-53.12` (or
  `PHP.4.10-13` within a chapter; `Q.2.255-260` within a surah) opens at the
  start and flashes every verse in the span (`ReaderLink.Ref` end fields +
  `ReaderView.flashRange`). Malformed/backwards ends drop leniently.
- **Src-less reader columns now honour the UI language** — the default
  edition resolves preference → an edition in the UI language → NIV
  (`ReaderView.defaultBibleToken` + `bibleTokenForLanguage`; curated picks
  for en/es/fi/he, catalogue scan by `@lang` otherwise). A Finnish visitor's
  About-page links open Kirkkoraamattu, not NIV.

### Fixed
- **Overview PDF link falls back to English** — the About page built the
  overview-PDF href straight from the UI locale with no existence check, so
  locales with no bundled overview doc (Hebrew, Hindi, and now Turkish) 404'd.
  It now serves the localized PDF only when it is actually on the classpath,
  otherwise the English overview.
- **Edits survive restarts** (V14) — the startup reseed used to delete and
  rebuild every channel comment from the ledger, silently wiping any
  correction a claimed channel had made. Reseeding is now an edit-aware merge:
  human-edited rows are preserved verbatim (their edit outranks the ledger,
  including future re-extractions), un-edited rows update in place (custom
  ACLs and permalinks survive), deliberate deletions leave tombstones and stay
  dead, and edited rows dropped from the ledger are kept.
- **Sign-in returns to the reader reliably** — three separate holes: the
  post-login forward consumed its stashed link before checking authentication
  (burning it if About rendered once unauthenticated); an empty reader with no
  configured column built no link at all, so signing in from it landed on
  About; and an open-but-unfiltered comments panel was absent from the link
  grammar, so it was lost on return. The stash is now consumed only when
  forwarding, a bare reader stashes `/reader`, and `?comments=*` carries "panel
  open, no commenter chosen" — which also makes copy-link round-trip it.
- **Sign-out keeps you reading** — signing out inside the reader returned to
  the landing page, discarding the columns, even though reading needs no
  account. Logout now lands back on the reader (as a guest) when that's where
  it was triggered, via the `Referer` header — accepted only when same-origin
  and pointing into `/reader`, so it can't be turned into an open redirect.
- **Opening the comments panel is instant** — the unfiltered view renders the
  first 50 cards with a "pick a commenter" note instead of all ~3.6k; every
  filtered view remains complete. (The commenter box filters as you type.)

---

## [0.3.9] — 2026-07-19

### Fixed
- **Saving a comment no longer freezes the panel** — the post-save rebuild
  used to re-render every comment unfiltered (~3.6k cards + a full permission
  evaluation) and dropped the channel selection. The rebuild now carries the
  filter through: only the selected channel's cards re-render and the
  selection survives. Opening the panel for a channel also renders filtered
  from the start.

---

## [0.3.8] — 2026-07-18

### Fixed
- **Claim-by-reset actually admits you** — completing a password reset now
  marks the account verified (a reset proves control of the mailbox). Channel
  accounts are seeded unverified and receive no verification mail, so before
  this a claiming channel set a password and was then refused at login as
  unverified. Found by walking the outreach claim journey before sending.

---

## [0.3.7] — 2026-07-17

The comment-editor release: one dialog for composing and editing comments —
private-first, passage-aware, and gated by the access model — plus quality of
life across sign-in, headers, and the build stamp.

### Added
- **Return to the reader after sign-in** — signing in from the reader now lands
  back in the exact view you left (columns, refs, comments panel, focused
  comment): the live reader link is stashed at Sign-In click and replayed
  after login.
- **Private drafts surface for their author** — your own comments (including
  unpublished drafts) now show under every verse they cite, tagged "Your
  comment" / "Private draft". A private multi-verse draft thus works as a
  personal note spanning passages; nothing is shown to anyone else. Clicking a
  verse number opens the comment editor directly — PRIVATE-FIRST (new comments
  start unpublished; the public checkbox is the deliberate act). Personal
  notes keep their 📝 badges but lose the front-door role.
- **One comment editor, ACL-aware** — composing and editing share a single
  dialog: content on top, the cited passages below as removable chips with a
  free-text add parser ("John 1:1, Rom 9:5") and the external video link.
  Composing anchors on the verse being commented (fixed chip; extra passages
  persist on save). A ✎ on comment cards opens the same dialog for callers
  whose effective level reaches write (channel members on their org's imported
  arguments, owners, admins); delete at level delete with an inline confirm.
  Permissions are bulk-evaluated per rendered list (one group-closure
  computation, org-ACL lookups cached per channel), and the service re-checks
  every save. Public flag and moderation state are untouched by shared edits.
- **Version + environment on every page** — the version pill and env chip are
  now one shared component (`BuildInfo`) shown on all views: reader, About,
  Profile, Preferences, Access control, and the auth pages.

### Fixed
- **Toolbar shows the display name** — the signed-in label in the reader
  toolbar now resolves the user's display name ("Test Admin"), falling back to
  the email prefix only when none is set. Previously it always showed the
  email prefix regardless of the profile setting.

### Changed
- **Roles are not ACL accessors** — privileges are granted to accessors only
  (users, groups, world/signed-in/owner). The pickers no longer offer roles,
  and `accessorKeys` emits no role keys, so a legacy `role` ACE is inert. The
  role ladder acts solely on its own system-wide plane.

---

## [0.3.6] — 2026-07-16

The access-control release: a Documentum-inspired permission model — a
system-wide role ladder co-existing with per-object ACLs — plus the admin
tooling to manage it.

### Added
- **Role ladder** (V11) — cumulative system-wide roles
  `consumer ⊂ contributor ⊂ admin ⊂ superuser`. Consumers keep private drafts;
  contributors publish; admins moderate and grant contributor; the superuser
  grants admin and holds full control of every object.
- **Per-object ACLs** (V11) — named ACLs with accessor entries
  (world/signed-in/owner/role/user/group) on the reduced Documentum ladder
  `none < browse < read < write < delete`. Resolution chain per comment:
  custom ACL → org default → system default; effective access =
  max(role plane, ACL plane). Owner floor is **read** (default delete,
  reducible for retention); nested groups resolve transitively.
- **Comment permissions dialog** — a 🔒 on each comment card opens its
  effective ACL; owner/admin edits copy-on-write a per-comment custom ACL.
  Searchable add-accessor picker excludes already-granted principals.
- **Admin ACL manager** (`/admin/acls`, admins) — master-detail editor for the
  shared/named ACLs (system default + each org's default): change grants,
  rename labels, and create a new ACL attached to an org. Linked from Profile.
- **Deferred org provisioning** — channels get a member group + org default
  ACL only when claimed (dev seeds provision all channels for testing).
- **Dev test logins** (`religioustext.dev.seed-testdata=true`) — one user per
  role, a claimed channel, and a nested sub-team group.
- **Environment badge** — a chip beside the version in the reader toolbar and
  About nav: amber `DEV` off prod, green `PROD` on `-Pproduction` builds.
- **Served API reference** — Javadoc is generated into the jar at package time
  and served at `/docs/api`, linked from the About page and the technical doc.

### Changed
- **`channel-owners` → `channel-members`** — the per-channel group grants
  privileges over the org's content but owns nothing; the machine key, service
  methods, and docs now say so. Groups display as "&lt;Channel&gt; members".
- **Parameter naming convention** — every method/constructor parameter across
  both modules now carries an `a`/`an`/`the` article (record components
  exempt), matching the project's `final`-everywhere style.
- **Argument ledger** — refreshed extraction (5,580 useful arguments) with
  deterministic `cmt_` ids backfilled.

### Fixed
- **Schema-wide id types** (V12, V13) — all `CHAR(40)` id columns from V1/V11
  converted to `VARCHAR(40)` so Hibernate schema validation (`ddl-auto:
  validate`, newly enabled) passes; the whole schema is now uniform.
- **Preferences page** — the three checkboxes align with the fields above
  instead of stair-stepping.

---

## [0.3.5] — 2026-07-09

### Added
- **Per-channel comment ownership** (V10) — each imported channel gets a
  system-owned account that owns its comments; `is_system` flags it and
  claim-by-reset (password reset to the channel's outreach address) is the
  claim path.
- **Prod SMTP wiring** — transactional mail configured for the deployed
  environment.

---

## [0.3.4] — 2026-07-07

The outreach release: every comment is now a stable, shareable destination, and
links land exactly where they point.

### Added
- **Comment permalinks** — every comment carries a stable public id
  (`cmt_…`, minted deterministically in the extraction pipeline; V8). A 🔗
  button on each comment card copies `?comment=cmt_…`, which opens the reader
  with the comments panel filtered to that commenter, the card scrolled into
  view and flash-highlighted — the comment-level twin of a verse link's
  landing. Stale links degrade to the open panel with a notice.
- **Whole-view share links** — the toolbar Copy-link now captures the focused
  comment alongside the open columns, and refs are **verse-precise**
  (`PRO.16.32`, not `PRO.16`) for columns opened from comment refs, search
  hits, or verse deep links. "Open all → Copy link" reproduces the entire
  view: columns, panel, filter, flashed comment.
- **Per-channel comments deep link** — `?comments=<channel>` opens the reader
  with the comments panel pre-filtered to that commenter; the copy-link button
  and live address bar carry the panel state. Built for channel outreach.
- **User preferences** (`/preferences`, signed-in; V9) — default Bible
  edition, display mode, reading order, comments-panel and in-text-marker
  start state, preferred UI language, and "continue where I left off"
  (reopening the reader without a link restores the last position). Defaults
  apply to bare `/reader` and wherever a link leaves settings unspecified;
  comment references open in the preferred edition.
- **Link codec** — Tanakh reading order is now encodable (`order=tanakh`);
  a column with a ref but no `src` opens in the user's default Bible, so
  hand-written links like `?c1.ref=JHN.3` just work.

### Fixed
- **Deep links opened a chapter early** — the scroll-to-anchor was silently
  skipped on link entry (the view isn't attached during `beforeEnter`, so the
  page-scoped JS never ran). Element-scoped invocation fixes every shared
  link's landing.
- **Anchors landed under the sticky bar** — all jump paths (deep links,
  prev/next, sync) now compensate for the sticky header's live height; the
  chapter heading is fully visible after every jump.
- The comments toolbar toggle 💬 now reflects whether the panel is open.
- Pointer cursor on links and link-styled buttons.

### Pipeline
- The extractor mints permalink ids at entry creation (ref-guarded); the
  2026-07-07 backfill stamped 636 new entries (2,430 distinct ids, zero
  collisions). The argument seeder skips ref-less and duplicate-id entries
  and reports per-cause skip counts.

---

## [0.3.2] — 2026-07-04

### Added
- **Hindi UI language (हिन्दी)** — full locale bundle + localized Bible book
  names; Hindi book names parse in the multi-ref field. **Hindi Bible: IRV
  2019** (Indian Revised Version, CC BY-SA 4.0, Bridge Connectivity Solutions),
  ingested from the ebible.org USFM bundle.
- **Hebrew UI language (עברית)** — the app's second right-to-left locale; the
  whole interface mirrors. Localized book names (Tanakh + Delitzsch-tradition
  NT). **Hebrew whole Bible**: Masoretic OT + Delitzsch NT (Public Domain).
- **Matu Chin Bible (Baibal Olcim, Public Domain)** — the Bible in Matupi
  Chin (Myanmar); a genuinely public-domain edition serving a persecuted
  Christian minority, squarely on the reader's privacy-first mission.
- **Tanakh reading order** — a third global order alongside Canonical and
  Chronological: the OT in the Hebrew-Bible arrangement (Torah → Nevi'im →
  Ketuvim, Chronicles last; printed/BHS Ketuvim order), NT unchanged after it.
  New `stamp_tanakh.py`; `@globalTanakhSeq` stamped across all 29 Bible docs;
  order labels in all twelve locale bundles.
- **Native edition names** — every edition now presents itself in the language
  of its own text (כתב־יד לנינגרד, صحيح البخاري, इंडियन रिवाइज़्ड वर्ज़न…),
  with the previously stored English name kept in parentheses where one
  existed. Applies to Bibles, the Arabic Qur'an and hadith collections
  (`patch_native_names.py`). Book names inside a column likewise follow the
  text's language, not the UI language.
- **Language in the URL** — `?lang=fi` (any supported code) opens the app in
  that language; switching language writes the parameter back; the brand links
  home carrying the current language; copied deep links include it.
- **Live address bar** — the browser URL now continuously mirrors the open
  columns/position via `history.replaceState`, so the current view is always
  bookmarkable and shareable as-is.
- **USFM converter** (`scripts/convert_usfm_flat.py`) — stdlib-only
  ebible.org-USFM → flat-JSON bridge into the existing import pipeline;
  strips footnotes/cross-reference markup properly.
- **Self-hosted analytics (Umami)** — first-party, cookieless, no consent
  banner needed; shares the existing MySQL; served at analytics.common-root.org
  via Caddy. Tracking script injected only when explicitly configured — dev
  and test builds never track. (Infrastructure ships in this release; the
  dashboard/website-id activation is a separate ops step.)

### Fixed
- **Scriptio Continua destroyed non-Latin text.** The all-caps transform kept
  only ASCII `A–Z`, deleting Hebrew/Greek/Arabic/Cyrillic/CJK/Devanagari
  entirely — and silently dropping Finnish ä/ö all along. Now Unicode-aware;
  pointed Hebrew (WLC) renders as unvocalised consonantal text, which is what
  the ancient manuscripts this mode recreates actually looked like.
- **Chronological order missed the Gospels in three Spanish editions**
  (BES/PDDPT/VBL name them Mateo…Juan without the "San" prefix the alias map
  expected) and Song of Songs across the same docs; aliases fixed, docs
  re-stamped. Update timeout raised 30s→120s.
- **Book-name localisation could leak the JVM default locale** for languages
  without a booknames bundle; pinned to exact-language-or-English.
- **Hindi IRV first ingest replaced.** The wldeh-clone data embedded footnote
  text inline in verses and carried Hindi `@name` book names (breaking
  cross-edition sync); re-ingested clean from ebible USFM.
- **Synthetic demo comments purged** — 100 template users (@example.com) and
  their 1,794 comments, left over from February's comments-panel development,
  removed from the local database. The comments panel now shows only real
  transcript-derived content.

### Changed
- Original-language tier entries (`grc`/`he`/`la`) and Matu Chin now display
  flags + native language names instead of raw language codes.

---

## [0.3.1] — 2026-07-02

### Fixed
- **About-page documentation links 404'd for visitors.** The download links
  pointed at raw.githubusercontent.com, which stopped serving the public when
  the repo went private. The per-language overview PDFs and the technical PDF
  are now packed into the app jar at build time (`META-INF/resources/docs`)
  and served by the app itself at `/docs/...` — public, versioned with each
  deploy, no GitHub dependency. (`/docs/**` whitelisted in SecurityConfig;
  Dockerfile copies `docs/` into the build stage.)
- **i18n: 305 missing translations filled across the nine locale bundles** —
  most visibly the comments-panel chrome (English in 8 of 9 languages), the
  Simplified display-mode card, the hadith/LDS About sections, and the
  mode-history tooltips. Also refreshed 14 stale values: the Qur'an and hadith
  source rows still said "coming soon" in seven languages weeks after both
  went live. PDFs no longer render an empty Table of Contents heading
  (pandoc TOC field that headless LibreOffice never populated — dropped).

### Changed
- **Comments catalogue refreshed.** The local extractor ledger now stands at
  ~11.4k transcript arguments processed / ~3.2k useful; the new batch ships
  baked into the image and `DataSeeder` seeds it on deploy.
- **ReaderView decomposed** (internal, behaviour-preserving): `SourceRow`,
  `SourceCatalog`, `ColState`, `ReaderScrollController` and
  `VerseWindowRenderer` extracted with characterization tests; ReaderView
  ~2,600 → ~1,760 lines, back under the 2,000-line hard cap.

### Added
- Diaglott ingestion tooling: studybible.info interlinear fetcher, e-Sword
  `.bblx`/`.bbli` extractor, PDF OCR Wilson-column extractor (parked), and an
  `--allow-partial` flag in `import_json_bible.py` for NT-only editions. (The
  Emphatic Diaglott interlinear text itself lands in a future release.)

---

## [0.1.0 – 0.3.0] — June 2026 (changelog lapsed)

The changelog wasn't maintained between 0.0.1 and 0.3.0. That window shipped —
without per-release entries — the first Linode deploy, the HTTPS/domain cutover
to common-root.org, full-text search then multilingual search, UI i18n across
nine languages, the transcript-comments pipeline and reader comments UI, the
LDS standard works, original-language editions (WLC Hebrew, Textus Receptus,
Vulgate, Finnish 1933/38), and the chronological-mode work recorded below. See
git history for the detail.

### Fixed (chronological mode)
- **Forward fill walked through the whole Bible.** The MutationObserver scroll
  anchor was misdiagnosing every chronological forward fill as a backward
  prepend, because `reconcileSeparators` wipes and re-adds the top separator
  on every load. The re-added separator at `top.nextElementSibling` flipped
  `isTopPrepend` to true, triggering a 500 ms cooldown that throttled forward
  fill to one chunk every half-second — slowly grinding through all ~1,200
  chunks. Fix: the anchor now identifies a true prepend by looking for an
  added non-separator chunk at the top of the DOM. Separator-only mutations
  no longer trigger the cooldown path; forward fill proceeds at normal speed
  and stops when the bottom sentinel is far enough from the viewport.

### Added
- **Chronological reader mode — chunked lazy load.** Setting a column's order
  dropdown to "Chrono." now interleaves verses across books per the
  `globalChronologicalSeq` stamping: Psalm 3 sits between 2 Samuel 15:37 and
  16:1, Psalms 11 and 59 between 1 Samuel 20:42 and 21:1, Genesis 11 → Job →
  Genesis 12, etc. The load unit is a `(book, chapter)` chunk drawn from a
  ~1,200-row skeleton query (`listChronologicalChunks`); the existing
  `appendChapter` does the actual rendering. Same lazy-load mechanics as
  canonical (30 chunks in DOM, trim oldest / newest on overflow); same scroll
  observer, same chapter-visible broadcast for cross-column sync. Book
  separators are recomputed after every load via `reconcileSeparators` so a
  separator sits above every chunk where the book differs from the chunk above
  — including the chronologically-correct re-emission of "─── Genesis ───"
  when chronological order returns from Job back to Genesis 12. `chapterIsLoaded`
  now branches on order mode so cross-column sync correctly resolves
  `(book, chapter)` to a chunk-window check in chronological columns.
- Per-column chunk fetch is lazy: chunks are fetched once on the first switch
  to chronological, cached, and cleared on source change.

### Known limitations of chronological mode (v1)
- Same-book backward scroll has a ~28 px visual over-shift when the prepended
  chunk continues the same book as the existing top (e.g. Genesis 5 → Genesis
  4). This stems from `reconcileSeparators` removing and re-adding a separator
  of identical height in a way that the MutationObserver anchor double-counts.
  Cross-book backward (the dramatic moment) has zero shift. Polish for next
  release.
- Cross-column sync from a chronological column broadcasts `(book, chapter)`,
  which is unambiguous; a receiving chronological column finds the matching
  chunk via `chunkIndexOf`. Untested with two chronological columns side by
  side — likely works, test before relying on it.
- The prev/next chapter buttons in the per-column nav bar weren't reworked
  for chronological mode — they still walk `(book, chapter)` numerically.
  They mostly work for in-book transitions; they may behave oddly at book
  boundaries in chronological mode. Use natural scrolling instead for now.
- Apocrypha-only books (KJV / DRA / WEB deuterocanon) aren't covered by the
  chronological YAML — they fall back to canonical seq and sort to the end.

### Fixed
- `ingestion/pom.xml` parent version was `1.0.0-SNAPSHOT` when 0.0.1 was
  tagged — a slip in the 0.0.1 release pass. Brought into line with the rest
  of the multi-module build (now `0.0.2-SNAPSHOT` alongside root and app).

### Changed
- Adopted Maven `-SNAPSHOT` semantics for in-development versions (see
  "SNAPSHOT semantics" above). The version badge in the toolbar now reads e.g.
  `v0.0.2-SNAPSHOT` between releases, accurately distinguishing tagged releases
  from in-progress builds.

---

## [0.0.1] — 2026-06-06

First versioned snapshot. Captures the state of the reader after Spring
Security and the backward-scroll fix landed; serves as the baseline for
incremental feature releases.

### Reader
- Multi-column reader with per-column source, display mode, and order mode
  selectors; lazy chapter loading on scroll; book-change separators.
- Five display modes: Chapters & Verses, Chapters only, Verses only, Titles
  (section headings inline), Scriptio Continua (all-caps no-spaces).
- Per-column sync chain that keeps linked columns at the same passage; can be
  toggled per column.
- Backward-scroll fix using an in-flight `pendingPrev` guard cleared on the
  prepend-arrival mutation (rather than a fixed 300 ms timer that could trap
  the reader at the top after a fast up-scroll).
- Section-title rendering now only appears in Titles mode and is styled
  distinctly (bold + italic + 17 px + top border) so it doesn't collide with
  the chapter heading in other modes.

### Auth
- Registration, login (Vaadin LoginForm), email verification via token, and a
  profile page (`/profile`, `@RolesAllowed("USER")`).
- BCrypt password hashing; `DisabledException` blocks login until verification.
- `MailService` uses `JavaMailSender` when SMTP is configured, falling back to
  logging the verification link to WARN otherwise — so dev works without SMTP.
- Auth-aware reader toolbar: shows display-name link + Sign Out when logged in,
  Sign In + Create Account otherwise.

### Data
- Six Bible translations ingested: NIV, KJV, ASV, WEB, DRA, RVR09.
- 185,582 verses stamped with `@globalChronologicalSeq` (91 % of total).
  Interleaving validated: Psalm 3 between 2 Samuel 15:37 and 16:1, Psalms 11
  and 59 between 1 Samuel 20:42 and 21:1.
- Argument-seeding `DataSeeder` covering Islamic, Christian, and Critical
  traditions.

### Tooling
- `fetch_transcripts.py` using yt-dlp with `--download-archive` for
  incremental, idempotent transcript downloads.
- `generate_arguments_sql.py` for converting found-comments into seedable SQL
  (Option A schema: metadata folded into `content`).

### Known limitations
- Chronological order is wired in the data and the query, but the reader UI
  still treats it as book-level (each book read whole, books reordered by
  first-chapter chrono seq) instead of real verse-level interleaving. Proper
  chunked rendering is in progress.
- Apocrypha-only translations (KJV / DRA / WEB) show a few empty
  "Song of the Three" / mislabelled "Esther (Greek)" entries when scrolled
  into the deuterocanon — cosmetic only.
- BaseX dba web UI is not available in the `basex/basexhttp` Docker image; only
  `/rest` works on port 8984.
