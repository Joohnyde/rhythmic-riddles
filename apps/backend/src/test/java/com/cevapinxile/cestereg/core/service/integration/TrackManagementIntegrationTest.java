package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.core.service.TrackService;
import com.cevapinxile.cestereg.core.service.impl.TrackServiceImpl;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Import(TrackServiceImpl.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TrackManagementIntegrationTest extends PostgresJpaIntegrationTest {

  @Autowired private TrackService trackService;
  @Autowired private JdbcTemplate jdbc;

  private QuizPersistenceFixture fixture;
  private UUID albumId;
  private UUID songId;

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
    fixture = new QuizPersistenceFixture(jdbc);
    albumId = fixture.album("Album");
    songId = fixture.song("Artist", "Song", 20.0, 8.0);
  }

  @AfterEach
  void tearDown() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @Test
  void restoredTrackUsesTheCustomAnswerFromTheRequest() throws Exception {
    final UUID trackId = fixture.track(albumId, songId, "Old answer");
    trackService.changeTracks(List.of(change(TrackChange.Action.REMOVE, trackId, null)));

    trackService.changeTracks(List.of(add("New answer")));

    assertEquals(
        1, count("track WHERE NOT deleted AND custom_answer = 'New answer' AND id = ?", trackId));
  }

  @Test
  void invalidChangeRollsBackAllOthers() {
    final UUID updatedSong = fixture.song("Artist", "Updated", 20.0, 8.0);
    final UUID trackId = fixture.track(albumId, updatedSong, "Answer");

    assertThrows(
        InvalidReferencedObjectException.class,
        () ->
            trackService.changeTracks(
                List.of(
                    add(null),
                    change(TrackChange.Action.UPDATE, trackId, "New answer"),
                    change(TrackChange.Action.REMOVE, UUID.randomUUID(), null))));

    assertEquals(0, count("track WHERE song_id = ?", songId));
    assertEquals(1, count("track WHERE custom_answer = 'Answer' AND id = ?", trackId));
    assertEquals(1, count("album WHERE changed_at IS NULL AND id = ?", albumId));
  }

  @Test
  void tracksOfDeletedAlbumsAndSongsCannotBeChanged() {
    final UUID deletedAlbum = fixture.album("Deleted");
    final UUID deletedSong = fixture.song("Artist", "Deleted", 20.0, 8.0);
    final List<UUID> trackIds =
        List.of(
            fixture.track(deletedAlbum, songId, "Answer"),
            fixture.track(albumId, deletedSong, "Answer"));
    jdbc.update("UPDATE album SET deleted = true WHERE id = ?", deletedAlbum);
    jdbc.update("UPDATE song SET deleted = true WHERE id = ?", deletedSong);

    for (final UUID trackId : trackIds) {
      for (final TrackChange.Action action :
          List.of(TrackChange.Action.UPDATE, TrackChange.Action.REMOVE)) {
        assertThrows(
            InvalidReferencedObjectException.class,
            () -> trackService.changeTracks(List.of(change(action, trackId, null))));
      }
    }
  }

  private TrackChange add(final String customAnswer) {
    return new TrackChange(TrackChange.Action.ADD, null, albumId, songId, customAnswer);
  }

  private TrackChange change(
      final TrackChange.Action action, final UUID trackId, final String customAnswer) {
    return new TrackChange(action, trackId, null, null, customAnswer);
  }

  private Integer count(final String tableAndCondition, final UUID id) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndCondition, Integer.class, id);
  }
}
