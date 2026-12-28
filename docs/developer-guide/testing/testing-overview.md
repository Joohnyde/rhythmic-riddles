# Testing Overview

## Purpose

This project uses automated tests to protect core gameplay logic, reduce regressions, and make refactoring safer.

Testing is especially important because the application contains:

- a stage-driven game flow;
- multiple client roles (Admin / TV / team-facing behavior);
- interrupt and recovery logic;
- context reconstruction via backend state;
- WebSocket broadcasts with ordering-sensitive side effects.

The goal of the test suite is not just to prove that code works on the happy path, but to detect invalid state, illegal transitions, and subtle regressions before they reach production.

## Current Test Focus

The current safety net now has three complementary integration boundaries in addition to the existing focused service/controller/adapter tests:

### 1. Real-PostgreSQL repository and recovery integration

The backend DB integration suite verifies query behavior that mocks cannot prove and reconstructs recovery directly from persisted rows. It covers:

- ordered raw interrupt frames and Java-side merging of nested/overlapping pauses;
- independent latest team/system interrupt retrieval;
- schedule and category ordering/scoping;
- PostgreSQL-native score projections and picker queries;
- normal playback recovery;
- active team and technical-pause recovery;
- ended-but-unrevealed and revealed recovery;
- persisted invalid-state rejection;
- supported-path protection of the disjoint-or-nested interrupt invariant.

These tests use the project’s embedded real PostgreSQL runtime rather than an H2 compatibility substitute, and initialize it from the root production `db/db_01_create_schema.sql` and `db/db_04_add_runtime_invariants.sql`. Fixture rows are inserted directly so repository tests exercise the query itself rather than `JpaRepository.save()`. See `db-integration-tests.md` for practical guidance.

### 2. Spring full-stack application integration

A deliberately small random-port Spring Boot layer verifies that real HTTP, Spring wiring, application transactions, repositories, PostgreSQL, and JSON contracts compose correctly. It uses representative success and failure outcomes rather than repeating endpoint behavior already owned by narrower suites. Exact scenarios are listed in `test-catalog.md`.

### 3. Seeded browser WebSocket integration

The Playwright suite under `apps/frontend/e2e` verifies the real browser/WebSocket boundary:

- Admin and TV socket connection;
- role-specific routing;
- room isolation;
- duplicate socket handling;
- disconnect/reconnect behavior;
- browser-observed frame ordering;
- recovery `welcome` snapshots, including Stage 1 snapshots that carry `albums` together with `team` or `selected`;
- schema compliance for reachable WebSocket frames.

Together, the DB-backed suite protects persistence semantics, the Spring full-stack layer proves HTTP/application composition, and the browser suite proves the runtime protocol reaches real clients correctly.

## Stage 2 playback timing regression coverage

Playback synchronization is covered at the boundary that owns each guarantee:

| Suite | Primary responsibility |
| --- | --- |
| `PlaybackTimelineTest` | Pure interval union: nested interrupts, disjoint and open-ended delays, clipping and mixed play/wait cycles |
| `InterruptServiceImplClockTest` | Seek/recovery from repository intervals using the injected backend clock; no recovery writes |
| `PlaybackDelayServiceImplTest` | TV attempt timestamp ordering, deduplication, room ownership, stale replay IDs and idempotent ACK |
| `PlaybackDelayRepositoryIntegrationTest` | PostgreSQL partial unique index, timestamp-only history ordering and schedule cascade |
| `PlaybackDelayControllerTest` | Registration and ACK HTTP routes; there is no TV completion endpoint |
| `SongRoundStore` playback tests | Admin waits for a matching `play` then finishes via its own timer; reconnects, replays, and registration-before-ACK ordering |
| `AdminSongRoundPage` playback tests | Template actually wires timer completion to the store; timer stays absent while loading |
| `SeekTimerComponent` tests | Deterministic countdown, restored seek, teardown snapshot and exactly-once completion |
| `websocket-tv-playback-handshake.seeded.spec.ts` | Real REST/WS Admin+TV browser journey, with controlled TV media progress and Admin-local completion |
| `AudioPlayerComponent` playback tests | A `playing` event requires actual media-clock progress before ACK; registration-before-playback and idempotent local completion |

Test the ACK **start**, not a nonexistent TV **finish** protocol. Repeated `playInfo`
requests before the first ACK must reuse one pending attempt. Test an open-ended
delay and a complete timeline such as *initial loading → played seconds → nested
interrupts → more playing → TV recovery → open-ended waiting*. Keep the pure interval
arithmetic in its own suite rather than duplicating the same scenarios through HTTP.

