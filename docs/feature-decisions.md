# Feature decisions — from device testing (2026-12-07)

Tested on realme RMX3461 (Android 13) with Komikku 1.14.2, TachiyomiJ2K 1.8.1,
Yōkai 1.10.2, TachiyomiSY 1.13.2, Mihon 0.21.3, TachiyomiAZ 8.9.1.
Verdicts below are the user's, not inferred.

---

## KEEP — build these

| # | Feature | Source fork | Note |
|---|---|---|---|
| **G1** | Saved-search chips in source browse | Komikku | Loved. Data layer already exists; only the chip row is missing. |
| G5 | Bulk favourite / multi-select in browse | Komikku | ✅ accepted |
| G6 | Manga Feed / multi-source latest | Komikku | ✅ accepted (anime Feed already exists) |
| G8 | Source-website suggestions strip | Komikku | ✅ accepted |
| G9 | Docked Read/Resume button | Komikku | ✅ accepted |
| N1 | Novel plugin stores screen (2026-12-10) | Custom | Settings → Browse → *Novel plugin stores*, Settings → Novel plugins, and Browse → Novels ⋮ menu. Add/remove/disable LNReader `plugins.min.json` repos (an added URL is fetched and must list plugins), tap a store to browse and install/update/uninstall its plugins. Seeded with the default LNReader v3.0.0 repo once (a custom URL from the old single-repo setting is migrated as a second store). The Novels tab lists plugins of all enabled stores and has *Update all*. Removing a store keeps the plugins installed from it. Not wired into backups or deep links. **Not yet device-tested.** |

---

## NOT DOING — reject, do not build

| # | Feature | Why (user's reasoning) |
|---|---|---|
| **G2** | Lewd/NSFW library filter | Duplicates what extensions already provide; filters stacked on top of extension filters cause conflicts — precisely why Mihon stays clean and users stick with it. |
| ~~G11~~ | ~~NSFW quick-filter chips in Extensions/Browse~~ | **Reversed 2026-12-14: owner asked for the Komikku-style toggle, so it is built.** The 18 icon in the Browse top bar (Sources and Extensions tabs, manga and anime) is the toggle: one tap, no authentication, tinted red while on. ON hides NSFW sources and extensions from every list section (updates pending, installed incl. not-loaded, available, sources); OFF (default) shows them. Settings > Browse > "Hide NSFW (18+) sources" is the same preference, also one tap. It relies on extension content-warning metadata, so extensions that do not flag themselves are not caught. G2 (library filter) stays rejected. |
| G15 | Staggered library grid | "Worst looking thing ever." |
| G16 | Floating search bar | Worse than Mihon's normal search; Mihon's approach is the best of the group. |
| — | TachiyomiJ2K as a design reference | Overall disliked. Fine as a *feature* source, not a UI one. |

---

## REVISIT LATER — not now, needs another look or a user decision

| # | Feature | Status / where it actually is |
|---|---|---|
| G10 | Global progress banner | **Could not find it** — but it exists. `AppStateBanners` renders in the app-bar area while a library update, tracker sync, or backup restore runs. It is debounced 1s, so a small library finishes before the banner appears. Retest on a large library. |
| G12 | Update-error screen | **Needs a failed update to have data.** It is a real persisted screen (own DB tables) at **More → Library update errors** (`MainActivity.kt:717`, `toLibraryUpdateErrors = true`), and each row can jump to migration. |
| G13 | Drag & drop library sorting | **Not a long-press.** In J2K it is a sort mode: Library → Sort → **"Drag and drop"** (`LibrarySort.DragAndDrop`), then drag items. Retest with the sort mode selected. |
| G14 | Recents page | **It is a bottom-nav tab**, not a menu item: `R.id.nav_recents`, with sub-tabs Summary / Ungrouped / History / Updates. If the bottom nav is hidden in Settings → Appearance, reach it from More. |
| G17 | Collapsible category list | Found, works, but adds complexity. In J2K it defaults **off**. User wants to ask others before deciding; keep Mihon behaviour for now. |
| G19 | Refresh interval for downloaded-storage entries | **Unverified.** No matching preference in Komikku 1.14.2 `LibraryPreferences`, `StoragePreferences` or `UpdatesPreferences`. Treat the README claim as unconfirmed. |
| G20 | Dynamic shortcuts (resume last chapter) | Maybe — but only as an **opt-in setting**: choose default icon action vs shortcut, never forced. |
| G21 | Fast browsing for large libraries | It is **a draggable fast-scroll thumb** (`FastScrollAnimateItem.kt`, `VerticalFastScroller.kt`), not a different data path. Real fix for huge libraries is query/index work, so this is a profiling task, not a feature to copy. |
| G3 | Quick clean titles | Not tested yet (SY pass incomplete). |
| G4 | Smart background | Not tested yet (SY pass incomplete). |
| G7 | Merge multiple entries | Not tested yet (SY pass incomplete). |
| G18 | Bulk import custom sources | Not tested yet (SY pass incomplete). |

