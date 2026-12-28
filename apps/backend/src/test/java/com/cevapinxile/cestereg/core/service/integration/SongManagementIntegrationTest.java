package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.impl.SongServiceImpl;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Import(SongServiceImpl.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SongManagementIntegrationTest extends PostgresJpaIntegrationTest {

  @Autowired private SongService songService;
  @Autowired private JdbcTemplate jdbc;
  @MockitoBean private AssetGateway assetGateway;

  private UUID albumId;
  private UUID songId;
  private UUID trackId;

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
    final QuizPersistenceFixture fixture = new QuizPersistenceFixture(jdbc);
    albumId = fixture.album("Album");
    songId = fixture.song("Artist", "Song", 20.0, 8.0);
    trackId = fixture.track(albumId, songId, null);
  }

  @AfterEach
  void tearDown() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @Test
  void updatedSongIsReturnedWithItsStoredLastChange() throws Exception {
    songService.updateSong(songId, new UpdateSongRequest("New artist", "New title"));

    final LocalDateTime changedAt =
        jdbc.queryForObject(
            "SELECT changed_at FROM song WHERE id = ?", LocalDateTime.class, songId);
    assertEquals(
        new SongDetailsResponse(
            songId,
            "New artist",
            "New title",
            List.of(new AlbumPreview(albumId, "Album")),
            changedAt),
        songService.getSongDetails(songId));
  }

  @Test
  void deletedSongKeepsItsRowsButCanNoLongerBeFound() throws Exception {
    songService.deleteSong(songId);

    assertEquals(1, count("song WHERE deleted AND changed_at IS NOT NULL AND id = ?", songId));
    assertEquals(1, count("track WHERE deleted AND id = ?", trackId));
    assertEquals(
        1, count("album WHERE NOT deleted AND changed_at IS NOT NULL AND id = ?", albumId));
    assertThrows(InvalidReferencedObjectException.class, () -> songService.getSongDetails(songId));
    assertThrows(InvalidReferencedObjectException.class, () -> songService.deleteSong(songId));
  }

  private Integer count(final String tableAndCondition, final UUID id) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndCondition, Integer.class, id);
  }
}
