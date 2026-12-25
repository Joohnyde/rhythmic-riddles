package com.cevapinxile.cestereg.core.service.integration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.config.AssetProperties;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.impl.SongServiceImpl;
import com.cevapinxile.cestereg.io.assets.LocalAssetGateway;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.integration.support.DatabaseTestCleaner;
import com.cevapinxile.cestereg.persistence.integration.support.PostgresJpaIntegrationTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Import({SongServiceImpl.class, LocalAssetGateway.class, AssetProperties.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SongCreationAtomicityIntegrationTest extends PostgresJpaIntegrationTest {

  private static final byte[] SNIPPET = {1};
  private static final byte[] ANSWER = {2};

  @TempDir static Path assets;

  private final UUID songId = UUID.randomUUID();

  @Autowired private SongService songService;
  @Autowired private JdbcTemplate jdbc;
  @MockitoSpyBean private LocalAssetGateway assetGateway;

  @DynamicPropertySource
  static void assetProperties(final DynamicPropertyRegistry registry) {
    registry.add("app.assets.base-dir", assets::toString);
  }

  @BeforeEach
  void setUp() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @AfterEach
  void tearDown() {
    DatabaseTestCleaner.clear(jdbc);
  }

  @Test
  void failedAnswerWriteLeavesNothingBehindAndCanBeRetried() throws Exception {
    doThrow(new AssetAccessException(AssetAccessException.Reason.UNREADABLE, "Disk is full"))
        .when(assetGateway)
        .saveAnswerMp3(eq(songId), any());

    assertThrows(
        AssetAccessException.class, () -> songService.createSong(song("Song"), SNIPPET, ANSWER));

    assertEquals(0, countSongs());
    assertFalse(Files.exists(assets.resolve("audio/snippets/" + songId + ".mp3")));

    doCallRealMethod().when(assetGateway).saveAnswerMp3(eq(songId), any());
    songService.createSong(song("Song"), SNIPPET, ANSWER);

    assertEquals(1, countSongs());
    assertArrayEquals(SNIPPET, assetGateway.readSnippetMp3(songId));
    assertArrayEquals(ANSWER, assetGateway.readAnswerMp3(songId));
  }

  @Test
  void failedCommitKeepsMp3sAndCanBeRetried() throws Exception {
    doAnswer(
            call -> {
              failCommit();
              return call.callRealMethod();
            })
        .doCallRealMethod()
        .when(assetGateway)
        .saveAnswerMp3(eq(songId), any());

    assertThrows(
        IllegalStateException.class, () -> songService.createSong(song("Song"), SNIPPET, ANSWER));

    // The commit may have succeeded with only its reply lost, so the song could still need them
    assertArrayEquals(SNIPPET, assetGateway.readSnippetMp3(songId));
    assertArrayEquals(ANSWER, assetGateway.readAnswerMp3(songId));

    songService.createSong(song("Song"), SNIPPET, ANSWER);

    assertEquals(1, countSongs());
  }

  @Test
  void repeatedCreationDoesNotTouchTheExistingSong() throws Exception {
    songService.createSong(song("Original"), SNIPPET, ANSWER);

    assertThrows(
        InvalidArgumentException.class,
        () -> songService.createSong(song("Copy"), new byte[] {3}, new byte[] {4}));

    assertEquals(
        "Original",
        jdbc.queryForObject("SELECT name FROM song WHERE id = ?", String.class, songId));
    assertArrayEquals(SNIPPET, assetGateway.readSnippetMp3(songId));
    assertArrayEquals(ANSWER, assetGateway.readAnswerMp3(songId));
  }

  private static void failCommit() {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void beforeCommit(final boolean readOnly) {
            throw new IllegalStateException("Connection lost");
          }
        });
  }

  private SongEntity song(final String name) {
    final SongEntity song = new SongEntity(songId);
    song.setAuthors("Artist");
    song.setName(name);
    return song;
  }

  private Integer countSongs() {
    return jdbc.queryForObject("SELECT COUNT(*) FROM song", Integer.class);
  }
}