---

## Shipped: Live TV / IPTV (P-01), 2026-12-10

Design: `docs/iptv-live-design.md`. Phases 1 and 2 are in `custom`; **not yet device-tested**.

| What | Decision |
|---|---|
| Where | Watch → **Live** sub-tab (`ui/live/LiveTab.kt`); sources screen from its toolbar (`LiveSourcesRoute`). Own `live` package, not an anime source. |
| Seeds | iptv-org *All channels* **enabled**; Free-TV/IPTV seeded **disabled**. Seeds can be disabled and restored, not deleted. Nothing is fetched until Live is opened. |
| User sources | Add M3U URL (optional user agent) or local M3U file; enable, refresh, remove. |
| List | Search, category and country filters, favorites, recently watched (last 20), long-press for alternate streams / copy URL. |
| Playback | Existing `NetworkStreamRequest` path (mpv), with referer / user-agent headers from `#EXTVLCOPT`. |
| Not yet | Xtream Codes (phase 3), EPG, cast, channel zapping, auto-failover, `isLive` player controls, backup of sources. |

## Answers to the open questions

**"Other ways of doing fast browsing?"**
Yes. Mihon/SY simply use lazy grids — adequate for most libraries. Komikku's answer is a
draggable scrollbar. The actual cost in a 10k-entry library is the library query + per-item
recomposition, so real wins come from: indexed queries, fewer state recompositions per tile,
and paging. That is engineering, not a toggle — which is why it should not be copied blindly.

**"What should I see for the downloaded-storage refresh interval?"**
Nothing reliable in 1.14.2. Do not chase it.

**"NSFW chips fail — is that the extension's fault?"**
Yes. Content warnings come from extension metadata (`ContentWarning.NSFW`). If an extension does
not set it, no client-side filter can know. Any library-level NSFW filter would silently miss
entries — the same reason G2 is rejected.

## UI-01 — Browse / Settings / Live / Library cleanup (2026-12-10)

Browse is `[Feed] | Sources | Extensions | Migrate` with a Watch / Read / Novels chip row (shared by
Sources and Extensions). Stores and Live playlists are managed in Settings → Browse (new
"Live TV playlists" row reuses `LiveSourcesScreen`). Live tab: `All | Favorites | Recent` views, "more"
menu instead of the gear. Library sub-tab labels moved to `i18n-tail`. Plan and before/after map:
`docs/ui-cleanup-plan.md`. No feature removed.

## T-17 — Related titles: provider chain, AniList watch order (anime, 2026-12-10)

Phases 1 and 2 of `docs/related-and-recommendations-design.md`, with the owner decisions of its
section 11. Built, compiles, unit tests pass, **not yet tested on a device**.

