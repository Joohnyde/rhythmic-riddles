package com.cevapinxile.cestereg.core.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlbumServiceImplTest {

  private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 1, 1, 12, 0);

  @Mock private AlbumRepository albumRepository;
  @Mock private SongRepository songRepository;

  @InjectMocks private AlbumServiceImpl albumService;

  @Test
  void creationStoresABlankQuestionAsNull() throws Exception {
    final UUID albumId = albumService.createAlbum(new SaveAlbumRequest("Album", " ", null));

    final ArgumentCaptor<AlbumEntity> saved = ArgumentCaptor.forClass(AlbumEntity.class);
    verify(albumRepository).saveAndFlush(saved.capture());
    assertEquals(albumId, saved.getValue().getId());
    assertEquals("Album", saved.getValue().getName());
    assertNull(saved.getValue().getCustomQuestion());
    assertNotNull(saved.getValue().getChangedAt());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " "})
  void creationAndUpdateRequireAName(final String name) {
    final SaveAlbumRequest request = new SaveAlbumRequest(name, "Question", null);

    assertThrows(MissingArgumentException.class, () -> albumService.createAlbum(request));
    assertThrows(
        MissingArgumentException.class, () -> albumService.updateAlbum(UUID.randomUUID(), request));

    verifyNoInteractions(albumRepository);
  }

  @Test
  void updateReplacesNameAndQuestionButKeepsAnswers() throws Exception {
    final TrackEntity track = track("Answer", false);
    final AlbumEntity album = givenAlbum(track);

    albumService.updateAlbum(album.getId(), new SaveAlbumRequest("New name", " ", null));

    assertEquals("New name", album.getName());
    assertNull(album.getCustomQuestion());
    assertTrue(album.getChangedAt().isAfter(CREATED_AT));
    assertEquals("Answer", track.getCustomAnswer());
    assertNull(track.getSongId().getChangedAt());
  }

  @Test
  void updateWithTheSameValuesKeepsTheLastChange() throws Exception {
    final AlbumEntity album = givenAlbum(track(null, false));
    album.setCustomQuestion(null);

    albumService.updateAlbum(album.getId(), new SaveAlbumRequest("Album", null, true));

    assertEquals(CREATED_AT, album.getChangedAt());
  }

  @ParameterizedTest
  @CsvSource(
      value = {"null,true", "New question,false"},
      nullValues = "null")
  void answersAreOnlyClearedWithoutACustomQuestion(final String question, final boolean cleared)
      throws Exception {
    final TrackEntity track = track("Answer", false);
    final AlbumEntity album = givenAlbum(track);

    albumService.updateAlbum(album.getId(), new SaveAlbumRequest("Album", question, true));

    assertEquals(cleared ? null : "Answer", track.getCustomAnswer());
    assertEquals(cleared ? album.getChangedAt() : null, track.getSongId().getChangedAt());
  }

  @Test
  void clearingTouchesOnlySongsThatLoseAnAnswer() throws Exception {
    final TrackEntity withoutAnswer = track(null, false);
    final TrackEntity removed = track("Old answer", true);
    final AlbumEntity album = givenAlbum(withoutAnswer, removed);

    albumService.updateAlbum(album.getId(), new SaveAlbumRequest("Album", null, true));

    assertNull(withoutAnswer.getSongId().getChangedAt());
    assertNull(removed.getSongId().getChangedAt());
  }

  @Test
  void deletionTouchesOnlySongsThatWereStillInTheAlbum() throws Exception {
    final TrackEntity active = track(null, false);
    final TrackEntity removed = track(null, true);
    final TrackEntity withoutSong = track(null, false);
    withoutSong.setSongId(null);
    final AlbumEntity album = givenAlbum(active, removed, withoutSong);

    albumService.deleteAlbum(album.getId());

    assertTrue(album.getDeleted());
    assertTrue(album.getChangedAt().isAfter(CREATED_AT));
    assertTrue(active.getDeleted());
    assertTrue(withoutSong.getDeleted());
    assertEquals(album.getChangedAt(), active.getSongId().getChangedAt());
    assertFalse(active.getSongId().getDeleted());
    assertNull(removed.getSongId().getChangedAt());
  }

  @Test
  void missingOrDeletedAlbumsCannotBeReadUpdatedOrDeleted() {
    final UUID albumId = UUID.randomUUID();
    when(albumRepository.findActive(albumId)).thenReturn(Optional.empty());

    assertThrows(
        InvalidReferencedObjectException.class, () -> albumService.getAlbumDetails(albumId));
    assertThrows(
        InvalidReferencedObjectException.class,
        () -> albumService.updateAlbum(albumId, new SaveAlbumRequest("Album", null, null)));
    assertThrows(InvalidReferencedObjectException.class, () -> albumService.deleteAlbum(albumId));

    verify(albumRepository, never()).saveAndFlush(any());
  }

  private AlbumEntity givenAlbum(final TrackEntity... tracks) {
    final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), "Album");
    album.setCustomQuestion("Question");
    album.setChangedAt(CREATED_AT);
    album.setTrackList(List.of(tracks));
    when(albumRepository.findActive(album.getId())).thenReturn(Optional.of(album));
    return album;
  }

  private TrackEntity track(final String customAnswer, final boolean deleted) {
    final TrackEntity track = new TrackEntity(UUID.randomUUID());
    track.setSongId(new SongEntity(UUID.randomUUID()));
    track.setCustomAnswer(customAnswer);
    track.setDeleted(deleted);
    return track;
  }
}
