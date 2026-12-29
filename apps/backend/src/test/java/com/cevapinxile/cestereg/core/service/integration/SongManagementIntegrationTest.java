package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.AlbumService;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.impl.AlbumServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.SongServiceImpl;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

@Import({AlbumServiceImpl.class, SongServiceImpl.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SongManagementIntegrationTest extends PostgresJpaIntegrationTest {

  @Autowired private AlbumService albumService;
  @Autowired private SongService songService;
  @Autowired private JdbcTemplate jdbc;
  @MockitoBean private AssetGateway assetGateway;

  private QuizPersistenceFixture fixture;
  private UUID albumId;
  private UUID songId;
  private UUID trackId;

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
    fixture = new QuizPersistenceFixture(jdbc);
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
            changedAt,
            new PageResponse<>(
                List.of(new AlbumPreview(albumId, "Album", null, 1, trackId, null)), 0, 20, 1)),
        songService.getSongDetails(songId));
  }

  @Test
  void songIsReturnedWithTheFirstPageOfItsActiveAlbums() throws Exception {
    jdbc.update("UPDATE track SET custom_answer = 'Answer' WHERE id = ?", trackId);
    delete("track", fixture.track(fixture.album("Removed"), songId, null));
    final UUID deletedAlbum = fixture.album("Deleted");
    fixture.track(deletedAlbum, songId, null);
    delete("album", deletedAlbum);

    assertEquals(
        new PageResponse<>(
            List.of(new AlbumPreview(albumId, "Album", null, 1, trackId, "Answer")), 0, 20, 1),
        songService.getSongDetails(songId).albums());
  }

  @Test
  void songDetailsContainOnlyTheFirstPageOfManyAlbums() throws Exception {
    final UUID song = song("In many albums");
    final List<UUID> albums = new ArrayList<>();
    for (int i = 10; i <= 30; i++) {
      albums.add(fixture.album("Album " + i));
      fixture.track(albums.getLast(), song, null);
    }

    final PageResponse<AlbumPreview> firstPage = songService.getSongDetails(song).albums();

    assertEquals(albums.subList(0, 20), firstPage.items().stream().map(AlbumPreview::id).toList());
    assertEquals(21, firstPage.total());
    final PageResponse<AlbumPreview> secondPage = albumService.getAlbums("", song, null, 1, 20);
    assertEquals(
        List.of(albums.getLast()), secondPage.items().stream().map(AlbumPreview::id).toList());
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

  @Test
  void songsAreListedInsideAndOutsideOfAnAlbum() throws Exception {
    jdbc.update("UPDATE track SET custom_answer = 'Answer' WHERE id = ?", trackId);
    fixture.track(fixture.album("Other"), songId, "Other answer");
    final UUID removed = song("removed");
    delete("track", fixture.track(albumId, removed, "Old answer"));
    final UUID outside = song("Outside");
    final UUID deleted = song("Deleted");
    fixture.track(albumId, deleted, "Deleted answer");
    delete("song", deleted);

    assertEquals(
        new PageResponse<>(
            List.of(new SongPreview(songId, "Artist", "Song", trackId, "Answer")), 0, 20, 1),
        songService.getSongs("", albumId, null, 0, 20));
    assertEquals(
        new PageResponse<>(
            List.of(
                new SongPreview(outside, "Artist", "Outside", null, null),
                new SongPreview(removed, "Artist", "removed", null, null)),
            0,
            20,
            2),
        songService.getSongs("", null, albumId, 0, 20));
    assertEquals(
        List.of(
            new SongPreview(outside, "Artist", "Outside", null, null),
            new SongPreview(removed, "Artist", "removed", null, null),
            new SongPreview(songId, "Artist", "Song", null, null)),
        songService.getSongs("", null, null, 0, 20).items());

    delete("track", trackId);

    assertEquals(0, songService.getSongs("", albumId, null, 0, 20).total());
    assertEquals(3, songService.getSongs("", null, albumId, 0, 20).total());
  }

  @Test
  void unknownAndDeletedAlbumsMatchAndExcludeNoSongs() throws Exception {
    delete("album", albumId);

    for (final UUID album : List.of(albumId, UUID.randomUUID())) {
      assertEquals(0, songService.getSongs("", album, null, 0, 20).total());
      assertEquals(1, songService.getSongs("", null, album, 0, 20).total());
    }
  }

  @Test
  void songSearchMatchesAuthorsOrTitleAndTreatsWildcardsAsText() throws Exception {
    final UUID byAuthors = fixture.song("100% ABBA", "Waterloo", 20.0, 8.0);
    final UUID byTitle = fixture.song("Band", "Tribute_to abba", 20.0, 8.0);

    assertEquals(
        List.of(
            new SongPreview(byTitle, "Band", "Tribute_to abba", null, null),
            new SongPreview(byAuthors, "100% ABBA", "Waterloo", null, null)),
        songService.getSongs("Abba", null, null, 0, 20).items());
    assertEquals(
        List.of(new SongPreview(byAuthors, "100% ABBA", "Waterloo", null, null)),
        songService.getSongs("%", null, null, 0, 20).items());
    assertEquals(
        List.of(new SongPreview(byTitle, "Band", "Tribute_to abba", null, null)),
        songService.getSongs("_", null, null, 0, 20).items());
  }

  @Test
  void pagesOfEqualSongTitlesDoNotOverlap() throws Exception {
    for (int i = 0; i < 4; i++) {
      song(i % 2 == 0 ? "SONG" : "song");
    }

    final List<UUID> listed = new ArrayList<>();
    for (int page = 0; page < 3; page++) {
      final PageResponse<SongPreview> result = songService.getSongs("", null, null, page, 2);
      assertEquals(5, result.total());
      listed.addAll(result.items().stream().map(SongPreview::id).toList());
    }

    assertEquals(jdbc.queryForList("SELECT id FROM song ORDER BY id", UUID.class), listed);
  }

  private UUID song(final String title) {
    return fixture.song("Artist", title, 20.0, 8.0);
  }

  private void delete(final String table, final UUID id) {
    jdbc.update("UPDATE " + table + " SET deleted = true WHERE id = ?", id);
  }

  private Integer count(final String tableAndCondition, final UUID id) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndCondition, Integer.class, id);
  }
}