| | |
|---|---|
| What | The anime entry shows one **Watch order** row (prequels, "You are here", sequels), a chip for the side stories and one **Recommendations** row, at the end of the expanded description. |
| Merge | The extension's own relations come first and open in the source. AniList fills the gaps: when an AniList title matches a source entry by title, the source entry takes its place in the order. |
| Side stories | Collapsed, but the chip is always visible: "+3 side stories / spin-offs" (tap to expand). Prequel/sequel edges off the main line (a movie next to the next season) land there too. |
| Providers | `RelatedProvider` interface (`resolve` the entry to the provider's id, `fetch` order + recommendations) and `RelatedProviderChain`: providers are asked in order until both sections are filled. Only AniList exists. MAL (Jikan), Kitsu, MangaUpdates, Comick, ANN plug in by implementing the interface and adding it to `SyncAnimeRelatedTitles.providers()`. Keyword search stays the old rows, the last safety net (folded in phase 4). |
| AniList matching | The entry's AniList tracker id when it has one, else a title search with a strict match (`TitleMatcher`: normalized equality or very high similarity, season/part numbers must agree, threshold 0.92). The id, or "no match", is cached (no match retried after 30 days). Wrong match is worse than none. |
| Order walk | `FranchiseOrder`: follows PREQUEL back and SEQUEL forward (TV before movies/OVAs when there are several), at most 12 AniList requests, collects every other relation as a side story. Cached 7 days. |
| When | Fetched lazily the first time the description is expanded, then cached. Cached data shows immediately. Failures are silent and never cached. |
| Settings | Settings > Browse keeps Relations (= Watch order) and Recommendations. New: "Use AniList for related titles" (default on). Adult AniList titles follow the NSFW content-warning setting. |
| Storage | Anime DB migration 149: `anime_related_ids` (resolved ids), `anime_related_titles` (cached order + recommendations), `anime_related_fetch` (TTL). The manga DB has no tables yet (phase 3). |
| Tap | A source entry opens as before. An AniList-only title opens a global anime search for its title. |
| Code | `domain/.../related/` (models, `RelatedProvider`, chain, `TitleMatcher`, `FranchiseOrder`, `WatchOrder`), `app/.../data/related/AnilistRelatedProvider.kt`, `app/.../domain/related/SyncAnimeRelatedTitles.kt`, `RelatedTitlesSection.kt`. The old `RelatedAnimeRows` is no longer used by the entry screen. |
| Not yet | Manga/novels (phase 3), single keyword fallback + toolbar button (phase 4), new-spin-off badge (phase 5), other providers. |

**Reshaped 2026-12-10 (same day, see section 12 of the design doc).** Built and unit tested, not yet
tested on a device.

| | |
|---|---|
| What changed | Two always-visible sections, Watch order and Recommendations, in the old "Suggestions" slot (not behind "More"); hidden when empty, so a standalone title has no Watch order. The "Suggestions" row, its overflow/button variants and `RelatedAnimeRows.kt` are gone. |
| Tiers | Order: extension relations, then providers. Recommendations: extension (typed groups + website suggestions), then providers, then the keyword search as the last resort (full title + two longest words), only when everything above is empty. The keyword search no longer runs in parallel with the extension. |
| Call budget | Cached 0; tracker id and standalone 1; no id and standalone 2; any franchise at most 4 (search + root + 2 batched `id_in` hops). The walk reaches three seasons each way. |
| Cache | Migration 150 (`anime_related_fetch.expires_at`): finished standalone 30 days, airing 3 days, franchise 7 days. A tracker linked later invalidates it. Overflow action "Refresh related" refetches on demand. |
| Settings | Settings > Browse > "Related titles": Watch order, Recommendations, Use AniList, Search related titles as last resort. Appearance toggles expand/overflow/home for the old row removed (preferences kept for manga). |
| Tests | `RelatedTitlesOrchestratorTest` (fallback ordering, budgets, TTL), `GraphRelatedProviderTest` (budget with a fake AniList, standalone), `FranchiseOrderTest` (batched = sequential), `RelatedCachePolicyTest`, `WatchOrderTest`. |
| Not yet | New-spin-off badge, other providers. Keyword results are not cached. |

**Manga and novels (2026-12-10, same day).** Built and unit tested, **not yet tested on a device**.

| | |
|---|---|
| What | Manga and novel entry screens get the same two always-visible sections, **Reading order** (hidden when standalone, side stories behind a visible chip) and **Recommendations**, in the old "Suggestions" slot, in the compact and the large layout. Same tiered orchestrator, TitleMatcher, FranchiseOrder, WatchOrder and section composable as anime. |
| Novels | A novel is a manga entry with an LNReader source. AniList is asked for the NOVEL family (a MANGA with format NOVEL), so a manga and its light novel are never mixed (`RelatedFamily`). |
| Tiers | Order: providers only (manga extensions have no typed relations). Recommendations: the source website's suggestions (`getRelatedMangaListByExtension`), then AniList, then the keyword search as the last resort. `CatalogueSource.getRelatedMangaList` no longer runs the keyword search in parallel with the extension. |
| Call budget, cache | As anime: cached 0; tracker id and standalone 1; no id and standalone 2; any series at most 4. Status-aware time to live. Tracker id from the AniList `MangaTrack`. Overflow action "Refresh related". |
| Storage | Manga DB migration 48: `manga_related_ids`, `manga_related_titles`, `manga_related_fetch`. Additive. The anime DB (149/150) is separate. |
| Settings | The Settings > Browse > "Related titles" group applies to anime, manga and novels. Unused `expand_related_animes` / `related_animes_in_overflow` preferences removed. |
| Tests | `MangaRelatedTitlesTest` (fallback order, call budget, standalone, cache, time to live, NOVEL vs MANGA family). |
| Not yet | A device check (a manga with sequels, a one shot, a Royal Road novel, a title AniList cannot match, upgrade over an install for migration 48). |

**Adaptations and hardened chain (2026-12-10).** Built and unit tested, **not yet tested on a device**. Details:
section 14 of the design doc and `docs/related-providers.md`.

| | |
|---|---|
| Adaptations | A visible "Adaptations" row (anime and manga made from this work) on manga and novel entries, "Based on" (the manga or novel behind it) on anime entries, in the order section between the chain and the side-stories chip. A work with only adaptations shows the row without a chain. Tap = global search of the right media type. No migration (new `adaptation` section value). |
| Providers | AniList, then Jikan (MyAnimeList), Kitsu, MangaUpdates (manga/novels), then the keyword search as the very last resort. Tracker ids used when linked (MAL, Kitsu, MangaUpdates, AniList), else a strict title search with cached ids. Comick (no usable API), Anime News Network and Anime-Planet dropped. |
| Resilience | Per-provider rate limit and 10 s call timeout, 30 s per entry, circuit breaker (3 failures in a row = skipped for 10 minutes, in memory). All failed: the old cached answer stays. |
| Settings | Settings > Browse > Related titles: a switch each for AniList, Jikan, Kitsu, MangaUpdates, all on. |
| Not yet | A device check: a light novel with an anime, an anime with a manga source, AniList blocked (airplane mode for its host or the provider switch off) to see Jikan/Kitsu take over, upgrade over an install (no migration this time). |


## Extension health test (Advanced mode, 2026-12-11)

Built and unit tested, **not yet tested on a device**. Settings > Advanced > "Test extensions (beta)".

| | |
|---|---|
| What it tests | Only **installed** extensions (manga, anime, novel plugins); never installs, updates or removes anything. Network calls only: popular, search, details, chapters/episodes, pages/videos, novel chapter text. The UI is not driven. |
| Scope | All installed, only manga, anime or novels, or a hand-picked set; "Test again" per extension from the detail dialog; Resume continues a cancelled or interrupted run (results are saved as they come, per extension version). |
| How it runs | Foreground service with a progress notification and Cancel, a partial wake lock (screen off is fine), 15 s probe pass then 20 s full chain (novels 60 s), stop at the first failing stage, max 2 per host. Wi-Fi only by default (pauses when Wi-Fi drops, with a data-use warning when turned off). 4 at once on phones (2 on low-RAM devices, 6 on big tablets), configurable up to 8, held back while the heap is over 80%. |
| NSFW | Extensions the content-warning setting hides are marked **Skipped**, not tested. Untrusted extensions are skipped too. |
| Results | Counts per class, list grouped Working / Slow / Cloudflare / Broken (includes not loadable) / Skipped with filter chips, search, detail dialog. |
| Report | "Share report" sends `ext-health-report.md` + `.json` (app version, Android API level, extension package/version/class/failing stage/error with URL queries and local paths removed; no library, history, device model or identifiers). "Report to developers" opens a prefilled GitHub new-issue page on `addynoven/NeonHub` (label `extension-health`, counts and the broken/slow list cut to 7000 URL characters); the user attaches the shared files and presses Submit. Nothing is uploaded automatically. **Issues must be enabled on the repository** for this to work. |
| Code | Core in `app/src/main/.../extension/health/` (ships in every build). The adb receiver, the installer and `scripts/ext-health.sh` support stay in `app/src/debug` (debug builds only). |

## Recommendations open like in Komikku

| | |
|---|---|
| Tiers | Four tiers, none stops another, shown in this order (duplicates dropped, the open entry never shown): 1) the extension's own related list (with Komikku's one-time "unsupported" flag in `HttpSource`); 2) keyword search in the same source (title, original title and words, Komikku ordering: extension, exact title, original title, longest keyword, fewest results); 3) genre search in the same source, with the extension's own genre filter (`GenreFilterMapper`: group or select named like genre/tag, names matched without regard to case, at most 2 genres, 20 results, 8 s; skipped quietly with no such filter); 4) AniList, Jikan, Kitsu, MangaUpdates (our cache, TTL and circuit breaker unchanged), titles only. A tier that fails gives nothing and the others still show. Each suggestion is saved as a local entry (`networkToLocalManga`) so a tap just opens it. |
| Rate limits (same source) | `SourceGate`: tier 1 first, then tiers 2 and 3; at most 2 requests at once per source, 300 ms between starts; keyword search is the title, the original title and the 4 longest words; a 429, 403, 503 or Cloudflare answer puts the source on a 5 minute cooldown, its remaining requests are dropped, never retried. The source tiers' answer is kept in memory per entry for the providers' cache time (3 days airing, a week, a month finished), so reopening sends nothing; Refresh related bypasses it. The providers run in parallel on their own hosts. The tiers start when the entry page is open, never while scrolling a list. |
| Tracker titles | A tap runs Komikku's smart search (cleaned title, then longest words, best similarity at 0.4 or more) in the source of the open entry (same media type only) and opens the match. No match, an error, or no usable source: a toast and "Find in another source". A long press opens that list at once. |
| Code | `domain/related/service/` (`RelatedTitlesOrchestrator`, `SourceGate`, `SourceSuggestionsCache`), `eu/kanade/domain/related/` (`Sync*RelatedTitles`, `GenreFilterMapper`, `RelatedProviderSetup`), `ui/browse/smartsearch/`. |
| Not copied | Komikku's per-provider recommendation rows and its expand/overflow preferences: the section toggles under Settings already do that job here. The standalone Recommendations screen is still the AniList list (tier 4). |

