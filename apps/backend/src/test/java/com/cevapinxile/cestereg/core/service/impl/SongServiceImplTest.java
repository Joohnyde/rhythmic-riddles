package com.cevapinxile.cestereg.core.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.gateway.BroadcastGateway;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.GameRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import com.cevapinxile.cestereg.persistence.repository.TeamRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

public class SongServiceImplTest {

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongAssetGatewayDelegation {
    @Mock private AssetGateway assetGateway;

    @InjectMocks private SongServiceImpl songService;

    @Test
    void playSnippetDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] expected = new byte[] {1, 2, 3};
      when(assetGateway.readSnippetMp3(songId)).thenReturn(expected);

      final byte[] actual = songService.playSnippet(songId);

      assertArrayEquals(expected, actual);
      verify(assetGateway).readSnippetMp3(songId);
    }

    @Test
    void playAnswerDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] expected = new byte[] {4, 5, 6};
      when(assetGateway.readAnswerMp3(songId)).thenReturn(expected);

      final byte[] actual = songService.playAnswer(songId);

      assertArrayEquals(expected, actual);
      verify(assetGateway).readAnswerMp3(songId);
    }
  }

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongAssetGatewayPayloads {
    @Mock private AssetGateway assetGateway;

    @InjectMocks private SongServiceImpl songService;

    @Test
    void playSnippetDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] payload = new byte[] {1, 2, 3};
      when(assetGateway.readSnippetMp3(songId)).thenReturn(payload);

      assertArrayEquals(payload, songService.playSnippet(songId));
      verify(assetGateway).readSnippetMp3(songId);
    }

    @Test
    void playAnswerDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] payload = new byte[] {9, 8, 7};
      when(assetGateway.readAnswerMp3(songId)).thenReturn(payload);

      assertArrayEquals(payload, songService.playAnswer(songId));
      verify(assetGateway).readAnswerMp3(songId);
    }
  }

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongCombinedGatewayDelegation {
    @Mock private BroadcastGateway broadcastGateway;
    @Mock private TeamRepository teamRepository;
    @Mock private GameRepository gameRepository;
    @InjectMocks private TeamServiceImpl teamService;

    @Mock private AssetGateway assetGateway;
    @InjectMocks private SongServiceImpl songService;

    @Test
    void playSnippetAndAnswerDelegateToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] snippet = new byte[] {1, 2, 3};
      final byte[] answer = new byte[] {4, 5};
      when(assetGateway.readSnippetMp3(songId)).thenReturn(snippet);
      when(assetGateway.readAnswerMp3(songId)).thenReturn(answer);

      assertArrayEquals(snippet, songService.playSnippet(songId));
      assertArrayEquals(answer, songService.playAnswer(songId));
      verify(assetGateway).readSnippetMp3(songId);
      verify(assetGateway).readAnswerMp3(songId);
    }
  }

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongReturnValueRegression {
    @Mock private BroadcastGateway broadcastGateway;
    @Mock private TeamRepository teamRepository;
    @Mock private GameRepository gameRepository;
    @Mock private AssetGateway assetGateway;

    @InjectMocks private TeamServiceImpl teamService;
    @InjectMocks private SongServiceImpl songService;

    @Test
    void playSnippetDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] content = new byte[] {1, 2, 3};
      when(assetGateway.readSnippetMp3(songId)).thenReturn(content);

      final byte[] result = songService.playSnippet(songId);

      assertSame(content, result);
    }

    @Test
    void playAnswerDelegatesToAssetGateway() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] content = new byte[] {4, 5, 6};
      when(assetGateway.readAnswerMp3(songId)).thenReturn(content);

      final byte[] result = songService.playAnswer(songId);

      assertSame(content, result);
    }
  }

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongExactBytePayloads {
    @Mock private BroadcastGateway broadcastGateway;
    @Mock private TeamRepository teamRepository;
    @Mock private GameRepository gameRepository;
    @Mock private AssetGateway assetGateway;

    @InjectMocks private TeamServiceImpl teamService;
    @InjectMocks private SongServiceImpl songService;

    @Test
    void playSnippetAndAnswerReturnExactGatewayBytes() throws Exception {
      final UUID songId = UUID.randomUUID();
      final byte[] snippet = new byte[] {1, 2};
      final byte[] answer = new byte[] {3, 4};
      when(assetGateway.readSnippetMp3(songId)).thenReturn(snippet);
      when(assetGateway.readAnswerMp3(songId)).thenReturn(answer);

      assertSame(snippet, songService.playSnippet(songId));
      assertSame(answer, songService.playAnswer(songId));
    }
  }

  @Nested
  @ExtendWith(MockitoExtension.class)
  class SongManagement {
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 1, 1, 12, 0);

    @Mock private SongRepository songRepository;
    @Mock private AssetGateway assetGateway;

    @InjectMocks private SongServiceImpl songService;

    @Test
    void songDetailsContainMetadataAlbumsAndLastChange() throws Exception {
      final AlbumEntity first = new AlbumEntity(UUID.randomUUID(), "First");
      final AlbumEntity second = new AlbumEntity(UUID.randomUUID(), "Second");
      final SongEntity song = givenSong(track(first), track(second));

      assertEquals(
          new SongDetailsResponse(
              song.getId(),
              "Artist",
              "Song",
              List.of(
                  new AlbumPreview(first.getId(), "First"),
                  new AlbumPreview(second.getId(), "Second")),
              CREATED_AT),
          songService.getSongDetails(song.getId()));
    }

    @Test
    void songDetailsSkipDeletedTracksDeletedAlbumsAndTracksWithoutAlbum() throws Exception {
      final TrackEntity deletedTrack = track(new AlbumEntity(UUID.randomUUID(), "Removed from"));
      deletedTrack.setDeleted(true);
      final AlbumEntity deletedAlbum = new AlbumEntity(UUID.randomUUID(), "Deleted");
      deletedAlbum.setDeleted(true);
      final SongEntity song = givenSong(deletedTrack, track(deletedAlbum), track(null));

      assertEquals(List.of(), songService.getSongDetails(song.getId()).albums());
    }

    @Test
    void songDetailsListAnAlbumOnceEvenIfItContainsTheSongTwice() throws Exception {
      final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), "Album");
      final SongEntity song = givenSong(track(album), track(album));

      assertEquals(1, songService.getSongDetails(song.getId()).albums().size());
    }

    @Test
    void songDetailsSupportSongsWithoutAlbumsOrLastChange() throws Exception {
      final SongEntity song = givenSong();
      song.setChangedAt(null);

      final SongDetailsResponse details = songService.getSongDetails(song.getId());

      assertEquals(List.of(), details.albums());
      assertNull(details.changedAt());
    }

    @Test
    void updateReplacesMetadataAndLastChangeOnly() throws Exception {
      final TrackEntity track = track(new AlbumEntity(UUID.randomUUID(), "Album"));
      final SongEntity song = givenSong(track);
      song.setSnippetDuration(20.0);

      songService.updateSong(song.getId(), new UpdateSongRequest("New artist", "New title"));

      assertEquals("New artist", song.getAuthors());
      assertEquals("New title", song.getName());
      assertTrue(song.getChangedAt().isAfter(CREATED_AT));
      assertEquals(20.0, song.getSnippetDuration());
      assertFalse(song.getDeleted());
      assertFalse(track.getDeleted());
      verify(songRepository).saveAndFlush(song);
    }

    @ParameterizedTest
    @CsvSource(
        value = {"null,Song", "'',Song", "' ',Song", "Artist,null", "Artist,' '"},
        nullValues = "null")
    void updateRejectsMissingMetadata(final String authors, final String title) {
      assertThrows(
          MissingArgumentException.class,
          () -> songService.updateSong(UUID.randomUUID(), new UpdateSongRequest(authors, title)));

      verify(songRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteMarksSongAndTracksAndTouchesAlbums() throws Exception {
      final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), "Album");
      final TrackEntity track = track(album);
      final TrackEntity trackWithoutAlbum = track(null);
      final SongEntity song = givenSong(trackWithoutAlbum, track);

      songService.deleteSong(song.getId());

      assertTrue(song.getDeleted());
      assertTrue(song.getChangedAt().isAfter(CREATED_AT));
      assertTrue(track.getDeleted());
      assertTrue(trackWithoutAlbum.getDeleted());
      assertEquals(song.getChangedAt(), album.getChangedAt());
      assertFalse(album.getDeleted());
      verify(songRepository).saveAndFlush(song);
    }

    @Test
    void deleteDoesNotTouchAlbumsTheSongWasAlreadyRemovedFrom() throws Exception {
      final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), "Album");
      final TrackEntity track = track(album);
      track.setDeleted(true);
      final SongEntity song = givenSong(track);

      songService.deleteSong(song.getId());

      assertNull(album.getChangedAt());
    }

    @Test
    void deleteKeepsMp3sForGamesThatAlreadyScheduledTheSong() throws Exception {
      final SongEntity song = givenSong();

      songService.deleteSong(song.getId());

      verify(assetGateway, never()).removeSongMp3s(any());
    }

    @Test
    void missingOrDeletedSongsCannotBeReadUpdatedOrDeleted() {
      final UUID songId = UUID.randomUUID();
      when(songRepository.findByIdAndDeletedFalse(songId)).thenReturn(Optional.empty());

      assertThrows(
          InvalidReferencedObjectException.class, () -> songService.getSongDetails(songId));
      assertThrows(
          InvalidReferencedObjectException.class,
          () -> songService.updateSong(songId, new UpdateSongRequest("Artist", "Song")));
      assertThrows(InvalidReferencedObjectException.class, () -> songService.deleteSong(songId));

      verify(songRepository, never()).saveAndFlush(any());
    }

    private SongEntity givenSong(final TrackEntity... tracks) {
      final SongEntity song = new SongEntity(UUID.randomUUID());
      song.setAuthors("Artist");
      song.setName("Song");
      song.setChangedAt(CREATED_AT);
      song.setTrackList(List.of(tracks));
      when(songRepository.findByIdAndDeletedFalse(song.getId())).thenReturn(Optional.of(song));
      return song;
    }

    private TrackEntity track(final AlbumEntity album) {
      final TrackEntity track = new TrackEntity(UUID.randomUUID());
      track.setAlbumId(album);
      return track;
    }
  }
}
