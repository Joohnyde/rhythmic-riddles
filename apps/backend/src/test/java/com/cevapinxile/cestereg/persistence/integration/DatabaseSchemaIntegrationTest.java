package com.cevapinxile.cestereg.persistence.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.persistence.integration.support.EmbeddedPostgresTestDatabase;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.ProductionSchemaSql;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

class DatabaseSchemaIntegrationTest extends PostgresJpaIntegrationTest {

  @Autowired private JdbcTemplate jdbc;

  private QuizPersistenceFixture fixture;

  @BeforeEach
  void setUp() {
    fixture = new QuizPersistenceFixture(jdbc);
  }

  @Test
  void databaseInitializerAppliesBaseSchemaAndRuntimeInvariants() {
    assertEquals(
        List.of("db_01_create_schema.sql", "db_04_add_runtime_invariants.sql"),
        EmbeddedPostgresTestDatabase.initializerScripts());

    assertEquals(
        4,
        jdbc.queryForObject(
            """
            SELECT COUNT(*)
            FROM pg_indexes
            WHERE schemaname = 'public'
              AND indexname IN (
                'uq_category_game_ordinal',
                'uq_category_game_album',
                'uq_game_ongoing',
                'uq_interrupt_schedule_active_team'
              )
            """,
            Integer.class));
    assertEquals(
        3,
        jdbc.queryForObject(
            """
            SELECT COUNT(*)
            FROM pg_constraint
            WHERE conname IN ('ck_game_stage', 'ck_game_positive_limits', 'ck_game_started_date')
            """,
            Integer.class));
  }