## Default sources on first run (Simple mode removed, 2026-12-28)

| | |
|---|---|
| What | Onboarding suggests MangaFire, MangaDex, Mangakakalot, Anikoto and Re:ANIME, filtered by the ticked content types. Next installs them; "I'll choose myself" and one dialog answer skips. Default on for new installs only. |
| Only once | `default_sources_setup_pending` (app state, default off). Existing users get nothing; a removed extension does not come back. An entry that fails on 3 separate starts is given up. |
| Removed | Simple mode and its screens, including the Neko-style Library, Feed, Browse and title header. |
| Code | `data/defaultsources/`, `domain/ui/defaults/`, `presentation/more/onboarding/SourcesStep.kt`, `config/default-sources.json` (identical to the asset). |

## One related row, one Recommendations button (2026-12-29)

The entry page (anime, manga, novel) has one row for the series: the order (with "You are here"), then what it is
based on or was adapted to, then side stories and spin-offs, the reason captioned on each cover, headed "Watch order" /
"Reading order" or "Related". This replaces the side-story chip and the Recommendations row described above. One
**Recommendations** button (or overflow entry) opens a cover grid of the merged four-tier list the row used to show
(same tiers, no cap on the list, no title twice; a provider
answer holds up to 25). The separate AniList-only screen and the "More like these" page are gone. Recommendations
off in Settings means no button.

