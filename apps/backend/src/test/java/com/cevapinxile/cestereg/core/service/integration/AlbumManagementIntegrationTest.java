package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.gateway.BroadcastGateway;
import com.cevapinxile.cestereg.core.gateway.PresenceGateway;
import com.cevapinxile.cestereg.core.service.AlbumService;
import com.cevapinxile.cestereg.core.service.CategoryService;
import com.cevapinxile.cestereg.core.service.GameService;
import com.cevapinxile.cestereg.core.service.InterruptService;
import com.cevapinxile.cestereg.core.service.ScheduleService;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.TeamService;
import com.cevapinxile.cestereg.core.service.TrackService;
import com.cevapinxile.cestereg.core.service.impl.AlbumServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.GameServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.ScheduleServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.SongServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.TrackServiceImpl;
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

@Import({
  AlbumServiceImpl.class,
  SongServiceImpl.class,
  TrackServiceImpl.class,
  ScheduleServiceImpl.class,
  GameServiceImpl.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AlbumManagementIntegrationTest extends PostgresJpaIntegrationTest {

  @Autowired private AlbumService albumService;
  @Autowired private SongService songService;
  @Autowired private TrackService trackService;
  @Autowired private ScheduleService scheduleService;
  @Autowired private GameService gameService;
  @Autowired private JdbcTemplate jdbc;

  @MockitoBean private AssetGateway assetGateway;
  @MockitoBean private CategoryService categoryService;
  @MockitoBean private TeamService teamService;
  @MockitoBean private InterruptService interruptService;
  @MockitoBean private BroadcastGateway broadcastGateway;
  @MockitoBean private PresenceGateway presenceGateway;

  private QuizPersistenceFixture fixture;

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
    fixture = new QuizPersistenceFixture(jdbc);
  }

  @AfterEach
  void tearDown() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @Test
  void createdAlbumIsReturnedWithTheFirstPageOfItsActiveSongs() throws Exception {
    final UUID albumId = albumService.createAlbum(new SaveAlbumRequest("Album", "Question", null));
    final UUID activeSong = song("Active");
    final UUID trackId = fixture.track(albumId, activeSong, "Answer");
    delete("track", fixture.track(albumId, song("Removed"), null));
    final UUID deletedSong = song("Deleted");
    fixture.track(albumId, deletedSong, null);
    delete("song", deletedSong);

    assertEquals(
        new AlbumDetailsResponse(
            albumId,
            "Album",
            "Question",
            changedAt("album", albumId),
            new PageResponse<>(
                List.of(new SongPreview(activeSong, "Artist", "Active", trackId, "Answer")),
                0,
                20,
                1)),
        albumService.getAlbumDetails(albumId));
  }

  @Test
  void albumDetailsContainOnlyTheFirstPageOfManySongs() throws Exception {
    final UUID albumId = fixture.album("Album");
    final List<UUID> songs = new ArrayList<>();
    for (int i = 10; i <= 30; i++) {
      songs.add(song("Song " + i));
      fixture.track(albumId, songs.getLast(), null);
    }

    final PageResponse<SongPreview> firstPage = albumService.getAlbumDetails(albumId).songs();

    assertEquals(songs.subList(0, 20), firstPage.items().stream().map(SongPreview::id).toList());
    assertEquals(21, firstPage.total());
    final PageResponse<SongPreview> secondPage = songService.getSongs("", albumId, null, 1, 20);
    assertEquals(
        List.of(songs.getLast()), secondPage.items().stream().map(SongPreview::id).toList());
  }

  @Test
  void albumsAreListedWithAndWithoutASong() throws Exception {
    final UUID songId = song("Song");
    final UUID with = fixture.album("b with", "Question");
    final UUID trackId = fixture.track(with, songId, "Answer");
    fixture.track(with, song("Other"), "Other answer");
    delete("track", fixture.track(with, song("Removed"), null));
    final UUID deletedSong = song("Deleted");
    fixture.track(with, deletedSong, null);
    delete("song", deletedSong);
    final UUID removed = fixture.album("C removed");
    delete("track", fixture.track(removed, songId, "Old answer"));
    final UUID without = fixture.album("A without");
    final UUID deleted = fixture.album("Deleted");
    fixture.track(deleted, songId, "Deleted answer");
    delete("album", deleted);

    assertEquals(
        new PageResponse<>(
            List.of(new AlbumPreview(with, "b with", "Question", 2, trackId, "Answer")), 0, 20, 1),
        albumService.getAlbums("", songId, null, 0, 20));
    assertEquals(
        new PageResponse<>(
            List.of(
                new AlbumPreview(without, "A without", null, 0, null, null),
                new AlbumPreview(removed, "C removed", null, 0, null, null)),
            0,
            20,
            2),
        albumService.getAlbums("", null, songId, 0, 20));
    assertEquals(
        List.of(
            new AlbumPreview(without, "A without", null, 0, null, null),
            new AlbumPreview(with, "b with", "Question", 2, null, null),
            new AlbumPreview(removed, "C removed", null, 0, null, null)),
        albumService.getAlbums("", null, null, 0, 20).items());

    trackService.changeTracks(
        List.of(new TrackChange(TrackChange.Action.REMOVE, trackId, null, null, null)));

    assertEquals(0, albumService.getAlbums("", songId, null, 0, 20).total());
    assertEquals(3, albumService.getAlbums("", null, songId, 0, 20).total());
  }

  @Test
  void unknownAndDeletedSongsMatchAndExcludeNoAlbums() throws Exception {
    final UUID deletedSong = song("Deleted");
    fixture.track(fixture.album("Album"), deletedSong, "Answer");
    delete("song", deletedSong);

    for (final UUID songId : List.of(deletedSong, UUID.randomUUID())) {
      assertEquals(0, albumService.getAlbums("", songId, null, 0, 20).total());
      assertEquals(1, albumService.getAlbums("", null, songId, 0, 20).total());
    }
  }

  @Test
  void albumSearchIgnoresCaseAndTreatsWildcardsAsText() throws Exception {
    final UUID percent = fixture.album("100% Rock");
    final UUID underscore = fixture.album("rock_1000");

    assertEquals(
        List.of(
            new AlbumPreview(percent, "100% Rock", null, 0, null, null),
            new AlbumPreview(underscore, "rock_1000", null, 0, null, null)),
        albumService.getAlbums("rOCK", null, null, 0, 20).items());
    assertEquals(
        List.of(new AlbumPreview(percent, "100% Rock", null, 0, null, null)),
        albumService.getAlbums("100%", null, null, 0, 20).items());
    assertEquals(
        List.of(new AlbumPreview(underscore, "rock_1000", null, 0, null, null)),
        albumService.getAlbums("k_1", null, null, 0, 20).items());
  }

  @Test
  void pagesOfEqualAlbumNamesDoNotOverlap() throws Exception {
    for (int i = 0; i < 5; i++) {
      fixture.album(i % 2 == 0 ? "Same" : "same");
    }

    final List<UUID> listed = new ArrayList<>();
    for (int page = 0; page < 3; page++) {
      final PageResponse<AlbumPreview> result = albumService.getAlbums("", null, null, page, 2);
      assertEquals(5, result.total());
      listed.addAll(result.items().stream().map(AlbumPreview::id).toList());
    }

    assertEquals(jdbc.queryForList("SELECT id FROM album ORDER BY id", UUID.class), listed);
  }

  @Test
  void clearedCustomAnswersAreStored() throws Exception {
    final UUID albumId = fixture.album("Album", "Question");
    final UUID songId = song("Song");
    final UUID trackId = fixture.track(albumId, songId, "Answer");

    albumService.updateAlbum(albumId, new SaveAlbumRequest("Album", null, true));

    assertEquals(1, count("track WHERE custom_answer IS NULL AND NOT deleted AND id = ?", trackId));
    assertEquals(changedAt("album", albumId), changedAt("song", songId));
  }

  @Test
  void deletedAlbumStillPlaysItsScheduledSongs() throws Exception {
    final UUID gameId = fixture.game("PLAY", 2, 2, 1);
    final UUID albumId = fixture.album("Album");
    final UUID categoryId = fixture.category(gameId, albumId, null, 1, false);
    final LocalDateTime start = LocalDateTime.of(2026, 1, 1, 12, 0);
    final UUID firstTrack = fixture.track(albumId, song("First"), null);
    fixture.schedule(categoryId, firstTrack, 1, start, start.plusSeconds(20));
    final UUID nextTrack = fixture.track(albumId, song("Next"), "Scheduled answer");
    final UUID nextSchedule = fixture.schedule(categoryId, nextTrack, 2, null, null);
    when(presenceGateway.areBothPresent("PLAY")).thenReturn(true);

    albumService.deleteAlbum(albumId);
    scheduleService.progress("PLAY");

    assertEquals(1, count("album WHERE deleted AND id = ?", albumId));
    assertEquals(1, count("track WHERE deleted AND id = ?", nextTrack));
    assertEquals(1, count("schedule WHERE started_at IS NOT NULL AND id = ?", nextSchedule));
    verify(broadcastGateway).broadcast(eq("PLAY"), contains("Scheduled answer"));
    assertThrows(
        InvalidReferencedObjectException.class, () -> albumService.getAlbumDetails(albumId));
  }

  @Test
  void upcomingGameCannotStartAfterItsAlbumWasDeleted() throws Exception {
    final UUID gameId = fixture.upcomingGame("UPCO", 1, 1);
    final UUID albumId = fixture.album("Album");
    fixture.track(albumId, song("Song"), null);
    fixture.category(gameId, albumId, null, null, null);
    assertNull(gameService.getGameDetails("UPCO").startProblem());

    albumService.deleteAlbum(albumId);

    assertEquals(
        "Albums with less than 1 songs: [Album]",
        gameService.getGameDetails("UPCO").startProblem());
    assertThrows(InvalidArgumentException.class, () -> gameService.startGame("UPCO"));
    assertEquals(1, count("game WHERE stage = -1 AND id = ?", gameId));
  }

  private UUID song(final String title) {
    return fixture.song("Artist", title, 20.0, 8.0);
  }

  private void delete(final String table, final UUID id) {
    jdbc.update("UPDATE " + table + " SET deleted = true WHERE id = ?", id);
  }

  private LocalDateTime changedAt(final String table, final UUID id) {
    return jdbc.queryForObject(
        "SELECT changed_at FROM " + table + " WHERE id = ?", LocalDateTime.class, id);
  }

  private Integer count(final String tableAndCondition, final UUID id) {
    return jdbc.queryForObject("SELECT COUNT(*) FROM " + tableAndCondition, Integer.class, id);
  }
}