  @Test
  void playbackDelayIndexesAndForeignKeyAreInstalled() {
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.columns "
                + "WHERE table_schema = 'public' AND table_name = 'playback_delay' "
                + "AND column_name = 'client_attempt_at' AND data_type = 'bigint'",
            Integer.class));
    assertEquals(
        3,
        jdbc.queryForObject(
            """
            SELECT COUNT(*) FROM pg_indexes
            WHERE schemaname = 'public'
              AND indexname IN ('idx_playback_delay_schedule', 'idx_playback_delay_attempt', 'uq_playback_delay_open')
            """,
            Integer.class));
    assertEquals(
        1,
        jdbc.queryForObject(
            """
            SELECT COUNT(*) FROM pg_constraint
            WHERE conname = 'fk_playback_delay_schedule'
              AND contype = 'f'
            """,
            Integer.class));
  }

  @Test
  void schemaBootstrapCanBeReappliedWithoutDestroyingExistingData() {
    final UUID gameId = fixture.game("IDEM", 2, 2, 1);
    final UUID teamId = fixture.team(gameId, "Persistent Team", "team.png");
    final UUID albumId = fixture.album("Persistent Album");
    final UUID songId = fixture.song("Artist", "Persistent Song", 20.0, 8.0);
    final UUID trackId = fixture.track(albumId, songId, null);
    final UUID categoryId = fixture.category(gameId, albumId, teamId, 1, false);
    final UUID scheduleId =
        fixture.schedule(categoryId, trackId, 1, LocalDateTime.of(2026, 2, 8, 20, 0), null);
    final UUID interruptId =
        fixture.interrupt(
            scheduleId, teamId, LocalDateTime.of(2026, 2, 8, 20, 0, 2), null, null, null);

    executeProductionSql("db_01_create_schema.sql");
    executeProductionSql("db_04_add_runtime_invariants.sql");

    assertEquals(1, count("game", gameId));
    assertEquals(1, count("team", teamId));
    assertEquals(1, count("album", albumId));
    assertEquals(1, count("song", songId));
    assertEquals(1, count("track", trackId));
    assertEquals(1, count("category", categoryId));
    assertEquals(1, count("schedule", scheduleId));
    assertEquals(1, count("interrupt", interruptId));
  }

  @Test
  void schemaScriptAddsDeletionColumnsToOlderDatabases() {
    final UUID songId = fixture.song("Artist", "Older Song", 20.0, 8.0);
    jdbc.execute("ALTER TABLE song DROP COLUMN changed_at, DROP COLUMN deleted");
    jdbc.execute("ALTER TABLE album DROP COLUMN changed_at, DROP COLUMN deleted");
    jdbc.execute("ALTER TABLE track DROP COLUMN deleted");

    executeProductionSql("db_01_create_schema.sql");

    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM song WHERE id = ? AND NOT deleted AND changed_at IS NULL",
            Integer.class,
            songId));
    assertEquals(
        5,
        jdbc.queryForObject(
            """
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name IN ('album', 'song', 'track')
              AND column_name IN ('changed_at', 'deleted')
            """,
            Integer.class));
  }

  @Test
  void schemaScriptMergesDuplicateTracksOfOlderDatabases() {
    jdbc.execute("DROP INDEX uq_track_album_song");
    final UUID albumId = fixture.album("Album");
    final UUID songId = fixture.song("Artist", "Song", 20.0, 8.0);
    final UUID deletedTrackId = fixture.track(albumId, songId, null);
    final UUID keptTrackId = fixture.track(albumId, songId, "Answer");
    final UUID firstTrackId = new UUID(0, 1);
    jdbc.update(
        "INSERT INTO track (id, album_id, song_id) VALUES (?, ?, ?)",
        firstTrackId,
        albumId,
        songId);
    final UUID otherTrackId =
        fixture.track(albumId, fixture.song("Artist", "Other song", 20.0, 8.0), null);
    jdbc.update("UPDATE track SET deleted = true WHERE id = ?", deletedTrackId);
    final UUID categoryId =
        fixture.category(fixture.game("DUPL", 2, 2, 1), albumId, null, 1, false);
    final UUID movedScheduleId = fixture.schedule(categoryId, deletedTrackId, 1, null, null);
    final UUID otherScheduleId = fixture.schedule(categoryId, otherTrackId, 2, null, null);

    executeProductionSql("db_01_create_schema.sql");
    executeProductionSql("db_01_create_schema.sql");

    assertEquals(0, count("track", deletedTrackId));
    assertEquals(0, count("track", firstTrackId));
    assertEquals(
        "Answer",
        jdbc.queryForObject(
            "SELECT custom_answer FROM track WHERE id = ?", String.class, keptTrackId));
    assertEquals(keptTrackId, scheduledTrack(movedScheduleId));
    assertEquals(otherTrackId, scheduledTrack(otherScheduleId));
    jdbc.update("UPDATE track SET deleted = true WHERE id = ?", keptTrackId);
    assertThrows(DataIntegrityViolationException.class, () -> fixture.track(albumId, songId, null));
  }

  @Test
  void databaseRejectsDuplicateRoomCodes() {
    fixture.game("DUPE", 0, 3, 2);

    assertThrows(DataIntegrityViolationException.class, () -> fixture.game("DUPE", 0, 3, 2));
  }

  @Test
  void databaseRejectsSecondOngoingGame() {
    fixture.game("ONGO", 2, 3, 2);
    fixture.game("FIN1", 3, 3, 2);
    fixture.game("FIN2", 3, 3, 2);
    fixture.upcomingGame("UPC1", 3, 2);
    fixture.upcomingGame("UPC2", 3, 2);

    assertThrows(DataIntegrityViolationException.class, () -> fixture.game("SECO", 0, 3, 2));
  }

  @Test
  void databaseRejectsSameAlbumTwiceInOneGame() {
    final UUID gameId = fixture.upcomingGame("UPCO", 3, 2);
    final UUID albumId = fixture.album("Album");
    fixture.category(gameId, albumId, null, null, null);

    assertThrows(
        DataIntegrityViolationException.class,
        () -> fixture.category(gameId, albumId, null, null, null));
  }

  @Test
  void databaseRejectsOngoingGameWithoutStart() {
    final UUID gameId = fixture.upcomingGame("UPCO", 3, 2);

    assertThrows(
        DataIntegrityViolationException.class,
        () -> jdbc.update("UPDATE game SET stage = 0 WHERE id = ?", gameId));
  }

  @Test
  void schemaScriptsKeepOnlyTheLastUnfinishedGameOfOlderDatabasesOngoing() {
    jdbc.execute("DROP INDEX uq_game_ongoing");
    jdbc.execute("ALTER TABLE game DROP CONSTRAINT ck_game_started_date");
    jdbc.execute("ALTER TABLE game DROP CONSTRAINT ck_game_stage");
    jdbc.execute("ALTER TABLE game ADD CONSTRAINT ck_game_stage CHECK (stage BETWEEN 0 AND 3)");
    jdbc.execute("ALTER TABLE game DROP COLUMN created_at, DROP COLUMN finished_at");
    jdbc.execute("ALTER TABLE game ALTER COLUMN started_at SET NOT NULL");
    final UUID lobby = fixture.game("LOBB", 0, 3, 2);
    final UUID played = fixture.game("PLAY", 2, 3, 2);
    final UUID last = fixture.game("LAST", 1, 3, 2);
    jdbc.update("UPDATE game SET started_at = started_at + INTERVAL '1 day' WHERE id = ?", last);
    jdbc.execute("ALTER TABLE game RENAME COLUMN started_at TO date");

    for (int run = 0; run < 2; run++) {
      executeProductionSql("db_01_create_schema.sql");
      executeProductionSql("db_04_add_runtime_invariants.sql");

      assertEquals(
          1,
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM game "
                  + "WHERE id = ? AND stage = -1 AND started_at IS NULL AND created_at IS NOT NULL",
              Integer.class,
              lobby));
      assertEquals(3, stage(played));
      assertEquals(1, stage(last));
      assertEquals(
          LocalDateTime.of(2026, 1, 2, 12, 0),
          jdbc.queryForObject(
              "SELECT started_at FROM game WHERE id = ?", LocalDateTime.class, last));
    }
  }

  private int stage(final UUID gameId) {
    return jdbc.queryForObject("SELECT stage FROM game WHERE id = ?", Integer.class, gameId);
  }

  private void executeProductionSql(final String fileName) {
    jdbc.execute(
        (ConnectionCallback<Void>)
            connection -> {
              try (Statement statement = connection.createStatement()) {
                statement.execute(ProductionSchemaSql.read(fileName));
              }
              return null;
            });
  }

  private UUID scheduledTrack(final UUID scheduleId) {
    return jdbc.queryForObject(
        "SELECT track_id FROM schedule WHERE id = ?", UUID.class, scheduleId);
  }

  private int count(final String table, final UUID id) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM " + table + " WHERE id = ?", Integer.class, id);
  }
}
