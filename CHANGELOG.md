# Changelog

All notable changes to this project will be documented in this file.

Published releases follow strict [Semantic Versioning 2.0.0](https://semver.org/):
`MAJOR.MINOR.PATCH`, with explicit prereleases such as `0.2.0-rc.1`. From `1.0.0`,
breaking public-contract changes increment MAJOR, compatible features MINOR, and
compatible fixes PATCH. `0.x` is initial development and may change incompatibly.
Release cadence is independent of versioning. Release manifests distinguish the
published release version from the development source version.

## [Unreleased]

### Added

- Added the song editor API for uploading a draft MP3, previewing it, and saving separately cropped snippet and answer clips as a new song.
- Added `GET /api/v1/song-editor/drafts/current` to continue editing the current draft after a page refresh or application restart.
- Added song search across music providers, with results cached for 15 minutes. Real provider integrations will follow separately.
- Added request cancellation through `DELETE /api/v1/requests/{requestId}` for song search and draft creation.
- Added `/api/v1/songs/{songId}` for viewing a song with the first page of its albums, editing its authors and title, and deleting it. Deleted songs are no longer picked for new categories, while games that already scheduled them still play them.
- Added `changed_at` and `deleted` columns for songs and albums, and `deleted` for tracks. Existing databases need `db_01_create_schema.sql` to be run again.
- An album can no longer contain the same song twice. Running `db_01_create_schema.sql` again merges existing duplicates. Songs that games already scheduled stay playable, but an album that contained a song twice has one song less afterwards.
- Added `/api/v1/albums` for creating, viewing, editing and deleting albums. Songs of a deleted album still play in games that already scheduled them.
- Added `GET /api/v1/albums` and `GET /api/v1/songs`, which return pages of a searchable list. Album details contain the first page of the songs in the album. Albums can be filtered by a song they do or do not contain, and songs by album.
- Added `PATCH /api/v1/tracks` for adding songs to albums, changing their custom answers and removing them in one request.
- Added `/api/v1/games` operations for listing, viewing, editing, deleting, starting and finishing games, and for adding and removing their albums. `GET /api/v1/games/current` returns the ongoing game.
- Songs that were not played in a game yet are now preferred when an album starts.

### Changed

- **Breaking:** `POST /api/v1/games` now creates an upcoming game. Clients can join it only after `POST /api/v1/games/{roomCode}/start`, which requires enough albums and songs.
- Only one game can be ongoing at a time. Existing databases need `db_01_create_schema.sql` and `db_04_add_runtime_invariants.sql` to be run again, which renames `game.date` to `started_at` and keeps only the most recent unfinished game ongoing.

## [0.3.0] - UI Overhaul Release - 2026-12-25

### Added

- Complete visual overhaul of the Admin and TV applications across all four game stages, built on one shared Rhythmic Riddles visual identity.
- USB buzzer receiver support with automatic serial discovery, reconnection, and routing of physical buzzer presses into the active game.
- TV playback synchronization, so the Admin countdown starts only after the TV has actually started playing the snippet.
- Native desktop startup splash shown while the packaged application is starting.
- Added the current album cover, album name, and picking team to song-round recovery and `song_next` payloads.
- Added the admin-only `button_clicked` WebSocket event for linking an unassigned buzzer to a team in the lobby.
- Added the TV playback registration and acknowledgement endpoints under `/api/v1/games/{roomCode}/delays`, reusing the existing error taxonomy.

### Visual Identity

- Tailwind-based design system with a documented brand palette, semantic color tokens, shared radii, shadows, and reusable button and input primitives.
- Novecento Sans typography bundled with the application, so no external font service is required.
- Reusable branded logo and lettering components shared by the home pages and game stages.
- Redesigned Admin and TV home pages with a shared background, room-code entry, and connection feedback.
- Refreshed application icons for the browser and the packaged desktop applications.

### Stage 0 – Lobby

- Redesigned Admin lobby with a team creation form, team list, and room controls.
- Team icon selection with unique icons per room, generated automatically from the tracked icon directory.
- Team accent colors derived from the icon filename and reused consistently across all later stages.
- Buzzer linking directly from the team form, protected by a double-click confirmation.
- Animated TV lobby presenting teams along music lines, with automatic paging for larger rooms.

### Stage 1 – Album Selection

- Redesigned album cards with cover artwork, picking team, and clear distinction of already played albums.
- Confirmation dialog before an album is selected.
- Animated focus transition from the album grid to the selected album on both Admin and TV.
- Responsive TV album carousel that loops only when the albums do not fit on the screen.
- Stable album ordering across live selection, refresh, and reconnect.

### Stage 2 – Song Round

- Redesigned Admin song round with dedicated views for waiting, playing, answering, revealed, finished, and interrupted states.
- Redesigned TV song round with team scores on both sides of a central countdown clock.
- Animated score changes, answer verdicts, and celebration of the team that answered correctly.
- Album artwork and picking team displayed on both clients throughout the round.
- Team score layout adapting to the number of teams in the room.

### Stage 3 – Winner

- Shared winner scene for Admin and TV with a gold, silver, and bronze podium.
- Animated reveal from third to first place that adapts to games with fewer than three teams.
- Final standings for the remaining teams, looping automatically when they do not fit on the screen.
- Responsive podium layout that keeps team names and scores readable on smaller screens.

### Desktop Packaging

- Startup splash displaying branded artwork, a loading animation, and the latest startup log lines.
- Native error dialog when the application fails to start, instead of a silent exit.
- Splash artwork generated from the Angular application during production builds.
- Linux application launcher that starts the bundled Java runtime directly.
- Improved Linux packaging on distributions such as Fedora, where the installed JDK does not provide `jmods`.
- Skipped browser launch and splash display in headless environments.

### Testing

- Expanded the frontend unit and component test suite across all game stages, covering:
    - Signal Store state, recovery, and reconnect behavior
    - team creation, icon allocation, and buzzer linking
    - album ordering, focus animation, image loading, and carousel layout
    - playback registration, retries, countdown timing, and score animations
    - winner ranking, podium reveal order, and standings
- Added full-product Playwright journeys driving complete games through the real Admin and TV interfaces, including scoring, album rotation, disconnect recovery, and final results.
- Added browser-level coverage of the TV playback handshake and winner page layout.
- Added serial receiver tests covering device discovery, message framing, disconnects, and cleanup.
- Added PostgreSQL-backed coverage for playback delays, overlapping interrupts, and timeline calculation.
- Extended WebSocket schema contracts and recovery fixtures with the new playback, buzzer, and album payloads.
- Extended catalog consistency checks to verify frontend unit tests alongside Playwright tests.

### Changed

- Seek calculation now subtracts the union of TV loading time and all interrupts, so nested or overlapping pauses are counted only once.
- Moved the scoreboard off the Admin song round; live scores are now presented on the TV.
- Distinguished in-app navigation from browser refresh and tab closing in the WebSocket lifecycle, so intentional navigation does not create a technical interrupt.
- Rejected outdated TV playback attempts using client timestamps, preventing delayed requests from affecting a newer replay.
- Respected the reduced-motion preference across animated screens.
- Updated API, WebSocket, database, recovery, asset, and testing documentation to describe the new playback, buzzer, and presentation behavior.

## [0.2.0] - Foundation Release - 2026-08-10

### Added

- Comprehensive developer documentation covering API (REST + WebSocket), exception model, state reconstruction, assets architecture, logging strategy, and release workflows.
- Structured hardware documentation including BOM, wiring, soldering guidance, firmware flashing, pairing, and testing.
- Devcontainer documentation with IDE integration guidance (VS Code, IntelliJ, NetBeans profile strategy).
- Editor configuration and formatting standards documentation.
- Build and packaging documentation for cross-platform desktop distribution (Linux, Windows, macOS).
- Root-level README files across key directories to clarify repository structure and responsibilities.
- Added MIME-aware album image delivery through `GET /assets/v1/image/albums/{albumId}`, backed by the filesystem asset gateway and the shared E007/E008 asset error contract.

### E2E testing

- The E2E fixture API - test infrastructure and must remain gated behind the `e2e` Spring profile.
- Seeded Playwright WebSocket E2E testing for the frontend.
- Added detailed E2E guide covering the Spring `e2e` profile, isolated database schema, fixture API, fixture payload rules, interrupt invariants, run commands, schema contracts, and troubleshooting.
- Documented the frontend `apps/frontend/e2e` folder structure and helper responsibilities.
- Updated testing overview, writing guidance, and test catalog to include browser-level WebSocket integration coverage.

### Desktop Packaging Architecture

- Cross‑platform desktop packaging architecture enabling fully self‑contained distribution.
- jpackage-based builds bundling a custom Java runtime via jlink (no system Java required).
- Platform‑specific release scripts for:
    - Linux (`.deb` installer + portable app-image)
    - Windows (`.msi` installer + portable app-image)
    - macOS (`.dmg` installer + portable `.app` bundle)
- Runtime argument injection for production profiles and asset base directory configuration.
- Embedded PostgreSQL distribution strategy allowing the application to run without system PostgreSQL.
- External PostgreSQL mode support for environments where an external database is preferred.
- Asset bundling strategy ensuring static assets are packaged inside the application image and accessible at runtime.
- Persistent AppData / Application Support directories for storing runtime database state.
- Automatic browser launch on application startup for improved desktop UX.
- Graceful shutdown strategy via Spring Boot Actuator integration.

### Build / Release

- Documented production runtime profiles (`production`, `embeddb`) and their behavior.
- Documented embedded vs external PostgreSQL operating modes.
- Implemented a platform-aware Maven profile system supporting:
    - production runtime configuration
    - embedded database mode
    - platform selection (`linux`, `windows`, `macos`)
- Integrated Angular frontend builds into the Maven lifecycle using `frontend-maven-plugin`.
- Embedded static frontend assets into the Spring Boot jar during production builds.
- Introduced cross-platform packaging scripts for generating installers and portable distributions.
- Formalized the release artifact structure for consistent distribution outputs across platforms.
- Ensured platform-specific embedded PostgreSQL binaries are included only where required.
- Injected runtime configuration arguments through packaging scripts rather than hardcoding profiles in the application jar.
- Documented platform-specific build prerequisites, including Windows toolchain requirements (e.g., WiX).
- Improved reproducibility of release builds through standardized packaging workflows.

### DevOps / Infrastructure

- Documented docker-compose usage for development environments.
- Clarified container vs local development workflows.
- Added guidance for serial hardware integration in local and packaged environments.
- Added release documentation describing how to produce distributable artifacts for all supported platforms.
- Implemented PR and `master` merge qualification, including native Linux/Windows/Intel macOS packages and a stable Merge Gate.
- Added protected-tag Foundation RC/final release automation with no-cache qualification, release manifests, CycloneDX SBOMs, checksums and attestations.
- Added supply-chain workflow checks and controlled coverage/performance evidence tooling.
- Aligned contribution/security policies, proprietary Maven metadata, release runbook, report navigation and implemented-control README badges.

### Testing

- Expanded the backend automated test suite with stronger coverage across service, controller, and documentation‑consistency layers.
- Service-layer unit tests remain the primary focus of the test suite and protect the core game rules implemented in:
    - `GameServiceImpl`
    - `InterruptServiceImpl`
    - `ScheduleServiceImpl`
    - `CategoryServiceImpl`
    - `TeamServiceImpl`
    - `SongServiceImpl`
    - `ImageServiceImpl`
- Service tests validate rule-heavy logic including stage transitions, interrupt handling and resolution, schedule progression, category selection, state reconstruction, and WebSocket broadcast side effects.
- Added focused filesystem asset-gateway tests for image extension precedence, MIME mapping, team/album directory resolution, and missing-asset contracts.
- Added structured controller-level tests to verify the HTTP contract of REST endpoints. These tests validate:
    - happy path responses
    - `DerivedException` responses
    - unexpected runtime error responses
    - HTTP status codes, response content, and response media types
    - rejection of malformed requests before service invocation
- Added comprehensive WebSocket tests covering connection lifecycle, audience routing, and broadcast delivery:
    - Introduced stage-2 transition and recovery tests across interrupt, pause, replay, reveal, and next-song flows.
    - Added reconnect and recovery tests ensuring correct state reconstruction and no stale or duplicate emissions.
    - Implemented concurrency and race-condition tests (multi-threaded) for connects, interrupts, stale closes, and reconnect churn.
    - Verified session registry behavior under concurrency, including collision handling, stale-session protection, and room isolation.
    - Added WebSocket broadcast isolation tests to prevent cross-room or cross-audience message leakage.
    - Introduced JSON contract locking tests for all critical WebSocket frames and recovery payloads.
    - Enforced field presence, forbidden fields, and type stability to prevent frontend-breaking payload drift.
- Introduced consistency checks ensuring that documentation and API definitions remain aligned with the implementation, including verification of Swagger/OpenAPI documentation and error-handling conventions.
- Added and maintained a structured test catalog (`test-catalog.md` / `test-catalog.csv`) to document backend test coverage and prevent redundant tests.
- Improved overall test readability and maintainability through clearer naming conventions, stronger assertions, and consistent Mockito static imports.
- WebSocket schema validation
- Added PostgreSQL-backed database integration testing using the production schema, with coverage for persistence queries, game recovery, transaction atomicity, and database invariants.
- Added concurrency integration coverage for simultaneous team buzzes, answers, game progression, album selection, and system-interrupt races.
- Added a small real-HTTP Spring full-stack integration layer covering committed writes, expected business rejection, and PostgreSQL room-lock contention.

### Changed

- Stage 1 recovery snapshots now always include the complete album list; picker and selected-album state are carried alongside it as the active sub-state.
- Album cover files use the album UUID as their basename, while the stored format may be PNG, JPG/JPEG, or WebP; category/selection payloads pass that UUID to the MIME-aware image endpoint for resolution.
- Consolidated and removed outdated documentation to align with current implementation.
- Refined asset handling documentation to reflect AssetGateway abstraction and runtime base-dir configuration.
- Clarified database bootstrap and idempotent SQL execution strategy.
- Updated logging documentation to reflect SLF4J + rolling log configuration.
- Standardized documentation navigation via `docs/index.md` as the authoritative entry point.
- Improved project structure documentation to clarify boundaries between backend, frontend, hardware, and packaging scripts.
- Hardened concurrent room mutations with room-level locking, preventing conflicting user actions while ensuring system interrupts are persisted and nested recovery state remains valid.
- Improved transaction consistency across database state, score caching, and WebSocket broadcasts so failed operations cannot leave partial state or publish uncommitted changes.
- Strengthened room ownership and stale-schedule validation for client-provided persistence identifiers.
- Added a dedicated HTTP 423 room-busy response for conflicting same-room operations and documented the updated API behavior.

## [0.1.0] – Initial MVP

### Added

- Quiz-game backend + Angular frontend (TV/Admin) baseline implementation.
- PostgreSQL persistence model with recovery-driven interrupt handling.
- WebSocket synchronization between Admin and TV clients.
- Core stage lifecycle: lobby → albums ↔ songs → winner.