Run manual slow-device checks for TV initial audio loading and reconnect recovery,
with Admin and TV visible at the same time. In the chosen protocol the Admin countdown
may finish a little later or earlier than the TV on real hardware; the high-value
assertions are that it never starts **before** `play`, and resets to waiting
on replay or reconnect until a fresh ACK arrives. Synthetic DOM
tests cannot fully reproduce browser codec buffering or network latency.

## Running backend tests

On Linux, run the full backend suite with:

```bash
cd apps/backend
mvn -Dplatform=linux test
```

The `platform` Maven property selects the native binary used by embedded PostgreSQL. Use `-Dplatform=windows` on Windows or `-Dplatform=macos` on macOS. A bare `mvn test` does not select one of these platform-specific dependencies. See `db-integration-tests.md` for suite structure and troubleshooting.

## Running frontend tests

Run the complete frontend test suite with:

```bash
cd apps/frontend
npm run test:all
```

This runs the frontend checks in sequence:

1. Angular unit and component tests through **Vitest**;
2. frontend `test-catalog.csv` consistency checks for both **Vitest** and **Playwright** tests;
3. the complete **Playwright** E2E suite.

Individual layers can also be run separately:

```bash
npm test -- --watch=false
npm run test:catalog:frontend
npm run e2e
```

The Playwright suite uses a bounded worker count because the E2E tests share the same backend, PostgreSQL instance, and frontend server. Set `E2E_WORKERS` to override the default when needed:

```bash
E2E_WORKERS=2 npm run e2e
```

CI uses four workers for the seeded suite to reduce runtime. Full-product journeys remain explicitly serial (`workers: 1`) because they share one game/runtime state.

Any frontend test that is added, renamed, or removed must be reflected in `docs/developer-guide/testing/test-catalog.csv` in the same change. The frontend catalog consistency check enforces this independently for Vitest and Playwright.

## Package / release testing

The fast release-build contract is a Vitest source-contract test: it verifies the Maven-owned Node/npm
versions are within `apps/frontend/package.json`'s supported ranges; frontend, backend and native
package versions remain aligned; every builder preserves its platform selector; and required Windows
native commands cannot silently continue after a non-zero exit. It does not need a browser.

Run it from `apps/frontend`:

```bash
npm run test:release-contract
```

The native smoke runner is separate because a jpackage image must run on the OS that built it. Build a native image, then run `node scripts/prod/package-smoke.mjs --app <native-launcher>`. The smoke runner detects embedded-vs-external DB mode from the packaged launcher profile. Embedded mode uses an isolated application-data directory and verifies the packaged SQL run-once marker. External mode deliberately starts no database: it uses the PostgreSQL configured by `application-production.yml` (or normal `APP_DB_*` environment overrides), because provisioning belongs to the deployment environment for an `--embeddb=false` package. Both modes poll Actuator, prove schema compatibility with a real application write, assert production Swagger/OpenAPI remain disabled, boot both Angular entry points in Chromium, fetch packaged snippet/answer/album-image/team-icon resources from that same-origin browser context, persist a room across a clean application restart, isolate logs, and verify packaged-process cleanup. See [release builds](../release-builds.md) for native launcher paths and external-DB requirements.

## Hardware / receiver testing

Receiver testing is split at the real architecture boundaries instead of treating Java as the firmware test layer.

- **PlatformIO / Unity** host tests exercise the exact receiver constants and `ReceiverButtonFilter` used by the Arduino sketch: the `RHYTMIC_RIDDLES` discovery response/rejection contract, 100 ms timeout, 32-slot capacity, zero-code rejection, timeout boundary, independent buttons, saturated-capacity drop behavior, slot reuse and 32-bit `millis()` wraparound.
- `pio run -d hardware/firmware/receiver -e nanoatmega328` compiles the actual sketch with the Arduino framework and pinned `RCSwitch` dependency.
- **JUnit** `BuzzerSerialAdapterTest` continues to own Java serial discovery/framing/cleanup and forwarding into `BuzzerService`; only the distinct successful/wrong-device discovery cases were added to the already substantial pre-existing adapter suite.
- Physical RF/antenna/USB behavior remains an optional HIL smoke because the repository has no RF transmitter.

Run firmware tests/build from repository root:

```bash
pio test -d hardware/firmware/receiver -e native
pio run -d hardware/firmware/receiver -e nanoatmega328
```

