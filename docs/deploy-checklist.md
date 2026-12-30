# Deploy checklist

Four data planes reach prod by **different** paths. A plain app redeploy only
updates the app — it does NOT carry scripture or arguments. Check each at deploy.

## 1. App (code)
- GH build on the release tag → deploy the app image (green PROD chip, version bump).
- Then `scripts/publish/prune_prod_images.sh`: removes app releases older than the
  rollback and dangling images, and warns at 85% disk. Skipping it is how the
  81 GB disk filled on 2026-12-07 (25 old app images, ~30 GB).

## 2. Scripture (BaseX) — separate image
- Scripture lives in BaseX, shipped as its own image, NOT in the app jar.
- Rebuild + push after local ingestion: `bash scripts/publish/build_basex_image.sh`
  (needs local `religioustext-basex` running + `docker login ghcr.io`).
- On prod: `docker pull …/basex:latest` then `docker compose up -d basex`
  (`:latest` keeps the old image until the container is recreated).
- **A new translation needs BOTH images together**: BaseX (the text) AND the app
  (its source registration + About card). Ship one alone and it either shows in
  the picker with no text, or has text nobody can select.

## 3. Arguments (comments) — arguments.json → MySQL via the seeder
- The reader seeds comments from `transcripts/arguments.json` at boot (V14 merge:
  new args inserted, human edits preserved, tombstones stay deleted).
- Getting refreshed args to prod = commit `arguments.json` + redeploy the app
  (or however arguments.json reaches the prod container).

## 4. Chapter audio (mp3s) — rsync from the Mac mini, NOT a deploy
- Audio is never in the app image or the BaseX image. Prod serves it off disk:
  `./audio` on the host, bind-mounted read-only into caddy (`/audio/*`) and into
  the app (`/srv/audio`, which reads only `index.json`).
- It ships in step 7 of `scripts/automation/nightly_tts.sh`: an additive
  `rsync -az --ignore-existing` to `$PROD_AUDIO_TARGET`, run at the end of every
  nightly generation. Nothing about an app redeploy moves audio, and nothing about
  shipping audio needs a redeploy — the app re-reads the manifest on mtime change,
  within a minute.
- So the check at deploy time is simply: did the last nightly run log a successful
  push, or a `WARN: rsync failed`? A failed push is a night of audio still sitting
  on the Mac.
- **Known gap — `index.json` and `--ignore-existing`.** That flag is right for the
  mp3s (immutable, append-only, cheap to re-run) but wrong for the manifest, which
  is rewritten every run and is the only thing telling the app which chapters
  exist. Once a manifest is on the server it is never replaced, so chapters keep
  arriving as files while the reader stops noticing them. Until the script sends
  the manifest separately, a manual
  `rsync -az "$AUDIO_SOURCE_DIR/index.json" "$PROD_AUDIO_TARGET/"` (where
  `$AUDIO_SOURCE_DIR` is wherever this machine keeps the audio tree — see
  `COMMONROOT_AUDIO_INDEX` in `docs/build_docs.py`)
  is what makes newly shipped chapters visible.

## PENDING (as of 2026-10-06)
- [ ] **Torah Temimah, next release (2026-12-30).** Promoted locally, so local BaseX has
  184 texts and prod 183. The release needs a corpus image with it (the weekly
  `weekly_corpus_publish.sh` should pick it up; check the image count), then BaseX
  first with `rm -sfv`, then the app. Check: the reader shows `TORAHTEMIMAH-TOR-HE`
  beside Genesis 1 with text.
- [x] **Release 1.3.2 with the deploy of the week of 14 December 2026** — DONE: app 2026-12-14; the corpus (173 texts) was carried to prod over SSH and deployed with the search reindex on 2026-12-16 (decided
  2026-12-12). It carries, besides the riwayat switch below:
  - **1 Enoch and Jubilees** (commit `91d1bd44`, "Books of the Ethiopian Bible").
    They are only in local BaseX (173 texts), so this release needs a **new corpus
    image** (`scripts/publish/build_basex_image.sh`, or check that the weekly publish
    picked them up), deployed BaseX first with `rm -sfv`, then the app, then the
    prod search reindex. Check on prod: 173 documents; /texts shows "Books of the
    Ethiopian Bible"; `/reader?c1.src=enoch&c1.ref=1EN.1.9` has text.
  - **The home page's account block for visitors only** (commit `c9dbdb7e`).
    Check signed in: no "More with a free account" block on the home page.
