-- =====================================================================
-- RhythmicRiddles - Runtime integrity invariants
--
-- Upgrade patch for databases created before these invariants were part
-- of db_01_create_schema.sql. Safe to run multiple times.
--
-- The script intentionally fails if existing data already violates one
-- of the invariants. Resolve that data first instead of silently dropping
-- or rewriting live game state. The only exception are unfinished games,
-- because older versions did not limit them (see below).
-- =====================================================================
SET search_path = public;

-- Picked categories have a unique progression ordinal within a game.
-- NULL ordinals remain allowed for categories that have not been picked.
CREATE UNIQUE INDEX IF NOT EXISTS uq_category_game_ordinal
  ON public.category USING btree (game_id, ordinal_number)
  WHERE ordinal_number IS NOT NULL;

-- At most one team can actively answer a schedule at a time.
-- System pauses are intentionally excluded so they can nest around a team answer.
CREATE UNIQUE INDEX IF NOT EXISTS uq_interrupt_schedule_active_team
  ON public.interrupt USING btree (schedule_id)
  WHERE team_id IS NOT NULL AND resolved_at IS NULL;

-- A game contains an album at most once.
CREATE UNIQUE INDEX IF NOT EXISTS uq_category_game_album
  ON public.category USING btree (game_id, album_id);

-- Core persisted game-state checks.
-- ck_game_stage is replaced, because older databases do not allow stage -1 (not started).
ALTER TABLE public.game DROP CONSTRAINT IF EXISTS ck_game_stage;
ALTER TABLE public.game
  ADD CONSTRAINT ck_game_stage CHECK (stage BETWEEN -1 AND 3);

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_game_positive_limits') THEN
    ALTER TABLE public.game
      ADD CONSTRAINT ck_game_positive_limits CHECK (max_songs > 0 AND max_albums > 0);
  END IF;
END $$;

-- Older databases can contain several unfinished games. The most recent one stays ongoing.
-- Others go back to not started if they never left the lobby, and count as finished otherwise.
WITH ranked AS (
  SELECT id, ROW_NUMBER() OVER (ORDER BY date DESC, id) AS position
  FROM public.game
  WHERE stage BETWEEN 0 AND 2
)
UPDATE public.game g SET
  stage = CASE WHEN g.stage = 0 THEN -1 ELSE 3 END,
  created_at = CASE WHEN g.stage = 0 THEN COALESCE(g.created_at, g.date) ELSE g.created_at END,
  date = CASE WHEN g.stage = 0 THEN NULL ELSE g.date END
FROM ranked r WHERE g.id = r.id AND r.position > 1;

-- The date of a game is its start, so exactly the games that were not started have none.
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_game_started_date') THEN
    ALTER TABLE public.game
      ADD CONSTRAINT ck_game_started_date CHECK ((stage = -1) = (date IS NULL));
  END IF;
END $$;

-- At most one game can be ongoing at a time.
CREATE UNIQUE INDEX IF NOT EXISTS uq_game_ongoing
  ON public.game USING btree ((true))
  WHERE stage BETWEEN 0 AND 2;

-- Playback waiting invariant for databases upgraded from an earlier schema.
-- Run db_01_create_schema.sql first so the playback_delay table exists.
CREATE UNIQUE INDEX IF NOT EXISTS uq_playback_delay_open
  ON public.playback_delay USING btree (schedule_id)
  WHERE acknowledged_at IS NULL;


-- Client-generated millisecond timestamp orders TV playback registrations.
-- Nullable for playback history created before this field existed.
CREATE INDEX IF NOT EXISTS idx_playback_delay_attempt
  ON public.playback_delay USING btree (schedule_id, client_attempt_at DESC NULLS LAST, sent_at DESC);