Run the Java serial-adapter suite:

```bash
cd apps/backend
mvn test -Dtest=BuzzerSerialAdapterTest
```

Detailed instructions: `docs/developer-guide/hardware/receiver-testing.md`.

## Why `contextFetch` matters

`GameServiceImpl.contextFetch(...)` is one of the most important parts of the backend because it is responsible for reconstructing the current state of the game for clients.

Tests for this method are expected to validate:

- every game stage;
- absent/present team combinations;
- absent/present category;
- absent/present current song / schedule;
- interrupt state combinations;
- corrupted or inconsistent persisted state;
- recovery behavior after invalid or partial state.

If this method becomes incorrect, the application can appear broken to clients even if lower-level data is still present.

## Test Layers

### Current layers

#### 1. Backend service-layer tests

The project has strong backend service-layer tests for the core gameplay services.

This layer protects:

- business rules;
- invalid transitions;
- interrupt rules;
- schedule progression;
- score/result behavior;
- domain-level side effects.

Service tests should stay fast and focused. They are the right place to prove that a method rejects invalid state, updates the correct entities, and calls collaborators correctly.

#### 2. Backend infrastructure adapter tests

Focused adapter tests protect behavior at non-database infrastructure boundaries without starting the full application. For example, `LocalAssetGatewayTest` uses a temporary filesystem to prove image directory resolution, supported extension/MIME mapping, deterministic extension precedence, and canonical missing-asset errors. These tests should exercise the adapter contract directly and should not duplicate controller or service assertions.

#### 3. Controller/API tests

Controller tests validate the HTTP contract of REST endpoints.

This layer protects:

- happy path responses;
- `DerivedException` responses;
- unexpected error responses;
- response status codes;
- response body content when applicable;
- response media types;
- rejection of malformed requests before reaching service logic.

Controller-managed error responses are centralized through:

```text
com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException
```

That behavior is considered part of the API contract.

#### 4. Repository/query integration

The persistence integration suite runs against real PostgreSQL and protects semantics that mocked repositories cannot prove:

- ordering and `LIMIT` behavior;
- schedule/category scoping;
- interrupt-frame nesting and filtering;
- update-query targeting;
- PostgreSQL-specific projections such as `DISTINCT ON`;
- score and album-picker query edge cases.

Do not add integration tests for trivial inherited CRUD behavior. A repository integration test should protect a meaningful query contract.

#### 5. DB-backed recovery integration

`GameRecoveryIntegrationTest` builds reachable persisted states directly in PostgreSQL and calls `GameServiceImpl.contextFetch(...)` through real repositories and services.

This layer proves recovery for:

- normal playback;
- active team interrupt;
- technical pause;
- ended-not-revealed;
- revealed;
- nested/disjoint pause timing;
- representative corrupt persisted state.

This is deliberately separate from the E2E fixture API so fixture infrastructure is not part of the assertion chain.

#### 6. Spring full-stack application integration

`RhytmicRiddlesApplicationTests` is the narrow real-HTTP composition layer. Add tests here only when crossing the running Spring application exposes a risk not already demonstrated by controller, service, repository, transaction, concurrency, recovery, or WebSocket suites. The application owns the request transaction, and committed state is verified directly in PostgreSQL afterward.

#### 7. Seeded browser WebSocket integration tests

The frontend Playwright suite under `apps/frontend/e2e` validates real browser WebSocket behavior using the backend `e2e` profile and deterministic fixtures.

This layer protects:

- connection lifecycle and session-registry behavior;
- Admin / TV audience routing and room isolation;
- duplicate Admin/TV socket behavior;
- replacement socket recovery;
- broadcast delivery and suppression rules;
- Stage-2 song-state frames;
- recovery `welcome` snapshots;
- JSON/schema contract stability for browser-observed frames.

Most seeded scenarios are WebSocket integration tests and may use REST/fixture triggers. Stage 1 also
contains one intentionally higher-value real Admin UI journey (card → confirmation → focus → Play)
because that user-action chain is a regression boundary in its own right. Browser-observed WebSocket
frames remain strictly schema-validated.

#### 8. Frontend unit and component tests

