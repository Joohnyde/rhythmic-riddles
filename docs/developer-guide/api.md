# API (v1 contract)

**Swagger UI (local):** `http://localhost:8080/swagger-ui/index.html`

This is the **developer-facing runtime contract** for REST and asset endpoints.

WebSocket connection rules, recovery snapshots, pushed messages, and JSON schema contracts are documented in **[websockets.md](#websockets)**.

For detailed error codes and exception types, see **[exceptions.md](#exceptions)**.

# Protocols and base paths

## Base URL

```text
http://{HOST}:{PORT}
```

## REST base

```text
/api/v1
```

## Assets base

```text
/assets/v1
```

## E2E fixture API base

The fixture API is test infrastructure. It is available only when the backend runs with the `e2e` Spring profile.

```text
/api/e2e/v1
```

## WebSocket

```text
ws://{HOST}/ws/{pos}{roomCode}
```

For full WebSocket runtime behavior and message contracts, see:

```text
docs/developer-guide/websockets.md
```

# Naming conventions

## REST endpoint naming

Rules used across the project:

- Versioned base paths:
    - `/api/v1/...`
    - `/assets/v1/...`
    - `/api/e2e/v1/...` for test-only fixture infrastructure

- Test-only fixture resources:
    - `/api/e2e/v1/game-fixtures`
    - `/api/e2e/v1/game-fixtures/{roomCode}`

- Noun-based resources:
    - `/games`
    - `/teams`
    - `/categories`
    - `/schedules`
    - `/interrupts`
    - `/drafts`
    - `/songs`
    - `/albums`
    - `/tracks`

- Nested ownership:
    - `/games/{roomCode}/teams`
    - `/games/{roomCode}/categories`
    - `/games/{roomCode}/categories/{categoryId}`

- Action subresources:
    - `/pick`
    - `/start`
    - `/replay`
    - `/reveal`
    - `/next`
    - `/answer`
    - `/resolve`
    - `/commit`

- Stable path identifiers:
    - UUID
    - roomCode

## Request/response JSON naming

JSON uses camelCase naming:

```json
{
    "answeringTeamId": "...",
    "previousScenario": 2
}
```

# Identifier formats

| Identifier   | Type   | Example                                         |
| ------------ | ------ | ----------------------------------------------- |
| `roomCode`   | string | 4 uppercase letters, e.g. `AKKU`                |
| `songId`     | UUID   | RFC 4122                                        |
| `albumId`    | UUID   | RFC 4122                                        |
| `categoryId` | UUID   | RFC 4122                                        |
| `scheduleId` | UUID   | RFC 4122                                        |
| `teamId`     | UUID   | RFC 4122                                        |
| `answerId`   | UUID   | RFC 4122 (interrupt id used in answer endpoint) |

# Authentication

## Current behavior

REST endpoints currently work without JWT authentication.

WebSocket handshake is accepted only if:

- room exists and its game was started
- socket position is valid (`0` or `1`)

## Planned behavior

Planned authentication flow:

1. frontend sends `roomCode + password`
2. backend returns JWT token
3. frontend stores token
4. reconnect uses existing token
5. invalid token returns client to login screen

WebSocket authentication should eventually validate the same token.

# Error handling

REST endpoints may throw domain exceptions intended for frontend consumption.

## Exception model

- domain exceptions extend `DerivedException`
- `DerivedException.toString()` produces a JSON response payload

Example:

```json
{
    "error": "E004 - App not reachable",
    "message": "TV app has to be connected to proceed"
}
```

| Field     | Meaning                         |
| --------- | ------------------------------- |
| `error`   | Stable error code + short title |
| `message` | Human-readable detail message   |

For the full error catalog and HTTP mappings, see `exceptions.md`.

## Concurrent room mutation

State-changing requests for the same room are serialized through the persisted game row. Most user/admin commands use a fail-fast `NOWAIT` lock. If another command already owns that room lock, the losing request returns:

- `423 Locked`
- `E010 - Room busy`
- message: `Another request is already changing game {roomCode}. Retry with the latest state.`

System pauses and UI recovery-scenario persistence are must-persist events and wait for the room lock instead of returning this room-busy response. Requests for different room codes lock different game rows and can proceed independently.

Transactional WebSocket side effects are registered after the database work and are sent only after a successful transaction commit. A rolled-back transaction therefore does not publish its gameplay frame.

# Endpoint matrix

| Domain       | Method | Path                                                                                                          | Purpose                                               |
| ------------ | ------ | ------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------- |
| Games        | GET    | [`/api/v1/games`](#games)                                                                                     | List finished or upcoming games                       |
| Games        | POST   | [`/api/v1/games`](#post-apiv1games)                                                                           | Create an upcoming game                               |
| Games        | GET    | [`/api/v1/games/current`](#games)                                                                             | Get the ongoing game                                  |
| Games        | GET    | [`/api/v1/games/{roomCode}`](#games)                                                                          | Get game details                                      |
| Games        | PATCH  | [`/api/v1/games/{roomCode}`](#games)                                                                          | Update game parameters                                |
| Games        | DELETE | [`/api/v1/games/{roomCode}`](#games)                                                                          | Delete an upcoming game                               |
| Games        | POST   | [`/api/v1/games/{roomCode}/start`](#games)                                                                    | Start a game and open its lobby                       |
| Games        | POST   | [`/api/v1/games/{roomCode}/finish`](#games)                                                                   | End an ongoing game early                             |
| Games        | PUT    | [`/api/v1/games/{roomCode}/stage`](#put-apiv1gamesroomcodestage)                                              | Change game stage                                     |
| Teams        | POST   | [`/api/v1/games/{roomCode}/teams`](#post-apiv1gamesroomcodeteams)                                             | Create a team                                         |
| Teams        | DELETE | [`/api/v1/games/{roomCode}/teams/{teamId}`](#delete-apiv1gamesroomcodeteamsteamid)                            | Kick a team                                           |
| Categories   | POST   | [`/api/v1/games/{roomCode}/categories`](#games)                                                               | Add an album to an upcoming game                      |
| Categories   | DELETE | [`/api/v1/games/{roomCode}/categories/{categoryId}`](#games)                                                  | Remove an album from an upcoming game                 |
| Categories   | PUT    | [`/api/v1/games/{roomCode}/categories/{categoryId}/pick`](#put-apiv1gamesroomcodecategoriescategoryidpick)    | Pick an album/category                                |
| Categories   | POST   | [`/api/v1/games/{roomCode}/categories/{categoryId}/start`](#post-apiv1gamesroomcodecategoriescategoryidstart) | Start category (create schedules, start first song)   |
| Schedules    | POST   | [`/api/v1/games/{roomCode}/schedules/{scheduleId}/replay`](#post-apiv1gamesroomcodeschedulesscheduleidreplay) | Replay snippet                                        |
| Schedules    | POST   | [`/api/v1/games/{roomCode}/schedules/{scheduleId}/reveal`](#post-apiv1gamesroomcodeschedulesscheduleidreveal) | Reveal answer                                         |
| Schedules    | POST   | [`/api/v1/games/{roomCode}/schedules/next`](#post-apiv1gamesroomcodeschedulesnext)                            | Next song / transition                                |
| Interrupts   | POST   | [`/api/v1/games/{roomCode}/interrupts`](#post-apiv1gamesroomcodeinterrupts)                                   | Create interrupt (team buzz or system pause)          |
| Interrupts   | POST   | [`/api/v1/games/{roomCode}/interrupts/{answerId}/answer`](#post-apiv1gamesroomcodeinterruptsansweridanswer)   | Answer interrupt (correct/incorrect + scoring)        |
| Interrupts   | POST   | [`/api/v1/games/{roomCode}/interrupts/system/resolve`](#post-apiv1gamesroomcodeinterruptssystemresolve)       | Resolve system pauses                                 |
| UI           | PUT    | [`/api/v1/games/{roomCode}/ui/scenario`](#put-apiv1gamesroomcodeuiscenario)                                   | Persist UI scenario for recovery                      |
| Song editor  | GET    | [`/api/v1/song-editor/search`](#song-editor)                                                                  | Search songs across music providers                   |
| Song editor  | POST   | [`/api/v1/song-editor/drafts`](#song-editor)                                                                  | Create a draft MP3                                    |
| Song editor  | GET    | [`/api/v1/song-editor/drafts/current`](#song-editor)                                                          | Get the ID of the current draft                       |
| Song editor  | GET    | [`/api/v1/song-editor/drafts/{draftId}`](#song-editor)                                                        | Play a draft MP3                                      |
| Song editor  | POST   | [`/api/v1/song-editor/drafts/{draftId}/commit`](#song-editor)                                                 | Save a draft as a song                                |
| Song editor  | DELETE | [`/api/v1/song-editor/drafts/{draftId}`](#song-editor)                                                        | Discard a draft                                       |
| Song editor  | DELETE | [`/api/v1/requests/{requestId}`](#cancellation)                                                               | Cancel a search or draft creation                     |
| Songs        | GET    | [`/api/v1/songs`](#songs)                                                                                     | List songs                                            |
| Songs        | GET    | [`/api/v1/songs/{songId}`](#songs)                                                                            | Get song details                                      |
| Songs        | PATCH  | [`/api/v1/songs/{songId}`](#songs)                                                                            | Update song authors and title                         |
| Songs        | DELETE | [`/api/v1/songs/{songId}`](#songs)                                                                            | Delete a song                                         |
| Albums       | GET    | [`/api/v1/albums`](#albums)                                                                                   | List albums                                           |
| Albums       | GET    | [`/api/v1/albums/{albumId}`](#albums)                                                                         | Get album details                                     |
| Albums       | POST   | [`/api/v1/albums`](#albums)                                                                                   | Create an album                                       |
| Albums       | PATCH  | [`/api/v1/albums/{albumId}`](#albums)                                                                         | Update album name and custom question                 |
| Albums       | DELETE | [`/api/v1/albums/{albumId}`](#albums)                                                                         | Delete an album                                       |
| Tracks       | PATCH  | [`/api/v1/tracks`](#tracks)                                                                                   | Add, update and remove songs in albums                |
| Assets       | GET    | [`/assets/v1/audio/snippets/{songId}`](#get-assetsv1audiosnippetssongid)                                      | Snippet MP3                                           |
| Assets       | GET    | [`/assets/v1/audio/answers/{songId}`](#get-assetsv1audioanswerssongid)                                        | Answer MP3                                            |
| Assets       | GET    | [`/assets/v1/image/albums/{albumId}`](#get-assetsv1imagealbumsalbumid)                                        | Album image                                           |
| E2E fixtures | POST   | [`/api/e2e/v1/game-fixtures`](#post-apie2ev1game-fixtures)                                                    | Create a deterministic game fixture for browser tests |
| E2E fixtures | DELETE | [`/api/e2e/v1/game-fixtures/{roomCode}`](#delete-apie2ev1game-fixturesroomcode)                               | Delete a fixture room and dependent runtime state     |

# REST endpoint details

## POST /api/v1/games

Creates an upcoming game. Admin and TV can join it after it was [started](#games).

Request, in which every field is optional:

```json
{
    "maxSongs": 10,
    "maxAlbums": 10,
    "albumIds": ["edf940fb-250d-4f5a-ad61-f1d4f254a435"]
}
```

The parameters are 10 by default. The albums can still be incomplete, because they are checked when the
game is started.

Response:

```json
{
    "roomCode": "AKKU"
}
```

## PUT /api/v1/games/{roomCode}/stage

Changes game stage. (UI updates are broadcast via WebSocket.)

Request:

```json
{
    "stageId": 1
}
```

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`

WS side-effect:

- clients may receive fresh `welcome` snapshot

## POST /api/v1/games/{roomCode}/teams

Creates a new team.

Request:

```json
{
    "name": "Team Cyan",
    "buttonCode": "BTN-001",
    "image": "https://example.com/team.png"
}
```

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)

```json
{
    "id": "uuid",
    "name": "Team Cyan",
    "image": "https://example.com/team.png"
}
```

WS side-effect:

- TV receives `new_team`

## DELETE /api/v1/games/{roomCode}/teams/{teamId}

Removes a team.

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`
- `422 Unprocessable Entity` — the team exists but belongs to a different room (`E002 - Malformed argument`)

WS side-effect:

- TV receives `kick_team`

## PUT /api/v1/games/{roomCode}/categories/{categoryId}/pick

Picks an album/category.

Request:

```json
{
    "teamId": "uuid|null"
}
```

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `LastCategory` preview object

`LastCategory.chosenCategoryPreview.image` contains the selected album UUID. Album cover files use that UUID as their basename, and clients pass it directly to `GET /assets/v1/image/albums/{albumId}` so the backend can resolve the stored format.

WS side-effect:

- TV receives `album_picked`

## POST /api/v1/games/{roomCode}/categories/{categoryId}/start

Starts category flow:

- selects tracks at random, first those whose song was not played in this game yet
- creates schedules
- starts song stage

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`

WS side-effect:

- clients receive fresh `welcome` snapshot

## POST /api/v1/games/{roomCode}/schedules/{scheduleId}/replay

Replays snippet.

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`
- `422 Unprocessable Entity` — `scheduleId` is unknown, stale, or does not identify the room's current/last-played schedule (`E002 - Malformed argument`)

WS side-effect:

- broadcast `song_repeat`

## POST /api/v1/games/{roomCode}/schedules/{scheduleId}/reveal

Reveals answer.

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`
- `422 Unprocessable Entity` — `scheduleId` is unknown, stale, or does not identify the room's current/last-played schedule (`E002 - Malformed argument`)

WS side-effect:

- broadcast `song_reveal`

## POST /api/v1/games/{roomCode}/schedules/next

Starts next song or transitions stage.

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`

WS side-effect:

- broadcast `song_next`, including the current album image UUID, name, picker image (`null` for Admin) and `pickerName` (`Admin` for Admin picks)
- or fresh `welcome` snapshot on stage transition

## TV playback synchronization

The TV alone registers an open loading interval before starting playback.
Song start, replay and read-only `contextFetch` never create delays. The TV
acknowledges only after `playing` and real media-clock progress; all seek values
are seconds on the wire and all stored intervals use backend timestamps.

### POST /api/v1/games/{roomCode}/delays

TV-only workflow. Body: `{"scheduleId":"uuid","clientAttemptAt":1790000000000}`
(`clientAttemptAt` is TV-generated Unix milliseconds). Returns
`{"delayId":"uuid","clientAttemptAt":1790000000000}` (`200`). TV registers
**before attempting playback**. Retries with the same timestamp return the same delay;
a newer timestamp updates an open interval without resetting its backend `sent_at`,
or creates a new interval after acknowledgement. Older timestamps are rejected even
if the latest delay has already been acknowledged. Timestamps more than 60 seconds
ahead of the backend clock are rejected (`422`), allowing small clock differences. Song start/replay does not insert delays.

- `404` — schedule or room not found (`E001`)
- `409` — wrong stage, stale/revealed schedule, or superseded attempt (`E003`)
- `503` — Admin or TV disconnected (`E004`)
- `422` — schedule belongs to a different room (`E002`)
- Room-row locking and the unique open-delay index prevent concurrent duplicate attempts.

### PUT /api/v1/games/{roomCode}/delays/{delayId}/acknowledge

Body: `{"clientAttemptAt":1790000000000}` matching the registered attempt.
Idempotent (`200`): duplicate requests with the current timestamp do not rebroadcast `play`.
A superseded attempt returns `409`. Both clients must be present.
After commit, the backend emits `play` to Admin
with `scheduleId`; Admin's countdown begins. Only timestamps are stored, not a
derived duration column.

- `404` — attempt or room not found (`E001`)
- `409` — stale/superseded attempt or wrong stage (`E003`)
- `503` — Admin or TV disconnected (`E004`)
- `422` — attempt belongs to a different room (`E002`)

The TV does not report completion. Admin finishes at its own timer zero. Mid-song
buffering is not supported and does not produce another WebSocket message.

**Important:** This existing room-code API is not authenticated as a TV-only principal;
clients possessing the code can call these endpoints. Do not treat room-code ownership
checks as user authentication. A dedicated TV session token is a future hardening task.

## POST /api/v1/games/{roomCode}/interrupts

Creates interrupt.

Request:

```json
{
    "teamId": "uuid|null"
}
```

Behavior:

- teamId present → team buzz
- teamId null → system pause

Response:

- `200 OK`
- team buzz only: `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- system pause waits for the room lock and is not rejected only because another room mutation is in flight

WS side-effect:

- broadcast `pause` after the transaction commits

## POST /api/v1/games/{roomCode}/interrupts/{answerId}/answer

Resolves answer correctness.

Request:

```json
{
    "correct": true
}
```

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`

WS side-effect:

- broadcast `answer`

## POST /api/v1/games/{roomCode}/interrupts/system/resolve

Resolves system pause/error.

Request:

```json
{
    "scheduleId": "uuid"
}
```

Response:

- `423 Locked` — another request is already changing this room (`E010 - Room busy`)
- `200 OK`
- `422 Unprocessable Entity` — the schedule exists but belongs to a different room (`E002 - Malformed argument`)

WS side-effect:

- broadcast `error_solved`

## PUT /api/v1/games/{roomCode}/ui/scenario

Persists current UI scenario for reconnect recovery.

Request:

```json
{
    "scenario": 2
}
```

Response:

- `200 OK`

# Asset endpoints

## GET /assets/v1/audio/snippets/{songId}

Returns snippet MP3.

Headers:

```text
Content-Type: audio/mpeg
Accept-Ranges: bytes
```

## GET /assets/v1/audio/answers/{songId}

Returns full answer MP3.

Headers:

```text
Content-Type: audio/mpeg
Accept-Ranges: bytes
```

## GET /assets/v1/image/albums/{albumId}

Returns the raw album image from `data/images/albums`. Album image files use the album UUID as their basename, for example `<albumId>.png` or `<albumId>.webp`. The backend receives the UUID and resolves the first existing supported extension in this order: `.png`, `.jpg`, `.jpeg`, `.webp`.

Successful response:

- `200 OK`
- body: exact image bytes
- `Content-Type`: `image/png`, `image/jpeg`, or `image/webp` according to the resolved file

Error responses:

- `404 Not Found` — `E007 - Asset Not Found` when no supported image file exists for the album UUID
- `503 Service Unavailable` — `E008 - Asset Unavailable` when the resolved image cannot be read
- `500 Internal Server Error` — `E999 - Internal Server Error` for an unexpected server failure
- malformed `albumId` values are rejected as `400 Bad Request` before `ImageService` is invoked

`CategorySimple.image` and `LastCategory.chosenCategoryPreview.image` carry the album UUID. The corresponding cover is stored as `<albumId>.<supported extension>`, and clients pass the UUID directly to this endpoint so the backend can find the file and return its actual MIME type.

The endpoint is cross-origin enabled in the same way as the existing asset endpoints. Team images use the same filesystem resolver internally, but there is currently no public team-image HTTP endpoint.

# E2E fixture API endpoint details

The E2E fixture API is test infrastructure. It is available only when the backend runs with the `e2e` Spring profile.

```text
/api/e2e/v1/game-fixtures
```

These endpoints are not part of the production runtime contract. They exist so Playwright tests can create isolated deterministic rooms instead of relying on shared mutable rooms such as `SONG`, `ALBM`, or `WINR`.

The fixture API should be used through frontend test helpers whenever possible:

- `withGameFixture(...)`
- `withDeterministicFixture(...)`
- `createGameFixture(...)`
- `deleteGameFixture(...)`

For the full seeded E2E testing guide, fixture invariants, interrupt rules, and authoring rules, see:

```text
docs/developer-guide/testing/e2e.md
docs/developer-guide/testing/writing-tests.md
```

## POST /api/e2e/v1/game-fixtures

Creates a deterministic game fixture for browser-level E2E tests.

This endpoint persists a complete game graph into the active E2E schema. The created room can immediately be opened by real Admin and TV browser clients through the normal frontend login flow. Tests then trigger normal REST actions and assert the WebSocket frames delivered to those browser clients.

### Request body

High-level shape:

```json
{
    "id": "uuid",
    "roomCode": "TST1",
    "maxSongs": 2,
    "maxAlbums": 3,
    "stage": 2,
    "teams": [],
    "categories": []
}
```

Field summary:

| Field        |    Type | Required | Meaning                                                          |
| ------------ | ------: | -------: | ---------------------------------------------------------------- |
| `id`         |    UUID |      yes | Game id to persist. Tests usually generate this.                 |
| `roomCode`   |  string |      yes | Room code used by Admin/TV clients. Must be unique for the test. |
| `maxSongs`   | integer |      yes | Number of songs selected per picked album.                       |
| `maxAlbums`  | integer |      yes | Number of albums/categories used by the game.                    |
| `stage`      | integer |      yes | Game stage to seed. Common values: lobby, albums, songs, winner. |
| `teams`      |   array |      yes | Teams belonging to the room.                                     |
| `categories` |   array |      yes | Categories/albums/tracks/schedules for the room.                 |

### Team objects

```json
{
    "id": "uuid",
    "buttonCode": "BTN-A",
    "name": "Team A",
    "image": "https://example.com/team-a.png"
}
```

| Field        | Meaning                                      |
| ------------ | -------------------------------------------- |
| `id`         | Team UUID.                                   |
| `buttonCode` | Hardware/button identifier used by the game. |
| `name`       | Display name.                                |
| `image`      | Optional image URL used by the frontend.     |

### Category objects

```json
{
    "id": "uuid",
    "pickedByTeamId": "uuid",
    "ordinalNumber": 1,
    "done": false,
    "album": {}
}
```

| Field            | Meaning                                                            |
| ---------------- | ------------------------------------------------------------------ |
| `id`             | Category UUID.                                                     |
| `pickedByTeamId` | Team that picked this album, or `null` if it was an admin.         |
| `ordinalNumber`  | Pick order. `null` means the category has not been chosen yet.     |
| `done`           | Whether all scheduled tracks for the category have been completed. |
| `album`          | Album payload with tracks.                                         |

Important: `ordinalNumber` is what distinguishes chosen categories from unchosen categories. A game can have many albums while only some have been chosen. Unchosen albums should use `ordinalNumber = null`.

### Album and track objects

```json
{
    "id": "uuid",
    "name": "Album A",
    "customQuestion": "Album question",
    "tracks": [
        {
            "customAnswer": "Answer 1",
            "schedule": {}
        }
    ]
}
```

Track payloads are intentionally small in the current fixture API. Tests should not send obsolete song metadata fields.

| Field          | Meaning                                                                     |
| -------------- | --------------------------------------------------------------------------- |
| `customAnswer` | Answer text for the track.                                                  |
| `schedule`     | Schedule object if this track has already been scheduled, otherwise `null`. |

Audio files are not uploaded through this endpoint. E2E tests can reuse stable test audio or application defaults. The fixture should point the game state at deterministic tracks/schedules; it should not test audio storage.

### Schedule objects

```json
{
    "id": "uuid",
    "trackId": "uuid",
    "startedAt": "2026-06-01T12:00:00",
    "revealedAt": null,
    "ordinalNumber": 1,
    "interrupts": []
}
```

| Field           | Meaning                                                                        |
| --------------- | ------------------------------------------------------------------------------ |
| `id`            | Schedule UUID.                                                                 |
| `trackId`       | Track UUID associated with the schedule.                                       |
| `startedAt`     | Backend-local `LocalDateTime` when playback started, or `null` if not started. |
| `revealedAt`    | Backend-local `LocalDateTime` when answer was revealed, or `null`.             |
| `ordinalNumber` | Song order inside the picked category.                                         |
| `interrupts`    | Historical or ongoing interrupts for the schedule.                             |

For Stage-2 listening fixtures, at least one schedule should have `startedAt != null`. At most one schedule should have `startedAt != null` and `revealedAt == null`.

Do not generate timestamps with `new Date(...).toISOString().slice(0, 19)` if the backend expects local `LocalDateTime`. That turns a UTC instant into a fake local timestamp. Use local date-time formatting.

### Interrupt objects

```json
{
    "id": "uuid",
    "teamId": null,
    "arrivedAt": "2026-06-01T12:00:01",
    "resolvedAt": null,
    "correct": null,
    "score": null,
    "scenario": 4
}
```

| Field        | Meaning                                                                                 |
| ------------ | --------------------------------------------------------------------------------------- |
| `id`         | Interrupt UUID.                                                                         |
| `teamId`     | Team UUID for a team buzz, or `null` for a system pause/crash.                          |
| `arrivedAt`  | When the interrupt started. Required for every interrupt.                               |
| `resolvedAt` | When the interrupt was resolved, or `null` if still ongoing.                            |
| `correct`    | Team answer correctness after resolution. Only meaningful for resolved team interrupts. |
| `score`      | Team score after answering. Only meaningful for team interrupts.                        |
| `scenario`   | Previous/recoverable UI scenario for system interrupts.                                 |

Interrupt fixture rules are strict because invalid interrupt states create misleading browser tests:

- every interrupt must have `arrivedAt`;
- team interrupts must have `teamId`;
- system interrupts must have `teamId = null`;
- at most one ongoing team interrupt can exist;
- if an ongoing team interrupt and ongoing system interrupts coexist, the team interrupt must have arrived first;
- exactly one unresolved system interrupt should carry a valid scenario marker;
- valid recoverable system scenarios are `0`, `1`, `2`, and `4`;
- scenario `3` should not be used as a recoverable song substate;
- team interrupts should not carry `scenario`;
- when a team answer resolves a layered state, the team interrupt and layered system interrupts should resolve at the same `resolvedAt`.

### Example request: songs/listening room

```json
{
    "id": "7f8ef2e7-9adc-4f31-8f7e-6f8e5d2cf201",
    "roomCode": "TST1",
    "maxSongs": 2,
    "maxAlbums": 3,
    "stage": 2,
    "teams": [
        {
            "id": "0cf4d245-e90b-40db-a9ff-6671f33d8f0f",
            "buttonCode": "BTN-A",
            "name": "Team A",
            "image": "https://example.com/team-a.png"
        },
        {
            "id": "7e9e1af4-f91b-46a2-b0dd-07cb7c8e7f91",
            "buttonCode": "BTN-B",
            "name": "Team B",
            "image": "https://example.com/team-b.png"
        }
    ],
    "categories": [
        {
            "id": "db57930d-5418-4554-b6f9-df10333db873",
            "pickedByTeamId": "0cf4d245-e90b-40db-a9ff-6671f33d8f0f",
            "ordinalNumber": 1,
            "done": false,
            "album": {
                "id": "76b2e2de-8be8-43a4-94e2-37559d08bb5f",
                "name": "E2E Album 1",
                "customQuestion": "E2E Album Question",
                "tracks": [
                    {
                        "customAnswer": "E2E Answer 1",
                        "schedule": {
                            "id": "f3b6f82f-83e9-46d0-ad75-8468a63ee8ff",
                            "trackId": "a2ed9d43-86d5-42a2-b961-6d72bb66ea54",
                            "startedAt": "2026-06-01T12:00:00",
                            "revealedAt": null,
                            "ordinalNumber": 1,
                            "interrupts": []
                        }
                    }
                ]
            }
        }
    ]
}
```

### Response

Successful response:

```text
200 OK
```

### Error behavior

| Status                      | Meaning                                                                                                                                                  |
| --------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `400 Bad Request`           | Fixture payload is structurally invalid or violates validator rules.                                                                                     |
| `500 Internal Server Error` | Usually means fixture infrastructure failed: invalid persistence order, missing parent entity, foreign-key violation, schema mismatch, or cascade issue. |

A `500` from this endpoint should normally be treated as a test-infrastructure bug, not as an expected application outcome.

## DELETE /api/e2e/v1/game-fixtures/{roomCode}

Deletes a deterministic fixture room and dependent runtime state.

This endpoint is the cleanup pair for `POST /api/e2e/v1/game-fixtures`. It allows every destructive Playwright test to leave the E2E schema clean for the next test.

### Path parameters

| Name       | Type   | Meaning                         |
| ---------- | ------ | ------------------------------- |
| `roomCode` | string | The seeded room code to delete. |

Example:

```text
DELETE /api/e2e/v1/game-fixtures/TST1
```

### Response

Successful response:

```text
200 OK
```

# WebSocket reference

REST endpoints in this document may trigger WebSocket side-effects.

Lobby buzzer discovery also publishes the admin-only `button_clicked` WebSocket event; it is generated by the hardware adapter rather than by a REST endpoint.

The canonical WebSocket protocol documentation is:

```text
docs/developer-guide/websockets.md
```

That document contains:

- connection endpoint and slot rules
- welcome recovery snapshots
- runtime message catalog
- field explanations
- reconnect/disconnect behavior
- JSON schema contracts
- schema versioning rules
- protocol governance guidelines

---

## Song Editor

Base path: `/api/v1/song-editor`

| Method | Path                       | Purpose                                                | Success |
| ------ | -------------------------- | ------------------------------------------------------ | ------- |
| GET    | `/search?term=`            | Search songs across music providers                    | 200     |
| POST   | `/drafts`                  | Upload an MP3 (`file`) or import one (`url`)           | 201     |
| GET    | `/drafts/current`          | Get the ID of the current draft, to continue editing   | 200/204 |
| GET    | `/drafts/{draftId}`        | Play the draft, with HTTP Range support                | 200/206 |
| POST   | `/drafts/{draftId}/commit` | Crop the snippet and answer, and create the song       | 201     |
| DELETE | `/drafts/{draftId}`        | Discard the draft                                      | 204     |

Commit body, with offsets in seconds:

```json
{
  "authors": "Artist",
  "title": "Song",
  "snippet": { "startSeconds": 10.0, "endSeconds": 25.5 },
  "answer": { "startSeconds": 40.0, "endSeconds": 48.0 }
}
```

Search returns one list per provider: `youtubeResults`, `spotifyResults` and `appleMusicResults`. A
provider that failed or timed out is left out, while a provider that found nothing returns `[]`.
Results are cached for 15 minutes per provider and term. Failed searches are not cached.

`/drafts/current` returns the draft ID as a JSON string, or 204 when there is no draft. A new draft
replaces the previous one only if it is valid. A cancellation that arrives too late does not undo
this, even though the request returns 204.

Links are rejected with E002 until the providers are implemented, so drafts can only be created from a
`file` for now.

| Status | Code | When                                                                                     |
| -----: | ---- | ---------------------------------------------------------------------------------------- |
|    400 | E000 | Blank `term`, neither or both of `file` and `url`, missing song data or `X-Request-ID`   |
|    404 | E007 | The draft does not exist                                                                 |
|    413 | -    | The upload is larger than the Spring multipart limit                                     |
|    422 | E002 | Unsupported MP3 or link, invalid crop range or `X-Request-ID`, or the song already exists |
|    503 | E008 | Audio could not be read or stored                                                        |

A missing `term` or a malformed ID in the path returns the default Spring 400 body, without a code.

### Cancellation

Search and draft creation require an `X-Request-ID` header with a new UUIDv7, at most 30 seconds old.
`DELETE /api/v1/requests/{requestId}` cancels the request with that ID, even if it arrives first, and
returns 204. The cancelled request itself also returns 204.

---

## Games

Base path: `/api/v1/games`. Games are created through [`POST /api/v1/games`](#post-apiv1games).

| Method | Path                                  | Purpose                                              | Success |
| ------ | ------------------------------------- | ---------------------------------------------------- | ------- |
| GET    | `/`                                   | List finished or upcoming games                      | 200     |
| GET    | `/current`                            | Get the details of the ongoing game                  | 200/204 |
| GET    | `/{roomCode}`                         | Get game details                                     | 200     |
| PATCH  | `/{roomCode}`                         | Change `maxSongs` and `maxAlbums`, both optional     | 204     |
| DELETE | `/{roomCode}`                         | Delete the game. Its albums are kept                 | 204     |
| POST   | `/{roomCode}/start`                   | Start the game and open its lobby                    | 204     |
| POST   | `/{roomCode}/finish`                  | End the ongoing game early                           | 204     |
| POST   | `/{roomCode}/categories`              | Add an album (`albumId`). Returns the category ID    | 201     |
| DELETE | `/{roomCode}/categories/{categoryId}` | Remove an album                                      | 204     |

The `stage` of a game also tells its lifecycle state:

| State    | `stage`  | `startedAt` | Can be changed, deleted and started |
| -------- | -------- | ----------- | ----------------------------------- |
| Upcoming | -1       | null        | Yes                                 |
| Ongoing  | 0 to 2   | Set         | No                                  |
| Finished | 3        | Set         | No                                  |

Only one game can be ongoing at a time. It finishes when it reaches stage 3,
after its last album or through `/finish`, for which Admin and TV do not have to be connected.

`GET /api/v1/games` returns one page of finished games, the most recently started first, or of upcoming
games, the newest first. The ongoing game is not listed. All parameters are optional:

| Parameter  | Meaning                                                             |
| ---------- | ------------------------------------------------------------------- |
| `search`   | Part of the room code, ignoring case                                |
| `finished` | `true` (default) for finished games, `false` for upcoming ones      |
| `page`     | Page number, from 0 (default)                                       |
| `size`     | Page size, from 1 to 100, 20 by default                             |

```json
{
  "items": [
    {
      "code": "AKKU",
      "createdAt": "2026-12-28T15:29:04",
      "startedAt": "2026-12-29T18:30:00",
      "players": 4,
      "maxSongs": 10,
      "maxAlbums": 8,
      "pickedAlbums": 8
    }
  ],
  "page": 0,
  "size": 20,
  "total": 1
}
```

`createdAt` is null for games from before it was tracked, and `startedAt` for upcoming games. `players` is the
number of teams and `pickedAlbums` the number of picked albums.

Details response:

```json
{
  "code": "AKKU",
  "stage": 1,
  "createdAt": "2026-12-28T15:29:04",
  "startedAt": "2026-12-29T18:30:00",
  "finishedAt": null,
  "maxSongs": 10,
  "albums": {
    "max": 1,
    "picked": [],
    "notPicked": [
      {
        "id": "a6d91448-0344-464d-944b-d891de888ffc",
        "name": "Album",
        "image": "edf940fb-250d-4f5a-ad61-f1d4f254a435",
        "pickedByTeam": null,
        "ordinalNumber": null
      }
    ]
  },
  "scores": [],
  "startProblem": null
}
```

Albums have the same fields as in the Stage 1 `welcome` message: `id` is the category ID, and `image` the
album ID. `scores` is empty until the lobby closes. `createdAt` and `finishedAt` are null for games from
before they were tracked. The [album list](#albums) returns the albums that can be added.

A game can start if it has at least `maxAlbums` albums and every one of them has at least `maxSongs` songs.
`startProblem` describes what is missing, for example `Albums with less than 2 songs: [Short]`. It is null if
nothing is, or if the game was already started. It does not consider whether another game is ongoing.

| Status | Code | When                                                                                   |
| -----: | ---- | -------------------------------------------------------------------------------------- |
|    400 | E000 | An album ID is missing                                                                 |
|    404 | E001 | The game, album or category does not exist, or the album was deleted                   |
|    409 | E003 | The game was already started, another game is ongoing, or the game to finish is not   |
|    422 | E002 | A parameter is not positive, `page` or `size` is out of range, an album is repeated, the category belongs to another game, or the game cannot start |
|    423 | E010 | Another request is already changing the game                                           |

A malformed ID, page or size returns the default Spring 400 body, without a code.

---

## Songs

Base path: `/api/v1/songs`. New songs are created through the [song editor](#song-editor).

| Method | Path        | Purpose                                         | Success |
| ------ | ----------- | ----------------------------------------------- | ------- |
| GET    | `/`         | List songs                                      | 200     |
| GET    | `/{songId}` | Get the metadata and the first page of albums   | 200     |
| PATCH  | `/{songId}` | Replace `authors` and `title`, both required    | 204     |
| DELETE | `/{songId}` | Delete the song and remove it from its albums   | 204     |

`GET /api/v1/songs` returns one page of songs, sorted by title. All parameters are optional:

| Parameter    | Meaning                                                                  |
| ------------ | ------------------------------------------------------------------------ |
| `search`     | Part of the authors or title, ignoring case                              |
| `inAlbum`    | Only songs in this album. Adds `trackId` and, if given, `customAnswer`   |
| `notInAlbum` | Only songs that are not in this album                                    |
| `page`       | Page number, from 0 (default)                                            |
| `size`       | Page size, from 1 to 100, 20 by default                                  |

```json
{
  "items": [
    {
      "id": "746d47f0-1f98-4ac5-8f02-7fe420bc1f5a",
      "authors": "Artist",
      "title": "Song",
      "trackId": "0b0a4f0e-7f0e-4c39-9a54-3a8f5c1f6c1d",
      "customAnswer": "Answer"
    }
  ],
  "page": 0,
  "size": 20,
  "total": 1
}
```

`total` counts the results on all pages. Null fields are omitted from song previews. An unknown album ID
is not an error: it matches nothing, or excludes nothing. `trackId` identifies the song in the album
when [changing tracks](#tracks).

Details response:

```json
{
  "id": "746d47f0-1f98-4ac5-8f02-7fe420bc1f5a",
  "authors": "Artist",
  "title": "Song",
  "changedAt": "2026-12-28T15:29:04",
  "albums": {
    "items": [
      {
        "id": "edf940fb-250d-4f5a-ad61-f1d4f254a435",
        "name": "Album",
        "songCount": 1,
        "trackId": "0b0a4f0e-7f0e-4c39-9a54-3a8f5c1f6c1d",
        "customAnswer": "Answer"
      }
    ],
    "page": 0,
    "size": 20,
    "total": 1
  }
}
```

`albums` is the first page of [`GET /api/v1/albums?withSong=`](#albums), which also returns the other
pages.

`changedAt` is server time without a time zone. It is null for songs created before it was tracked.

Deleted songs are kept in the database together with their MP3s, so games that already scheduled them
still play them. New categories no longer pick them.

| Status | Code | When                                       |
| -----: | ---- | ------------------------------------------ |
|    400 | E000 | `authors` or `title` is missing or blank   |
|    404 | E001 | The song does not exist or was deleted     |
|    422 | E002 | `page` or `size` is out of range           |

A malformed ID, page or size returns the default Spring 400 body, without a code.

---

## Albums

Base path: `/api/v1/albums`. Their songs are changed through [tracks](#tracks).

| Method | Path         | Purpose                                                      | Success |
| ------ | ------------ | ------------------------------------------------------------ | ------- |
| GET    | `/`          | List albums                                                  | 200     |
| GET    | `/{albumId}` | Get the metadata and the first page of songs                 | 200     |
| POST   | `/`          | Create an album. Returns its ID as a JSON string             | 201     |
| PATCH  | `/{albumId}` | Replace the name and custom question                         | 204     |
| DELETE | `/{albumId}` | Delete the album and remove its songs from it                | 204     |

`GET /api/v1/albums` returns one page of albums, sorted by name. It works like the
[song list](#songs), with `withSong` and `withoutSong` instead of the album filters. `search` matches
the album name. Items have `id`, `name`, `songCount` (the number of songs in the album), and
`customQuestion` if one is set. With `withSong` they also have the `trackId` and, if given, the
`customAnswer` of that song. Null fields are omitted from album previews.

Details response:

```json
{
  "id": "edf940fb-250d-4f5a-ad61-f1d4f254a435",
  "name": "Album",
  "customQuestion": null,
  "changedAt": "2026-12-29T18:30:00",
  "songs": {
    "items": [
      {
        "id": "746d47f0-1f98-4ac5-8f02-7fe420bc1f5a",
        "authors": "Artist",
        "title": "Song",
        "trackId": "0b0a4f0e-7f0e-4c39-9a54-3a8f5c1f6c1d",
        "customAnswer": "Answer"
      }
    ],
    "page": 0,
    "size": 20,
    "total": 1
  }
}
```

`songs` is the first page of [`GET /api/v1/songs?inAlbum=`](#songs), which also returns the other pages.
`changedAt` is null for albums created before it was tracked.

POST and PATCH take the same body. Only `name` is required:

```json
{ "name": "Album", "customQuestion": "Who sings this?", "removeCustomAnswers": false }
```

A missing or blank `customQuestion` means that the default question is used. Changing the question keeps
the custom answers, unless `removeCustomAnswers` is true and the album has no custom question afterwards.

Deleted albums are kept in the database, so games that already scheduled their songs still play them.

| Status | Code | When                                       |
| -----: | ---- | ------------------------------------------ |
|    400 | E000 | `name` is missing or blank                 |
|    404 | E001 | The album does not exist or was deleted    |
|    422 | E002 | `page` or `size` is out of range           |

A malformed ID, page or size returns the default Spring 400 body, without a code.

---

## Tracks

A track is a song in an album. `PATCH /api/v1/tracks` applies a list of changes and returns 204. Either all
of them are applied or none:

```json
[
  { "action": "ADD", "albumId": "...", "songId": "...", "customAnswer": "Answer" },
  { "action": "UPDATE", "trackId": "...", "customAnswer": null },
  { "action": "REMOVE", "trackId": "..." }
]
```

The [song](#songs) and [album](#albums) lists return the `trackId` of songs that are in an album.

| Action   | Song is in the album        | Song was removed or never added            |
| -------- | --------------------------- | ------------------------------------------ |
| `ADD`    | Does nothing                | Adds it with the given `customAnswer`      |
| `UPDATE` | Replaces the custom answer  | E001                                       |
| `REMOVE` | Removes it                  | Does nothing, or E001 for an unknown track |

A missing or blank `customAnswer` means that the authors and title are shown. Adding a removed song again
does not bring back its old custom answer. Every change that has an effect updates `changedAt` of the
album and the song.

| Status | Code | When                                                                                 |
| -----: | ---- | ------------------------------------------------------------------------------------ |
|    400 | E000 | The list is empty, or an action or an ID it needs is missing                         |
|    404 | E001 | An album, song or track does not exist, or an album, song or updated track was deleted |
|    422 | E002 | The same song is changed more than once in one album, by track ID or album and song ID |

An unknown action or a malformed ID returns the default Spring 400 body, without a code.