- [x] **Some of the King Fahd Complex's riwayat go live with the deploy of the
  week of 14 December 2026; Christa says which**
  (docs/kfgqpc-notice-2026-12-08.md). The notice was sent 2026-12-08; the Complex
  asked for a formal letter to its Secretary-General, which says that next
  week's update includes some of the editions. If the Complex has objected by
  then, they stay hidden.
  **On prod since 2026-12-11 (release 1.2.8), all eight hidden.** The corpus image
  holds them (171 documents), the fonts are in `/opt/common-root/fonts/kfgqpc/`, and
  prod's own compose file got the fail-closed `CORPUS_WITHDRAWN` line, `CORPUS_FONTS_DIR`
  and the fonts mount (backup `docker-compose.prod.yml.bak-riwayat-20261211`; prod's copy
  had none of them). Going live is now only the `.env` line, `up -d app` and the reindex.
  Checked hidden: /texts 131 texts, fonts 404, edition pages "could not navigate", sitemap
  without them. The page title of a hidden edition page still names it.
  (History:) They are in local BaseX since 2026-12-09, so the next corpus image carries them,
  but `docker-compose.prod.yml` keeps all eight withdrawn while prod `.env` has no
  `CORPUS_WITHDRAWN` line. Before the first deploy of that image:
  `rsync -a sources/qiraat/fonts/ <prod>:/opt/common-root/fonts/kfgqpc/` (fonts
  are never in git or an image). At that deploy, if all eight go up: add `CORPUS_WITHDRAWN=` to prod `.env`, `up -d app`, run the search
  reindex. If it objects to some: list those ids instead (and see the withdrawal
  steps in `scripts/quran/ingest_riwayat.py`).
- [x] **1.2.0 ships a new BaseX image as well as the app (2026-12-01).** The
  weekly corpus publish of 2026-11-30 failed (Docker `input/output error` in
  buildkit, during the Docker Desktop hang), so the published image is still
  the one of 2026-11-23. It lacks:
  - the English Qurans' "God" fix (Pickthall and Yusuf Ali, corrected in local
    BaseX on 2026-11-29 with `scripts/bibles/fix_quran_god.py`);
  - every text fetched since 2026-11-23 (the nightly commentary fetches),
    which the new "commentary beside the reader" button and the GLOSSA page
    expect to find.

  - [x] **Image republished 2026-12-01** (`basex:latest`, manifest
    `sha256:d3d686a43ec7…`). Checked inside the published image: 163 documents
    and 72 commentaries, as in local BaseX; Pickthall 2:163 "there is no God
    save Him", Yusuf Ali 47:19 "there is no god but God".
  - [x] **Deployed 2026-12-02** with app 1.2.0: local, image and prod all held
    163 documents, but prod ran the older image (`sha256:3e9472…`) without the
    Pickthall fix. BaseX recreated with `rm -sfv` (now `d3d686…`), then the app,
    then `restart app`. Checked on the site: badge v1.2.0 with PROD, Pickthall
    2:163 "there is no God save Him", Barnes' Notes beside a KJV column, Topics
    (the Shema under Christianity as "Doctrine · Judaism"). Java4Shell flag
    still `false` in the new container.
  - The procedure followed: re-check before deploying that local
    BaseX has not gained documents since (if it has, republish first). On prod: BaseX first, with `rm -sfv basex`
  for the volume trap, then the app, then `restart app` (skill step 11). After:
  spot-check Quran 2:163 in Pickthall reads "there is no God save Him", and that
  a commentary opens beside a KJV column.
- [x] ~~Prod's compose flag~~ — done 2026-11-19 18:50 (backup
  `docker-compose.prod.yml.bak-java4shell-20261119`); prod's CPU has all four
  affected features, so it was exposed until then. Flag verified `false`.
- [ ] **Java4Shell (CVE-2026-114938), 2026-11-19.** Until the next app image (whose
  Dockerfile ENTRYPOINT carries the flag) is live, prod's own compose file needs
  `JAVA_TOOL_OPTIONS=-Xmx3g -XX:-UseBASE64Intrinsics`, edited in place on the box,
  then `docker compose -f docker-compose.prod.yml up -d app`. Check it took:
  `docker exec religioustext-app java -XX:+PrintFlagsFinal -version | grep UseBASE64Intrinsics`
  reads `false`. Later: when `eclipse-temurin:21-jre-jammy` reaches 21.0.13.1+,
  rebuild and remove the flag from both places.
- [x] ~~YTC Turkish Bible — pull to prod on the next app push.~~ Done: confirmed
  live and selectable with text in the 0.9.3 deploy (2026-10-06).
- [ ] YTC licence is **CC BY-ND 4.0** — confirm side-by-side display is
  non-derivative use before publishing widely.