Auto-tracking (2026-12-29): a failed tracker search is an error and the entry stays pending; an entry is only settled
once it has a track, or the user declined or untracked it. With nothing to link it is asked again the next time it is
read or watched, at most once a day. What earlier builds settled without a track is tried again.

## Anikku batch: lock times, lewd filter, tag sort, phone fonts, batch recommendations (2026-12-28)

Copied from Anikku (TachiyomiSY lineage), credited in `NOTICE`. All off or invisible until the user turns them on.

| Feature | What it does | Default | Anime / manga / novels |
|---|---|---|---|
| T-18 App lock times and days | Settings > Security: "Lock times" (time-of-day ranges, a time picker) and "Lock days". The app only asks to unlock inside a range and on a ticked day. Code: `SecureActivityDelegate.canLockNow`, `ui/category/biometric/`, `presentation/category/LockTimesScreen.kt`. | No range, all days: locks as before | One lock for the whole app |
| T-19 Lewd filter | A tri-state "Lewd" row in the library filter sheet. An entry is lewd when a tag (hentai, adult, smut, lewd, nsfw, erotica, pornographic, mature, 18+) or its source name says so. Code: `domain/library/service/LewdChecker.kt`. | Settings > Power-user toggle, off | Manga and novels share the manga library; anime has its own filter |
| T-20 Sort by tags | Settings > Library > Sorting > "Sort by tags": an ordered list of tags. "Tags" then appears in the library sort options and sorts by the first listed tag an entry has; entries with none go last (Anikku puts them first). New sort mode `TagList` (flag `0b00101000`). Code: `domain/library/service/SortTags.kt`, `SortTagsScreen`. | No tags: the sort option is hidden | Manga, novels and anime |
| T-21 Phone fonts for subtitles | Settings > Player > Subtitles: also list the fonts in `/system/fonts` and `/product/fonts` in the player's subtitle font picker. | Off | Anime only (the player is the only place with subtitles) |
| T-22 Recommendations for many titles | Select titles in the library, More > "Recommendations for these": asks AniList, Jikan, Kitsu and MangaUpdates (the providers the user left on, no keys) about each, one after the other with a growing pause, and ranks titles by how many of the picks they were recommended for. Titles you already own and the picks are left out. Code: `domain/related/service/BatchRecommendations.kt`, `eu/kanade/domain/related/BatchRecommendationsRunner.kt`. | Settings > Power-user toggle, off | Manga, novels and anime (one kind per run) |

