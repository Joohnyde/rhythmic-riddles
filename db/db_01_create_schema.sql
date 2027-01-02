-- =====================================================================
-- RhythmicRiddles - Idempotent schema bootstrap (PostgreSQL)
-- Safe to run multiple times. Only removes duplicate tracks.
--
-- Notes:
-- - This is a schema file (tables/constraints/indexes/extensions).
-- - It assumes you're connected to the target database already.
-- - For patching/upgrades with data backfills, use separate patch scripts.
-- =====================================================================
-- Make sure we operate in public schema by default
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SET check_function_bodies = false;
SET client_min_messages = warning;
SET row_security = off;
SET search_path = public;
-- ------------------------------------------------------------
-- Extensions
-- ------------------------------------------------------------
CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
COMMENT ON EXTENSION "uuid-ossp" IS 'generate universally unique identifiers (UUIDs)';

-- ------------------------------------------------------------
-- Tables (CREATE TABLE IF NOT EXISTS is idempotent)
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.album (
    id uuid NOT NULL,
    name character varying NOT NULL,
    custom_question character varying,
    changed_at timestamp without time zone,
    deleted boolean DEFAULT false NOT NULL
);

CREATE TABLE IF NOT EXISTS public.game (
    id uuid NOT NULL,
    started_at timestamp without time zone,
    stage integer DEFAULT -1 CONSTRAINT game_status_not_null NOT NULL,
    max_songs integer DEFAULT 10 NOT NULL,
    max_albums integer DEFAULT 10 NOT NULL,
    code character varying(4),
    password_hash character varying(128),
    created_at timestamp without time zone,
    finished_at timestamp without time zone
);
CREATE TABLE IF NOT EXISTS public.song (
    id uuid NOT NULL,
    authors character varying,
    name character varying,
    snippet_duration double precision,
    answer_duration double precision,
    changed_at timestamp without time zone,
    deleted boolean DEFAULT false NOT NULL
);

CREATE TABLE IF NOT EXISTS public.team (
    id uuid NOT NULL,
    button_code text,
    game_id uuid,
    name character varying,
    image character varying
);

CREATE TABLE IF NOT EXISTS public.track (
    id uuid NOT NULL,
    album_id uuid,
    song_id uuid,
    custom_answer character varying,
    deleted boolean DEFAULT false NOT NULL
);
CREATE TABLE IF NOT EXISTS public.category (
    id uuid NOT NULL,
    album_id uuid NOT NULL,
    game_id uuid NOT NULL,
    picked_by_team_id uuid,
    ordinal_number integer,
    is_done boolean
);

CREATE TABLE IF NOT EXISTS public.schedule (
    id uuid NOT NULL,
    ordinal_number integer,
    track_id uuid,
    started_at timestamp without time zone,
    revealed_at timestamp without time zone,
    category_id uuid
);

CREATE TABLE IF NOT EXISTS public.interrupt (
    id uuid NOT NULL,
    schedule_id uuid,
    arrived_at timestamp without time zone,
    resolved_at timestamp without time zone,
    is_correct boolean,
    score_or_scenario_id integer,
    team_id uuid
);

CREATE TABLE IF NOT EXISTS public.playback_delay (
    id uuid NOT NULL,
    schedule_id uuid NOT NULL,
    sent_at timestamp without time zone NOT NULL,
    acknowledged_at timestamp without time zone,
    client_attempt_at bigint
);

-- CREATE TABLE IF NOT EXISTS does not change tables that already exist
ALTER TABLE public.album
  ADD COLUMN IF NOT EXISTS changed_at timestamp without time zone,
  ADD COLUMN IF NOT EXISTS deleted boolean DEFAULT false NOT NULL;
ALTER TABLE public.song
  ADD COLUMN IF NOT EXISTS changed_at timestamp without time zone,
  ADD COLUMN IF NOT EXISTS deleted boolean DEFAULT false NOT NULL;
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'game' AND column_name = 'date'
  ) THEN
    ALTER TABLE public.game RENAME COLUMN date TO started_at;
  END IF;
