package com.cevapinxile.cestereg.prep.service.impl;

import static com.cevapinxile.cestereg.prep.service.support.Mp3TestFixture.mp3;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.api.prep.dto.request.Mp3CropRange;
import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResult;
import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.prep.provider.AppleMusicProvider;
import com.cevapinxile.cestereg.prep.provider.MusicProviderType;
import com.cevapinxile.cestereg.prep.provider.SpotifyMusicProvider;
import com.cevapinxile.cestereg.prep.provider.YoutubeMusicProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.FileSystemResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class SongEditorServiceImplTest {

  private static final Mp3CropRange SNIPPET = new Mp3CropRange(0.0, 0.5);
  private static final Mp3CropRange ANSWER = new Mp3CropRange(1.0, 2.0);

  private final UUID draftId = UUID.randomUUID();

  @TempDir Path tempDir;

  @Mock private SongService songService;
  @Mock private AssetGateway assetGateway;
  @Mock private YoutubeMusicProvider youtubeProvider;
  @Mock private SpotifyMusicProvider spotifyProvider;
  @Mock private AppleMusicProvider appleMusicProvider;
  @InjectMocks private SongEditorServiceImpl songEditorService;

  @Test
  void saveSongCropsSnippetAndAnswerSeparately() throws Exception {
    givenDraft();

    songEditorService.saveSong(draftId, request(SNIPPET, ANSWER));

    final ArgumentCaptor<SongEntity> song = ArgumentCaptor.forClass(SongEntity.class);
    final ArgumentCaptor<byte[]> snippet = ArgumentCaptor.forClass(byte[].class);
    final ArgumentCaptor<byte[]> answer = ArgumentCaptor.forClass(byte[].class);
    verify(songService).createSong(song.capture(), snippet.capture(), answer.capture());
    assertEquals(draftId, song.getValue().getId());
    assertEquals(0.5, song.getValue().getSnippetDuration());
    assertEquals(1.0, song.getValue().getAnswerDuration());
    assertEquals(0, snippet.getValue()[100]);
    assertEquals(38, answer.getValue()[100]);
    verify(assetGateway).removeDraftMp3(draftId);
  }

  @ParameterizedTest
  @CsvSource({",1", "0,", "-1,1", "1,1", "2,1", "NaN,1", "0,NaN", "0,Infinity"})
  void saveSongRejectsInvalidRange(final Double start, final Double end) {
    final SaveSongRequest request = request(SNIPPET, new Mp3CropRange(start, end));

    assertThrows(
        InvalidArgumentException.class, () -> songEditorService.saveSong(draftId, request));

    verifyNoInteractions(songService, assetGateway);
  }

  @Test
  void saveSongKeepsDraftWhenSongCannotBeCreated() throws Exception {
    givenDraft();
    doThrow(unavailable()).when(songService).createSong(any(), any(), any());

    assertThrows(
        AssetAccessException.class,
        () -> songEditorService.saveSong(draftId, request(SNIPPET, ANSWER)));

    verify(assetGateway, never()).removeDraftMp3(any());
  }

  @Test
  void saveSongSucceedsWhenDraftCannotBeRemoved() throws Exception {
    givenDraft();
    doThrow(unavailable()).when(assetGateway).removeDraftMp3(draftId);

    songEditorService.saveSong(draftId, request(SNIPPET, ANSWER));

    verify(songService).createSong(any(), any(), any());
  }

  @Test
  void searchKeepsOtherResultsWhenOneProviderFails() throws Exception {
    givenProviderTypes();
    final List<SongSearchResult> songs = List.of(new SongSearchResult("url", "image", "Song"));
    when(youtubeProvider.search("song")).thenReturn(songs);
    when(spotifyProvider.search("song")).thenThrow(new IllegalStateException("Offline"));
    when(appleMusicProvider.search("song")).thenReturn(List.of());

    assertEquals(new SongSearchResponse(songs, null, List.of()), songEditorService.search("song"));
  }

  @Test
  void repeatedSearchCallsOnlyTheFailedProviderAgain() throws Exception {
    givenProviderTypes();
    final List<SongSearchResult> youtubeSongs =
        List.of(new SongSearchResult("url", "image", "YouTube"));
    final List<SongSearchResult> spotifySongs =
        List.of(new SongSearchResult("url", "image", "Spotify"));
    when(youtubeProvider.search("song")).thenReturn(youtubeSongs);
    when(spotifyProvider.search("song"))
        .thenThrow(new IllegalStateException("Offline"))
        .thenReturn(spotifySongs);
    when(appleMusicProvider.search("song")).thenReturn(List.of());

    songEditorService.search("song");

    assertEquals(
        new SongSearchResponse(youtubeSongs, spotifySongs, List.of()),
        songEditorService.search("song"));
    verify(youtubeProvider).search("song");
    verify(spotifyProvider, times(2)).search("song");
    verify(appleMusicProvider).search("song");
  }

  @Test
  void canceledSearchIsNotCached() throws Exception {
    givenProviderTypes();
    final List<SongSearchResult> songs = List.of(new SongSearchResult("url", "image", "Song"));
    when(youtubeProvider.search("song"))
        .thenAnswer(call -> {
          Thread.currentThread().interrupt();
          return List.of();
        })
        .thenReturn(songs);

    songEditorService.search("song");

    assertEquals(songs, songEditorService.search("song").youtubeResults());
  }

  @Test
  void searchDoesNotWaitForTheSameSearchOfAnotherRequest() throws Exception {
    givenProviderTypes();
    final CountDownLatch searching = new CountDownLatch(1);
    final CountDownLatch finishSearch = new CountDownLatch(1);
    when(youtubeProvider.search("song"))
        .thenAnswer(call -> {
          searching.countDown();
          finishSearch.await(5, TimeUnit.SECONDS);
          return List.of();
        })
        .thenReturn(List.of());

    final Thread slowSearch = start(() -> songEditorService.search("song"));
    assertTrue(searching.await(5, TimeUnit.SECONDS));
    final Thread nextSearch = start(() -> songEditorService.search("song"));

    assertTrue(nextSearch.join(Duration.ofSeconds(2)));
    finishSearch.countDown();
    assertTrue(slowSearch.join(Duration.ofSeconds(5)));
  }

  @Test
  void createDraftRequiresExactlyOneSource() {
    final MultipartFile file = new MockMultipartFile("file", new byte[] {1});

    assertThrows(MissingArgumentException.class, () -> songEditorService.createDraft(null, null));
    assertThrows(MissingArgumentException.class, () -> songEditorService.createDraft("url", file));
  }

  @Test
  void draftChangesWaitForRunningSave() throws Exception {
    givenDraft();
    final CountDownLatch saving = new CountDownLatch(1);
    final CountDownLatch finishSave = new CountDownLatch(1);
    doAnswer(
            call -> {
              saving.countDown();
              assertTrue(finishSave.await(5, TimeUnit.SECONDS));
              return null;
            })
        .when(songService)
        .createSong(any(), any(), any());
    final UUID otherDraftId = UUID.randomUUID();
    final MultipartFile file = new MockMultipartFile("file", new byte[] {1});

    final Thread save = start(() -> songEditorService.saveSong(draftId, request(SNIPPET, ANSWER)));
    assertTrue(saving.await(5, TimeUnit.SECONDS));
    final Thread discard = start(() -> songEditorService.discardDraft(otherDraftId));
    final Thread upload = start(() -> songEditorService.createDraft(null, file));

    assertFalse(discard.join(Duration.ofMillis(200)));
    assertFalse(upload.join(Duration.ofMillis(200)));
    verify(assetGateway, never()).removeDraftMp3(any());
    verify(assetGateway, never()).saveDraftMp3(any(MultipartFile.class));
    finishSave.countDown();
    assertTrue(save.join(Duration.ofSeconds(5)));
    assertTrue(discard.join(Duration.ofSeconds(5)));
    assertTrue(upload.join(Duration.ofSeconds(5)));
    verify(assetGateway).removeDraftMp3(otherDraftId);
    verify(assetGateway).saveDraftMp3(file);
  }

  private void givenProviderTypes() {
    when(youtubeProvider.getType()).thenReturn(MusicProviderType.YOUTUBE);
    when(spotifyProvider.getType()).thenReturn(MusicProviderType.SPOTIFY);
    when(appleMusicProvider.getType()).thenReturn(MusicProviderType.APPLE_MUSIC);
  }

  private void givenDraft() throws Exception {
    final Path draft = Files.write(tempDir.resolve("draft"), mp3(100));
    when(assetGateway.readDraftMp3(draftId)).thenReturn(new FileSystemResource(draft));
  }

  private static SaveSongRequest request(final Mp3CropRange snippet, final Mp3CropRange answer) {
    return new SaveSongRequest(snippet, answer, "Artist", "Song");
  }

  private static AssetAccessException unavailable() {
    return new AssetAccessException(AssetAccessException.Reason.UNREADABLE, "Disk is full");
  }

  private static Thread start(final ThrowingRunnable action) {
    return Thread.ofVirtual()
        .start(() -> {
          try {
            action.run();
          } catch (Exception e) {
            throw new IllegalStateException(e);
          }
        });
  }

  private interface ThrowingRunnable {
    void run() throws Exception;
  }
}