Angular unit and component tests run through Vitest and cover frontend behavior that does not require a real backend WebSocket connection. Current coverage includes Signal Store Stage 0 behavior, Stage 1 recovery hydration for both picker and selected-album snapshots, login handshakes, team-icon allocation, Admin lobby components, buzzer animation triggers, and TV lobby pagination/layout helpers.
Stage 1 now also has direct Store, page, focus-component, marquee-component, dialog, and image-readiness
coverage. Those tests protect canonical album ordering, reconnect-safe async guards, request
supersession, page/component teardown, cancellable RAF/image preparation, reduced-motion final state,
recovered focus animation, deferred-resize geometry recomputation, real responsive TV focus-origin
capture across looping/static layouts, and bounded image-loading behavior without depending on browser
E2E timing.

These tests should stay faster and narrower than Playwright tests and should not duplicate browser-level WebSocket coverage.

#### 9. Full-product browser regression

Six serial Playwright journeys now cover the user-visible runtime composition path: an HTTP-arranged
room with UI-created teams, Admin and TV, stage transitions, album choice, songs, buzzer/answer/scoring,
real winner results, wrong-answer continuation, repeated song/album loops and picker rotation,
answering-state TV recovery with exactly-once scoring, standalone technical-interruption recovery, and
selected-album pre-start recovery. Game/preparation UI is intentionally outside this suite. Deterministic catalog arrangement and
receiver substitution are available only in the `e2e` profile. Raw WebSocket contracts, invalid request
matrices and simultaneous buzz races remain in their focused suites.

## What should be tested when code changes

When a feature is added or behavior is changed, tests should be added or updated in the same pull request.

At minimum:

- new rules require tests;
- bug fixes require regression tests;
- changes to stage handling require `GameServiceImpl` / `contextFetch` coverage;
- changes to interrupt logic require `InterruptServiceImpl` coverage;
- changes to WebSocket-visible state require payload and side-effect assertions;
- changes to persisted recovery state require DB-backed recovery tests;
- changes to query behavior require repository/query integration tests.

## Qualification tiers

| Tier | Implemented checks / responsibility |
|---|---|
| Local developer | Formatting/lint, focused tests and release contracts; full suites and native smoke when relevant |
| PR to `master` | Code quality, backend Linux verification, frontend unit/catalog/contracts + Playwright, firmware, Windows/Intel macOS backend tests, and all three native package smoke jobs |
| Push to `master` | The same CI qualification; periodic posture reporting remains separate; no public release |
| RC/final `v*` tag | Release identity/ancestry validation, fresh no-cache logical and native qualification, SBOMs, checksums, attestations, exact-asset validation and publication |
| Manual / HIL | Downloaded RC installer acceptance on Linux/Windows/Intel macOS, controlled Linux benchmarks, physical receiver/RF checks where equipment is available |

Coverage is collected by the existing backend/frontend jobs; release evidence is recorded in the [report index](../../reports/README.md). Preparation app 0.4.0 continues baseline reporting without a percentage gate; coverage thresholds must be established and enforced before beta. Shared-runner latency is not a performance SLA. See the [release runbook](../release-process.md) and [performance harness](../../../perf/README.md).

## CI expectations

Pull requests targeting `master` are qualified by `.github/workflows/ci.yml` before merge.

The current required safety net includes:

- code-quality verification;
- complete backend verification on Linux;
- frontend unit/catalog/contract tests and Playwright E2E on Linux;
- PlatformIO firmware host tests and Arduino compilation;
- native backend tests on Windows and Intel macOS;
- Linux, Windows, and macOS production package qualification;
- native packaged-product smoke tests with embedded PostgreSQL;
- one final `Merge Gate` status used as the stable branch-protection contract.

After the fast code-quality gate succeeds, the package jobs run in parallel with the remaining logical/source qualification jobs. `Merge Gate` still waits for every required job. Each native package is built and smoke-tested on the same operating system, because jpackage output and bundled native PostgreSQL tooling are platform-specific.

See `../ci.md` for the workflow topology, baseline asset input, generated CI production configuration, and merge-gate maintenance rules.

## Test catalog

A catalog of the current test suite should be maintained separately in:

- `test-catalog.md` for human-readable overview;
- `test-catalog.csv` for the detailed JUnit, Vitest, Playwright, PlatformIO and standalone Node-harness inventory.

Every test addition, rename, or deletion must update the CSV in the same change. Backend JUnit and frontend/firmware catalog consistency checks enforce that source and catalog remain synchronized. This allows contributors to understand what is already covered and where gaps remain.

## Document ownership

This document describes the project’s testing approach and current structure. More practical guidance for contributors belongs in `writing-tests.md`.

Detailed seeded WebSocket E2E guidance belongs in `e2e.md`.
