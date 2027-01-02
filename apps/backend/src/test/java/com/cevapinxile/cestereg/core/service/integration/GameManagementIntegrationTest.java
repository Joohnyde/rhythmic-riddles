package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.api.quiz.dto.request.AlbumIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.CreateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.CreateTeamRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.UpdateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.CategorySimple;
import com.cevapinxile.cestereg.api.quiz.dto.response.GameDetailsResponse;
import com.cevapinxile.cestereg.api.quiz.dto.response.GamePreview;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.common.exception.WrongGameStateException;
import com.cevapinxile.cestereg.core.gateway.BroadcastGateway;
import com.cevapinxile.cestereg.core.gateway.PresenceGateway;
import com.cevapinxile.cestereg.core.service.CategoryService;
import com.cevapinxile.cestereg.core.service.GameService;
import com.cevapinxile.cestereg.core.service.TeamService;
import com.cevapinxile.cestereg.core.service.impl.CategoryServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.GameServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.InterruptServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.TeamServiceImpl;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.FixedTestClockConfiguration;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
  CategoryServiceImpl.class,
  GameServiceImpl.class,
  InterruptServiceImpl.class,
  TeamServiceImpl.class,
  FixedTestClockConfiguration.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class GameManagementIntegrationTest extends PostgresJpaIntegrationTest {

  private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 12, 0);

  @Autowired private GameService gameService;
  @Autowired private CategoryService categoryService;
  @Autowired private TeamService teamService;
  @Autowired private JdbcTemplate jdbc;

  @MockitoBean private BroadcastGateway broadcastGateway;
  @MockitoBean private PresenceGateway presenceGateway;

  private QuizPersistenceFixture fixture;

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
    fixture = new QuizPersistenceFixture(jdbc);
    when(presenceGateway.areBothPresent(anyString())).thenReturn(true);
  }

  @AfterEach
  void tearDown() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @Test
  void createdGameIsUpcomingAndKeepsItsAlbums() throws Exception {
    final UUID albumId = album("Album", 1);

    final String roomCode = gameService.createGame(new CreateGameRequest(2, 3, List.of(albumId)));

    final GameDetailsResponse game = gameService.getGameDetails(roomCode);
    assertEquals(-1, game.stage());
    assertNotNull(game.createdAt());
    assertNull(game.startedAt());
    assertEquals(2, game.maxSongs());
    assertEquals(3, game.albums().max());
    assertEquals(List.of(albumId.toString()), images(game.albums().notPicked()));
    assertEquals(List.of(), game.albums().picked());
    assertEquals(List.of(), game.scores());
    assertEquals("The game has 1 albums but needs at least 3", game.startProblem());
  }

  @Test
  void finishedAndUpcomingGamesAreListedWithTeamAndPickedAlbumCounts() throws Exception {
    final UUID finished = fixture.game("AKKU", 3, 2, 3);
    final UUID laterFinished = fixture.game("NAKK", 3, 1, 1);
    jdbc.update(
        "UPDATE game SET started_at = started_at + INTERVAL '1 day' WHERE id = ?", laterFinished);
    fixture.game("ONGO", 1, 4, 5);
    fixture.upcomingGame("UPCO", 2, 3);
    final UUID laterUpcoming = fixture.upcomingGame("LATE", 4, 5);
    jdbc.update("UPDATE game SET created_at = ? WHERE code = 'UPCO'", START);
    jdbc.update("UPDATE game SET created_at = ? WHERE id = ?", START.plusDays(1), laterUpcoming);
    fixture.category(laterUpcoming, fixture.album("D"), null, null, null);
    fixture.team(finished, "First", "first.png");
    fixture.team(finished, "Second", "second.png");
    fixture.category(finished, fixture.album("A"), null, 1, true);
    fixture.category(finished, fixture.album("B"), null, 2, true);
    fixture.category(finished, fixture.album("C"), null, null, null);

    final GamePreview finishedPreview = new GamePreview("AKKU", null, START, 2, 2, 3, 2);
    final GamePreview laterPreview = new GamePreview("NAKK", null, START.plusDays(1), 0, 1, 1, 0);
    assertEquals(
        List.of(laterPreview, finishedPreview), gameService.getGames("", true, 0, 20).items());
    assertEquals(List.of(finishedPreview), gameService.getGames("aKKu", true, 0, 20).items());
    assertEquals(
        List.of(
            new GamePreview("LATE", START.plusDays(1), null, 0, 4, 5, 0),
            new GamePreview("UPCO", START, null, 0, 2, 3, 0)),
        gameService.getGames("", false, 0, 20).items());
    assertEquals(List.of(finishedPreview), gameService.getGames("", true, 1, 1).items());
    assertEquals(2, gameService.getGames("", true, 1, 1).total());
  }

  @Test
  void detailsSplitAlbumsByWhetherTheyWerePicked() throws Exception {
    final UUID gameId = fixture.game("AKKU", 3, 1, 2);
    final UUID second = fixture.album("Second");
    final UUID first = fixture.album("First");
    final UUID unpicked = fixture.album("Unpicked");
    fixture.category(gameId, second, null, 2, true);
    fixture.category(gameId, first, null, 1, true);
    fixture.category(gameId, unpicked, null, null, null);

    final GameDetailsResponse game = gameService.getGameDetails("AKKU");

    assertEquals(List.of(first.toString(), second.toString()), images(game.albums().picked()));
    assertEquals(List.of(unpicked.toString()), images(game.albums().notPicked()));
    assertNull(game.startProblem());
  }

  @Test
  void updateChangesOnlyGivenParameters() throws Exception {
    fixture.upcomingGame("UPCO", 2, 3);

    gameService.updateGame("UPCO", new UpdateGameRequest(5, null));

    assertEquals(5, gameService.getGameDetails("UPCO").maxSongs());
    assertEquals(3, gameService.getGameDetails("UPCO").albums().max());
    assertThrows(
        InvalidArgumentException.class,
        () -> gameService.updateGame("UPCO", new UpdateGameRequest(5, 0)));
  }

  @Test
  void albumsCanBeAddedOnceAndRemoved() throws Exception {
    final UUID gameId = fixture.upcomingGame("UPCO", 1, 1);
    final UUID otherGame = fixture.upcomingGame("OTHR", 1, 1);
    final UUID albumId = album("Album", 1);
    final UUID deletedAlbum = fixture.album("Deleted");
    jdbc.update("UPDATE album SET deleted = true WHERE id = ?", deletedAlbum);

    final UUID categoryId = categoryService.addCategory("UPCO", new AlbumIdRequest(albumId));

    assertEquals(1, categoryCount(gameId));
    assertThrows(
        InvalidArgumentException.class,
        () -> categoryService.addCategory("UPCO", new AlbumIdRequest(albumId)));
    assertThrows(
        InvalidReferencedObjectException.class,
        () -> categoryService.addCategory("UPCO", new AlbumIdRequest(deletedAlbum)));
    assertThrows(
        MissingArgumentException.class,
        () -> categoryService.addCategory("UPCO", new AlbumIdRequest(null)));
    assertThrows(
        InvalidArgumentException.class, () -> categoryService.removeCategory(categoryId, "OTHR"));

    categoryService.addCategory("OTHR", new AlbumIdRequest(albumId));
    categoryService.removeCategory(categoryId, "UPCO");

    assertEquals(0, categoryCount(gameId));
    assertEquals(1, categoryCount(otherGame));
    assertThrows(
        InvalidReferencedObjectException.class,
        () -> categoryService.removeCategory(categoryId, "UPCO"));
  }

  @Test
  void onlyUpcomingGamesCanBeChangedOrDeleted() throws Exception {
    for (final int stage : List.of(0, 3)) {
      final String roomCode = "STG" + stage;
      final UUID gameId = fixture.game(roomCode, stage, 1, 1);
      final UUID categoryId = fixture.category(gameId, album("Album", 1), null, null, null);
      final AlbumIdRequest otherAlbum = new AlbumIdRequest(album("Other", 1));

      assertThrows(
          WrongGameStateException.class,
          () -> gameService.updateGame(roomCode, new UpdateGameRequest(2, 2)));
      assertThrows(
          WrongGameStateException.class, () -> categoryService.addCategory(roomCode, otherAlbum));
      assertThrows(
          WrongGameStateException.class,
          () -> categoryService.removeCategory(categoryId, roomCode));
      assertThrows(WrongGameStateException.class, () -> gameService.startGame(roomCode));
      assertThrows(WrongGameStateException.class, () -> gameService.deleteGame(roomCode));
      assertEquals(1, categoryCount(gameId));
    }
  }

  @Test
  void deletedGameKeepsItsAlbums() throws Exception {
    final UUID albumId = album("Album", 1);
    final UUID gameId = upcomingGame("UPCO", albumId);

    gameService.deleteGame("UPCO");

    assertEquals(0, categoryCount(gameId));
    assertThrows(InvalidReferencedObjectException.class, () -> gameService.getGameDetails("UPCO"));
    assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM album", Integer.class));
  }

  @Test
  void gameStartsOnlyWithEnoughAlbumsAndActiveSongs() throws Exception {
    final UUID gameId = fixture.upcomingGame("UPCO", 2, 2);
    fixture.category(gameId, album("Full", 2), null, null, null);

    assertThrows(InvalidArgumentException.class, () -> gameService.startGame("UPCO"));

    final UUID shortAlbum = album("Short", 1);
    fixture.category(gameId, shortAlbum, null, null, null);
    final UUID deletedTrack = fixture.track(shortAlbum, song("Deleted"), null);
    jdbc.update("UPDATE track SET deleted = true WHERE id = ?", deletedTrack);

    assertThrows(InvalidArgumentException.class, () -> gameService.startGame("UPCO"));
    assertEquals(
        "Albums with less than 2 songs: [Short]",
        gameService.getGameDetails("UPCO").startProblem());

    jdbc.update("UPDATE track SET deleted = false WHERE id = ?", deletedTrack);
    assertNull(gameService.getGameDetails("UPCO").startProblem());
    gameService.startGame("UPCO");

    final GameDetailsResponse game = gameService.getCurrentGame().orElseThrow();
    assertEquals("UPCO", game.code());
    assertEquals(0, game.stage());
    assertNotNull(game.startedAt());
    assertEquals("lobby", gameService.contextFetch("UPCO").get("stage"));
  }

  @Test
  void finishedGameLetsTheNextOneStart() throws Exception {
    final UUID albumId = album("Album", 1);
    upcomingGame("FRST", albumId);
    upcomingGame("SCND", albumId);
    gameService.startGame("FRST");

    assertThrows(WrongGameStateException.class, () -> gameService.startGame("SCND"));

    // The last song of the last album is over
    jdbc.update("UPDATE game SET stage = 2 WHERE code = 'FRST'");
    gameService.changeStage(3, "FRST");

    assertNotNull(gameService.getGameDetails("FRST").finishedAt());
    assertEquals(Optional.empty(), gameService.getCurrentGame());
    gameService.startGame("SCND");
    assertEquals("SCND", gameService.getCurrentGame().orElseThrow().code());
  }

  @Test
  void ongoingGameCanBeFinishedEarly() throws Exception {
    when(presenceGateway.areBothPresent(anyString())).thenReturn(false);
    final UUID albumId = album("Album", 1);
    upcomingGame("SCND", albumId);

    assertThrows(WrongGameStateException.class, () -> gameService.finishGame("SCND"));
    for (final int stage : List.of(0, 1, 2)) {
      final String roomCode = "STG" + stage;
      fixture.game(roomCode, stage, 1, 1);

      gameService.finishGame(roomCode);

      assertEquals(3, gameService.getGameDetails(roomCode).stage());
      assertNotNull(gameService.getGameDetails(roomCode).finishedAt());
      assertThrows(WrongGameStateException.class, () -> gameService.finishGame(roomCode));
      verify(broadcastGateway).broadcast(eq(roomCode), contains("winner"));
    }
    gameService.startGame("SCND");
  }

  @Test
  void detailsInTheLobbyDoNotHideLaterTeamsFromTheScores() throws Exception {
    upcomingGame("UPCO", album("Album", 1));
    gameService.getGameDetails("UPCO");
    gameService.startGame("UPCO");
    gameService.getGameDetails("UPCO");
    teamService.createTeam(new CreateTeamRequest("Team", "1671", "team.png"), "UPCO");
    gameService.changeStage(1, "UPCO");

    assertEquals(1, ((List<?>) gameService.getGameDetails("UPCO").scores()).size());
  }

  @Test
  void songsThatWereNotPlayedInTheGameAreScheduledFirst() throws Exception {
    final List<UUID> songs = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      songs.add(song("Song " + i));
    }
    final UUID gameId = fixture.game("AKKU", 1, 3, 2);
    final UUID firstAlbum = fixture.album("First");
    final UUID firstCategory = fixture.category(gameId, firstAlbum, null, 1, true);
    for (int i = 0; i < 4; i++) {
      fixture.schedule(
          firstCategory,
          fixture.track(firstAlbum, songs.get(i), null),
          i + 1,
          LocalDateTime.of(2026, 1, 1, 12, i),
          LocalDateTime.of(2026, 1, 1, 12, i, 30));
    }
    // Another game played the other songs, which must not matter
    final UUID otherCategory =
        fixture.category(fixture.game("OTHR", 3, 3, 2), firstAlbum, null, 1, true);
    for (int i = 4; i < 6; i++) {
      fixture.schedule(
          otherCategory,
          fixture.track(firstAlbum, songs.get(i), null),
          i,
          LocalDateTime.of(2025, 1, 1, 12, i),
          LocalDateTime.of(2025, 1, 1, 12, i, 30));
    }
    // The same songs have other tracks here
    final UUID secondAlbum = fixture.album("Second");
    for (final UUID songId : songs) {
      fixture.track(secondAlbum, songId, null);
    }
    final UUID secondCategory = fixture.category(gameId, secondAlbum, null, 2, false);

    categoryService.startCategory(secondCategory, "AKKU");

    final List<UUID> scheduled =
        jdbc.queryForList(
            """
            SELECT t.song_id
            FROM   schedule s
                   JOIN track t ON t.id = s.track_id
            WHERE  s.category_id = ?
            ORDER  BY s.ordinal_number
            """,
            UUID.class,
            secondCategory);
    assertEquals(3, new HashSet<>(scheduled).size());
    assertEquals(Set.copyOf(songs.subList(4, 6)), Set.copyOf(scheduled.subList(0, 2)));
    assertTrue(songs.subList(0, 4).contains(scheduled.getLast()));
  }

  @Test
  void simultaneousStartsOpenExactlyOneLobby() throws Exception {
    for (int round = 0; round < 12; round++) {
      DatabaseTestCleaner.clear(jdbc);
      final UUID albumId = album("Album", 1);
      upcomingGame("FRST", albumId);
      upcomingGame("SCND", albumId);

      assertEquals(
          1,
          successCount(
              () -> gameService.startGame("FRST"),
              () -> gameService.startGame("SCND"),
              () -> gameService.startGame("FRST"),
              () -> gameService.startGame("SCND")));
      assertEquals(
          1, jdbc.queryForObject("SELECT COUNT(*) FROM game WHERE stage = 0", Integer.class));
    }
  }

  private int successCount(final Start... starts) throws Exception {
    final CyclicBarrier barrier = new CyclicBarrier(starts.length);
    final ExecutorService executor = Executors.newFixedThreadPool(starts.length);
    try {
      final List<Callable<Boolean>> calls = new ArrayList<>();
      for (final Start start : starts) {
        calls.add(() -> {
          barrier.await(10, TimeUnit.SECONDS);
          try {
            start.run();
            return true;
          } catch (final DerivedException expected) {
            return false;
          }
        });
      }
      int successes = 0;
      for (final Future<Boolean> result : executor.invokeAll(calls, 30, TimeUnit.SECONDS)) {
        successes += result.get() ? 1 : 0;
      }
      return successes;
    } finally {
      executor.shutdownNow();
    }
  }

  private UUID upcomingGame(final String roomCode, final UUID albumId) {
    final UUID gameId = fixture.upcomingGame(roomCode, 1, 1);
    fixture.category(gameId, albumId, null, null, null);
    return gameId;
  }

  private UUID album(final String name, final int songCount) {
    final UUID albumId = fixture.album(name);
    for (int i = 0; i < songCount; i++) {
      fixture.track(albumId, song(name + " " + i), null);
    }
    return albumId;
  }

  private UUID song(final String title) {
    return fixture.song("Artist", title, 20.0, 8.0);
  }

  private List<String> images(final List<CategorySimple> categories) {
    return categories.stream().map(CategorySimple::getImage).toList();
  }

  private int categoryCount(final UUID gameId) {
    return jdbc.queryForObject(
        "SELECT COUNT(*) FROM category WHERE game_id = ?", Integer.class, gameId);
  }

  @FunctionalInterface
  private interface Start {
    void run() throws DerivedException;
  }
}