END $$;
ALTER TABLE public.game
  ADD COLUMN IF NOT EXISTS created_at timestamp without time zone,
  ADD COLUMN IF NOT EXISTS finished_at timestamp without time zone,
  ALTER COLUMN started_at DROP NOT NULL,
  ALTER COLUMN stage SET DEFAULT -1;
ALTER TABLE public.track
  ADD COLUMN IF NOT EXISTS deleted boolean DEFAULT false NOT NULL;

-- ------------------------------------------------------------
-- Duplicate tracks (older databases could contain a song twice in one album)
-- ------------------------------------------------------------
-- Games must keep their scheduled songs, so schedules move to the kept track first
WITH ranked AS (
  SELECT id, FIRST_VALUE(id) OVER (PARTITION BY album_id, song_id ORDER BY deleted, custom_answer IS NULL, id) AS kept_id
  FROM public.track
  WHERE album_id IS NOT NULL AND song_id IS NOT NULL
)
UPDATE public.schedule s SET track_id = r.kept_id
FROM ranked r WHERE s.track_id = r.id AND r.id <> r.kept_id;

WITH ranked AS (
  SELECT id, ROW_NUMBER() OVER (PARTITION BY album_id, song_id ORDER BY deleted, custom_answer IS NULL, id) AS position
  FROM public.track
  WHERE album_id IS NOT NULL AND song_id IS NOT NULL
)
DELETE FROM public.track t USING ranked r WHERE t.id = r.id AND r.position > 1;

-- ------------------------------------------------------------
-- Primary keys (guarded by constraint name)
-- ------------------------------------------------------------
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'album_pkey') THEN
    ALTER TABLE ONLY public.album
      ADD CONSTRAINT album_pkey PRIMARY KEY (id);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'game_pkey') THEN
    ALTER TABLE ONLY public.game
      ADD CONSTRAINT game_pkey PRIMARY KEY (id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'song_pkey') THEN
    ALTER TABLE ONLY public.song
      ADD CONSTRAINT song_pkey PRIMARY KEY (id);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'team_pkey') THEN
    ALTER TABLE ONLY public.team
      ADD CONSTRAINT team_pkey PRIMARY KEY (id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'track_pkey') THEN
    ALTER TABLE ONLY public.track
      ADD CONSTRAINT track_pkey PRIMARY KEY (id);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'category_pkey') THEN
    ALTER TABLE ONLY public.category
      ADD CONSTRAINT category_pkey PRIMARY KEY (id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'schedule_pkey') THEN
    ALTER TABLE ONLY public.schedule
      ADD CONSTRAINT schedule_pkey PRIMARY KEY (id);
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'interrupt_pkey') THEN
    ALTER TABLE ONLY public.interrupt
      ADD CONSTRAINT interrupt_pkey PRIMARY KEY (id);
  END IF;


  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'playback_delay_pkey') THEN
    ALTER TABLE ONLY public.playback_delay
      ADD CONSTRAINT playback_delay_pkey PRIMARY KEY (id);
  END IF;
END $$;
-- ------------------------------------------------------------
-- Indexes (idempotent on modern Postgres)
-- ------------------------------------------------------------

CREATE INDEX IF NOT EXISTS idx_interrupt_schedule_arrived_time
  ON public.interrupt USING btree (schedule_id, arrived_at DESC);

CREATE INDEX IF NOT EXISTS idx_interrupt_team_schedule
  ON public.interrupt USING btree (team_id, schedule_id);

CREATE UNIQUE INDEX IF NOT EXISTS uq_team_button_code
  ON public.team USING btree (game_id, button_code);

CREATE UNIQUE INDEX IF NOT EXISTS uq_game_code
  ON public.game USING btree (code);

