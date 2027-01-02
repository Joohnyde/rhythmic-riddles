# Database Scripts (root/db)

This folder contains the PostgreSQL scripts used to initialize the RhythmicRiddles/Cestereg database.

Execution order:

1. `db_00_create_db.sql` (template: `db_00_create_db.sql.example`) — create role + database and set privileges
2. `db_01_create_schema.sql` — base schema: tables, foreign keys, intrinsic constraints/indexes, extensions
3. `db_02_set_table_ownership.sql` — normalize ownership (excluding extension-owned objects)
4. `db_03_fill_tables_with_initial_data.sql` — baseline seed data (idempotent)
5. `db_04_add_runtime_invariants.sql` — additional runtime integrity rules introduced during foundation work

## Current script ownership

Base structural constraints belong in `db_01`; upgrade-only runtime rules belong in
`db_04`. The idempotent partial `uq_playback_delay_open` index is the deliberate
exception: bootstrap creates it for fresh databases, while `db_04` also supplies it
for older databases that have the table but not the invariant.

`db_01_create_schema.sql` owns the base schema. Rules that are intrinsic to the base identity/shape of a table belong there. In particular, `game.code` is unique in `db_01`; `db_04` must not create a second room-code uniqueness index/constraint.

`db_04_add_runtime_invariants.sql` owns the additional runtime invariants that were introduced separately during the Foundation milestone, such as:

- unique picked-category ordinals and albums within one game;
- at most one ongoing game, and a start (`started_at`) for exactly the games that were started;
- at most one unresolved team answer for one schedule while still allowing nested system interrupts;
- scalar game-state checks such as valid stage and positive configured limits.

Cross-room ownership remains an application invariant rather than a composite-FK schema design. Supported service write paths validate that externally supplied team/category/schedule/interrupt identifiers belong to the requested room.

## Pre-release versus released scripts

Until the first customer release, these scripts are still part of the evolving baseline and may be corrected in place when that produces the clearest current schema.

Once a script has shipped in the first customer release, treat it as frozen history: do not edit already-released SQL scripts to describe a later schema. A later database change should be introduced through a proper migration/versioning mechanism so an existing installation can move forward without losing data.

The current packaged embedded-database bootstrap is intentionally still a **run-once initializer**. It writes `.cestereg_sql_done` and skips SQL on later starts. Therefore a future packaged application version that requires a database change will need a migration mechanism before that upgrade can be supported safely. That work is deferred until after the first release; it is not implemented or tested by the current DB integration layer.

When upgrade support is introduced, evaluate a small plain-SQL migration tool rather than building a custom framework first. `Flyway Community` is the natural first candidate for the Java/Spring application because it tracks applied SQL migrations and checksums in a schema-history table. `dbmate` is a lightweight alternative if a standalone, framework-agnostic single binary is preferred. No tool choice is committed yet.

## Playback attempt ordering

The nullable `playback_delay.client_attempt_at` column holds the TV's Unix-millisecond
registration timestamp. The backend compares the maximum accepted timestamp across
**open and acknowledged** delay rows, so an older request cannot reopen a closed interval.
The composite `idx_playback_delay_attempt` index supports latest-attempt lookup. Both
`db_01` and `db_04` install the column/index idempotently for fresh and existing
pre-release databases. If an existing packaged database has the run-once initialization
marker, apply `db_04` manually before starting a backend expecting the new column. Keep `sent_at` as backend receipt time; it is not the client clock.

## Change tracking and soft deletion

`album`, `song` and `track` have a `deleted` flag, and `album` and `song` a `changed_at` time.
`db_01` adds these columns to fresh and existing databases. If an existing packaged database has the
run-once initialization marker, apply `db_01` manually before starting a backend that expects them.

## Game lifecycle

`game.stage` is -1 until the game is started, 0 to 2 while it is ongoing and 3 once it has finished.
`started_at` is the start and empty before it. Only one game can be ongoing, enforced by `uq_game_ongoing` in
`db_04`.

Older databases call the start `date`. `db_01` renames the column and keeps its values. They can also contain
several unfinished games. `db_04` keeps the most recent one ongoing. Others go back to not started if they were
still in the lobby, with their old start as `created_at`, and count as finished otherwise. No game is deleted.
If an existing packaged database has the run-once initialization marker, apply `db_01` and then `db_04` manually
before starting a backend that expects this. `db_04` fails if a game contains the same album twice, so remove the
duplicate categories first.

The `e2e` schema has no `uq_game_ongoing`, because its tests seed several rooms at once. The
`setup-e2e-schema` scripts remove it.

## Unique tracks

An album contains a song at most once, enforced by `uq_track_album_song` in `db_01`. Older databases
can contain duplicates, so `db_01` first keeps one track per album and song, preferably one that is
not deleted and has a custom answer, and moves the schedules of the others to it. If the duplicates
had different custom answers, only the answer of the kept track survives, so past games that played
another one show that answer too. An `e2e` schema
created before this needs a clean run (`-De2e.clean=true`) after `db_01` was applied.

## Playback-delay column compatibility

The current pre-release schema stores playback-delay timestamps only, without the
old derived `delay` number. `CREATE TABLE IF NOT EXISTS` does not remove a column
from a previously initialized database. If upgrading a local developer database
created with the earlier definition, inspect the state and run:

```sql
ALTER TABLE public.playback_delay
  DROP CONSTRAINT IF EXISTS ck_playback_delay_nonnegative;
ALTER TABLE public.playback_delay DROP COLUMN IF EXISTS delay;
```

Do not silently delete playback history. This manual correction is appropriate
for the evolving pre-release database, not a packaged production migration.

## Test bootstrap

Database integration tests intentionally initialize their ephemeral PostgreSQL database with:

1. `db_01_create_schema.sql`
2. `db_04_add_runtime_invariants.sql`

They do **not** execute `db_03_fill_tables_with_initial_data.sql`; tests seed only the rows required by each scenario through `QuizPersistenceFixture`. The packaged `psql` runner, first-run marker, and installer/update behavior remain release/package-test concerns.

⚠️ **Security:** `db_00_create_db.sql` contains credentials. Keep the repository version as a template (`change_me`) and inject real secrets through the release/deployment configuration.