Left out: "show empty categories in search". Here the library keeps empty categories visible while searching or filtering, which is what that toggle turns on in Anikku, so there is nothing to add.

## App icon choice and reader zoom/seekbar options (2026-12-28)

| Feature | What it does | Default |
|---|---|---|
| T-23 App icon choice | Settings > Appearance > Display > App icon: Neon Hub's icon on white, black, red, blue or purple. Switching code from Anikku (`activity-alias` per icon). The launcher entry is now an alias. An icon pinned before this update stays on the Pixel launcher (checked on an emulator updating from v0.23.1.1-custom: it moves to the new entry); other launchers are untested. | Current icon |
| T-24 Reader zoom and seekbar options | From Komikku: paged "disable zoom in" and double tap zoom, webtoon pinch to zoom, smart scale on wide screens (also for long strip with gaps), double zoom for wide images, and hiding the vertical seekbar in landscape. The high quality (WebGPU) renderer does not read the zoom ones. | Reader behaves as before |

## Filler tags (2026-12-28)

| ID | What | Default | Scope |
|----|------|---------|-------|
| T-25 Filler tags | Anime episode list shows "Filler" from MyAnimeList's episode pages, adapted from Shushi (GPL-3.0). No key. MAL id from the MAL or AniList tracker, else a strict AniList title match. Display only: the database, filters and filler download setting are untouched. Matches by episode number, so a source that numbers a later season continuing from the first gets wrong or no tags. Code: `data/filler/FillerTags.kt`. | Settings > Power-user toggle, off | Anime entry screen only (not the player's episode list) |