CREATE UNIQUE INDEX IF NOT EXISTS uq_track_album_song
  ON public.track USING btree (album_id, song_id);

CREATE INDEX IF NOT EXISTS idx_track_song
  ON public.track USING btree (song_id);

CREATE INDEX IF NOT EXISTS idx_game_active_date
    ON game (started_at DESC)
    WHERE stage != 3;

CREATE INDEX IF NOT EXISTS interrupt_index_arrived_desc
  ON public.interrupt USING btree (arrived_at DESC) WITH (deduplicate_items='true');

CREATE INDEX IF NOT EXISTS idx_playback_delay_schedule
    ON public.playback_delay USING btree (schedule_id, sent_at);

CREATE INDEX IF NOT EXISTS idx_playback_delay_attempt
    ON public.playback_delay USING btree (schedule_id, client_attempt_at DESC NULLS LAST, sent_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_playback_delay_open
    ON public.playback_delay USING btree (schedule_id)
    WHERE acknowledged_at IS NULL;

-- ------------------------------------------------------------
-- Foreign keys (guarded by constraint name)
-- ------------------------------------------------------------
DO $$
BEGIN
  -- team -> game
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_team_game') THEN
    ALTER TABLE ONLY public.team
      ADD CONSTRAINT fk_team_game FOREIGN KEY (game_id) REFERENCES public.game(id) ON DELETE CASCADE;
  END IF;

  -- track -> album, song
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_track_album') THEN
    ALTER TABLE ONLY public.track
      ADD CONSTRAINT fk_track_album FOREIGN KEY (album_id) REFERENCES public.album(id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_track_song') THEN
    ALTER TABLE ONLY public.track
      ADD CONSTRAINT fk_track_song FOREIGN KEY (song_id) REFERENCES public.song(id);
  END IF;

  -- category -> album, game, team
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_category_album') THEN
    ALTER TABLE ONLY public.category
      ADD CONSTRAINT fk_category_album FOREIGN KEY (album_id) REFERENCES public.album(id);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_category_game') THEN
    ALTER TABLE ONLY public.category
      ADD CONSTRAINT fk_category_game FOREIGN KEY (game_id) REFERENCES public.game(id) ON DELETE CASCADE;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_category_team') THEN
    ALTER TABLE ONLY public.category
      ADD CONSTRAINT fk_category_team FOREIGN KEY (picked_by_team_id) REFERENCES public.team(id);
  END IF;
  -- schedule -> category, track
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_schedule_category') THEN
    ALTER TABLE ONLY public.schedule
      ADD CONSTRAINT fk_schedule_category FOREIGN KEY (category_id) REFERENCES public.category(id) ON DELETE CASCADE;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_schedule_track') THEN
    ALTER TABLE ONLY public.schedule
      ADD CONSTRAINT fk_schedule_track FOREIGN KEY (track_id) REFERENCES public.track(id);
  END IF;
  -- interrupt -> schedule, team
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_interrupt_schedule') THEN
    ALTER TABLE ONLY public.interrupt
      ADD CONSTRAINT fk_interrupt_schedule FOREIGN KEY (schedule_id) REFERENCES public.schedule(id) ON DELETE CASCADE;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_interrupt_team') THEN
    ALTER TABLE ONLY public.interrupt
      ADD CONSTRAINT fk_interrupt_team FOREIGN KEY (team_id) REFERENCES public.team(id) ON DELETE CASCADE;
  END IF;
  -- playback_delay -> schedule
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_playback_delay_schedule') THEN
    ALTER TABLE ONLY public.playback_delay
      ADD CONSTRAINT fk_playback_delay_schedule FOREIGN KEY (schedule_id) REFERENCES public.schedule(id) ON DELETE CASCADE;
  END IF;
END $$;

-- ------------------------------------------------------------
-- Done
-- ------------------------------------------------------------
-- You can add a lightweight sanity check if you want:
-- SELECT 'schema_ok' AS status;
