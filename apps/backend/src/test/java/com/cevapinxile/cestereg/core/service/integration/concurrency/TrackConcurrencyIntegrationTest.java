package com.cevapinxile.cestereg.core.service.integration.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.AlbumService;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.TrackService;
import com.cevapinxile.cestereg.core.service.impl.AlbumServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.SongServiceImpl;
import com.cevapinxile.cestereg.core.service.impl.TrackServiceImpl;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import com.cevapinxile.cestereg.persistence.integration.support.QuizPersistenceFixture;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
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
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Import({AlbumServiceImpl.class, SongServiceImpl.class, TrackServiceImpl.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class TrackConcurrencyIntegrationTest extends PostgresJpaIntegrationTest {

  private static final int RACE_ROUNDS = 12;

  @Autowired private AlbumService albumService;
  @Autowired private SongService songService;
  @Autowired private TrackService trackService;
  @MockitoBean private AssetGateway assetGateway;
  @Autowired private SongRepository songRepository;
  @Autowired private JdbcTemplate jdbc;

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
  void simultaneousAddsOfTheSameSongBothSucceedAndLeaveOneTrack() throws Exception {
    for (int roundIndex = 0; roundIndex < RACE_ROUNDS; roundIndex++) {
      final List<TrackChange> changes =
          List.of(add(fixture.album("Album " + roundIndex), song("Song " + roundIndex)));

      final List<InvocationResult> results =
          invokeSimultaneously(
              () -> trackService.changeTracks(changes), () -> trackService.changeTracks(changes));

      assertEquals(2L, successCount(results), "add race round " + roundIndex + " " + results);
      assertEquals(
          1,
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM track WHERE NOT deleted AND album_id = ?",
              Integer.class,
              changes.getFirst().albumId()));
    }
  }

  @Test
  void songAddedDuringAlbumDeletionLeavesNoActiveTrack() throws Exception {
    for (int roundIndex = 0; roundIndex < RACE_ROUNDS; roundIndex++) {
      final UUID albumId = fixture.album("Album " + roundIndex);
      final UUID songId = song("Song " + roundIndex);

      final List<InvocationResult> results =
          invokeSimultaneously(
              () -> trackService.changeTracks(List.of(add(albumId, songId))),
              () -> albumService.deleteAlbum(albumId));

      final String message = "album deletion race round " + roundIndex + " " + results;
      assertDeletionSucceeded(results, message);
      assertEquals(
          0,
          jdbc.queryForObject(
              "SELECT COUNT(*) FROM track WHERE NOT deleted AND album_id = ?",
              Integer.class,
              albumId),
          message);
    }
  }

  @Test
  void songAddedDuringSongDeletionLeavesNoActiveTrack() throws Exception {
    for (int roundIndex = 0; roundIndex < RACE_ROUNDS; roundIndex++) {
      final UUID albumId = fixture.album("Album " + roundIndex);
      final UUID songId = song("Song " + roundIndex);

      final List<InvocationResult> results =
          invokeSimultaneously(
              () -> trackService.changeTracks(List.of(add(albumId, songId))),
              () -> songService.deleteSong(songId));

      assertSongDeleted(songId, results, roundIndex);
    }
  }

  @Test
  void songDeletionDoesNotDeadlockWithChangesOfItsTracks() throws Exception {
    for (int roundIndex = 0; roundIndex < RACE_ROUNDS; roundIndex++) {
      final UUID albumId = fixture.album("Album " + roundIndex);
      final UUID songId = song("Song " + roundIndex);
      final UUID trackId = fixture.track(albumId, songId, null);
      final TrackChange update =
          new TrackChange(TrackChange.Action.UPDATE, trackId, null, null, "Answer");

      final List<InvocationResult> results =
          invokeSimultaneously(
              () -> trackService.changeTracks(List.of(update)),
              () -> songService.deleteSong(songId));

      assertSongDeleted(songId, results, roundIndex);
    }
  }

  @Test
  void catalogLockRequiresATransaction() {
    assertThrows(IllegalTransactionStateException.class, () -> songRepository.lockCatalog());
  }

  private void assertSongDeleted(
      final UUID songId, final List<InvocationResult> results, final int roundIndex) {
    final String message = "song deletion race round " + roundIndex + " " + results;
    assertDeletionSucceeded(results, message);
    assertEquals(
        0,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM track WHERE NOT deleted AND song_id = ?", Integer.class, songId),
        message);
  }

  private void assertDeletionSucceeded(final List<InvocationResult> results, final String message) {
    // The change may only fail because the album or song was already deleted
    final Throwable changeFailure = results.getFirst().failure();
    assertTrue(
        changeFailure == null || changeFailure instanceof InvalidReferencedObjectException,
        message);
    assertTrue(results.getLast().succeeded(), message);
  }

  private TrackChange add(final UUID albumId, final UUID songId) {
    return new TrackChange(TrackChange.Action.ADD, null, albumId, songId, null);
  }

  private UUID song(final String title) {
    return fixture.song("Artist", title, 20.0, 8.0);
  }

  private List<InvocationResult> invokeSimultaneously(
      final ThrowingRunnable first, final ThrowingRunnable second) throws Exception {
    final CountDownLatch ready = new CountDownLatch(2);
    final CountDownLatch start = new CountDownLatch(1);

    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      final Future<InvocationResult> firstResult =
          executor.submit(() -> invoke(ready, start, first));
      final Future<InvocationResult> secondResult =
          executor.submit(() -> invoke(ready, start, second));

      assertTrue(ready.await(5, TimeUnit.SECONDS), "concurrent workers did not become ready");
      start.countDown();

      return List.of(firstResult.get(10, TimeUnit.SECONDS), secondResult.get(10, TimeUnit.SECONDS));
    }
  }

  private InvocationResult invoke(
      final CountDownLatch ready, final CountDownLatch start, final ThrowingRunnable action) {
    ready.countDown();
    try {
      if (!start.await(5, TimeUnit.SECONDS)) {
        return InvocationResult.failure(new IllegalStateException("race start timed out"));
      }
      action.run();
      return InvocationResult.success();
    } catch (final Throwable throwable) {
      return InvocationResult.failure(throwable);
    }
  }

  private long successCount(final List<InvocationResult> results) {
    return results.stream().filter(InvocationResult::succeeded).count();
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run() throws Exception;
  }

  private record InvocationResult(Throwable failure) {
    static InvocationResult success() {
      return new InvocationResult(null);
    }

    static InvocationResult failure(final Throwable failure) {
      return new InvocationResult(failure);
    }

    boolean succeeded() {
      return failure == null;
    }
  }
}