## Komikku gap batch 1 (2026-12-28)

| ID | What | Default | Scope |
|----|------|---------|-------|
| T-26 Backup and sync of more data | Saved searches and the Feed (with its order) are in backups and restore only adds what is missing. Sync now also carries them, extension repos, merged entries and custom player buttons, as a union of both sides: **removing one on a device does not remove it elsewhere**, and a later sync brings it back. Older backups read as before. | On (backup and restore have a "Saved Searches & Feeds" checkbox) | Manga, anime, novels |
| T-27 Split tall images | Settings > Downloads. Pages more than 4 times taller than wide are cut into parts while downloading (from Komikku/Mihon). Existing downloads are not changed. | Off | Manga downloads |
| T-28 Source name search | Search icon on Browse > Sources and Migrate. | Always there | Manga, anime, novels (novels migrate with manga) |
| T-29 Download clean-up | Settings > Downloads > Clean up downloads: folders matching no entry or chapter, optionally read/watched ones and entries not in the library. Shows the count and asks before deleting; never automatic. Only installed sources are looked at; bookmarks and excluded categories are respected for read ones. | Manual | Manga, novels, anime |

Auto webtoon mode (also on Komikku's side of the comparison) was already here: Settings > Reader, webtoon detection.

## Komikku gap batch 2 (2026-12-28)

All new options are off or keep the old behaviour by default.

| Feature | Where | Default |
|---|---|---|
| Source icon on library covers | Library filter sheet > Display | Off |
| Panorama grid (wide covers shown whole) | Library and browse display mode | Not selected |
| History filters (unfinished title, unfinished chapter/episode, not in library) | History toolbar | Off |
| Fetch details / chapters when adding to library | Settings > Library | On (as before) |
| Download rescan interval | Settings > Downloads | 1 hour (as before) |
| Local source hidden folders | Settings > Browse | Off |
| Tap scrolls by page (long strip with gaps), smaller tap zones, crop borders for long strip with gaps | Settings > Reader | Off (crop follows the long strip setting) |
| Loading threads, CBZ reading mode, older long strip decoder, largest tile, display profile | Settings > Reader > Performance and decoding | Automatic / off |
| Catppuccin theme | Settings > Appearance | Not selected |
| Merged entries: priority order and duplicate mode | Merge dialog | By priority (as before) |
| Install app updates automatically | Settings > Advanced | Off |

Not ported: left-handed and horizontal page slider (already here as the vertical slider settings), aggressive
loading (the whole chapter already loads ahead), page cache size (the cache expires by age, with no size cap),
instant retry (a retried page already loads at once), hardware bitmap limit (only the largest tile size applies
here), Pure Red (a retired, unselectable entry in Komikku), data saver for anime (an image proxy cannot shrink
video), tracker "select using source metadata" (needs the MangaDex extras) and the recommendations-in-overflow
switch (Komikku moves a button this entry page does not have). Merge dedupe mode is not in backups.

## Komikku gap batch 3 (2026-12-28)

| Feature | What it does | Default |
|---|---|---|
| Password-protected CBZ downloads | Settings > Security and privacy. New manga CBZ downloads are AES-256 zips; old files are not converted and every password ever set is kept (from Komikku). | Off |
| E-Hentai gallery tools | Settings > E-Hentai. Gallery info and page previews, add galleries by link, one-way favourites import, watched tags on the website (after Komikku). | Off |

Not ported:

- Encrypted app database: it would mean converting both live databases, with a key held in the Android
  Keystore that a restored or new phone does not have. A mistake locks the user out of the whole library.
- MangaDex extras (login, MDList, follows sync) and the tracker "select using source metadata" option:
  Komikku signs in with TachiyomiSY's MangaDex client and `tachiyomisy://` redirect. Using another app's
  registration needs the owner's decision.
- Favourites sync is import only; nothing is pushed to or deleted from the E-Hentai account.

## Mascot master (2026-12-28)

One vector mascot in `art/mascot` (rules in its README) now draws every icon, logo and in-app
appearance; `neonmanga.feature.mascot.Mascot` is the component for anything new in the app. The logos
say Neon Hub. Launcher resource names and activity aliases are unchanged, so a chosen app icon and
pinned shortcuts survive the update.

## Feed for every media type (2026-12-28)

The Feed tab has the same Watch / Read / Novels chips as the other Browse tabs and shows one kind at a
time; adding, sorting, moving, deleting, searching and refreshing act on that kind only. The kind is not
stored: it follows from the source, so existing feeds needed no migration. The limit of 20 counts the
feeds of one kind. Manga and novel sources also got the per-source feed page anime had (Latest, Popular
and saved searches as rows, from Komikku), behind the same "Replace latest button" setting, on by default.
The local manga source opens its browse screen instead, as its id is the local anime source's.

## Home page of rows (optional)

Settings > Appearance > Show Home tab, off by default. Home takes the Recents slot; Recents opens from the
clock in Home's top bar, which carries the tab's new-chapter badge. It shows a resume banner, up to five
"Because you read/watched" rows (one per series, a title once per page), rows the user adds (an extension's
Popular, Latest or saved search) and up to two "More by" rows. Home only reads what is stored; it calls no
tracker or metadata service. Code: `ui/home/rows`, `tachiyomi.domain.home`, `data/home`.

The banner is always the last title read or watched: partway resumes it (rereads and rewatches too), finished
gives the next, and with no next it says "Finished" and opens the title's page. The only thing Home hides is
adult titles ("Mature" alone does not count), with the switch in Settings > Appearance and in Edit Home.

"For you" (on by default, switch in Edit Home) sits below the user's rows: "More by" / "Drawn by" (2 or more read
titles in one extension), genre rows through the extension's own genre filter, "Because you read", and "Left
halfway". Rows are prepared only while Home is visible (at most 2 extensions at once, 8 requests a visit before
scrolling), saved in the database (`home_for_you`, not backed up) and replaced after 7 days. Similar titles of a
never-opened entry come from the related titles services. Long-press hides a row; hidden rows are backed up like
other hidden Home rows. Code: `ForYou*` in `tachiyomi.domain.home` and `ui/home/rows`.

## Auto-track starts earlier

Auto-track also takes an entry up once it is really being read or watched: three pages of a manga chapter, a
tenth of a novel chapter, or two minutes of an episode. Never in incognito.

## Monster moments (2026-12-29)

The mascot's approved animations, ported from the preview page: a paw on pull-to-refresh, the head that drops
in on More, poke reactions, a one-time What's new card, the app opening (Android 12+), no search results, no
internet, downloads finished, the night owl, `rawr`, and a page-turning loader after one
second of full-screen loading. Settings > Appearance > Monster moments, on by default; the easter eggs stay when
it is off. Never in the reader or player, and never for errors, slow networks or loading inside them. With
system animations off nothing travels. A new release's card text goes in `whatsNewFor`
(`neonmanga/feature/mascot/WhatsNewLine.kt`). Debug builds can play a moment with
`neonmanga.debug.monster.MonsterReceiver`.

## Complete imports and a faster library update

| Feature | What it does | Default |
|---|---|---|
| Complete list imports | The tracker list import loads each title's details with its episode or chapter list. Titles marked "details loaded" with nothing in them are put back once, and each library update loads up to 25 of those (after Komikku's batch add). | Always |
| Skip titles completed on your tracker | Settings > Library > Smart update. Left out of the update, the statistics count and Upcoming when a tracker says Completed and everything in the app is seen or read (after Neko, stricter). | On |

## Suggestions for extensions without word search (2026-12-29)

An extension that sets `disableRelatedMangasBySearch` (or the anime one) is asked through its own filters after its own list: artist, group or author (a plain search for the quoted name when no filter takes one), then its two rarest tags together, in a text filter or else its tick boxes and selects, groups inside groups included. A list without the tags is asked again once the extension has loaded them. At most 3 requests per opened title, one at a time through `SourceGate`; off with the same setting as the keyword search. Lists saved earlier are asked once more. The source's own suggestions are no longer dropped for sharing a name. Code: `SimilarPlan.kt`, `SimilarByFilters.kt`.
