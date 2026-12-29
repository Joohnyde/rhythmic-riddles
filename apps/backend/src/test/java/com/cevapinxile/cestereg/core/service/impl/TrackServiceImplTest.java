package com.cevapinxile.cestereg.core.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange.Action;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import com.cevapinxile.cestereg.persistence.repository.TrackRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TrackServiceImplTest {

  private final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), "Album");
  private final SongEntity song = new SongEntity(UUID.randomUUID());
  private final UUID trackId = UUID.randomUUID();

  @Mock private AlbumRepository albumRepository;
  @Mock private SongRepository songRepository;
  @Mock private TrackRepository trackRepository;

  @InjectMocks private TrackServiceImpl trackService;

  @BeforeEach
  void setUp() {
    lenient().when(albumRepository.findAllActive(Set.of(album.getId()))).thenReturn(List.of(album));
    lenient().when(songRepository.findAllActive(Set.of(song.getId()))).thenReturn(List.of(song));
  }

  @ParameterizedTest
  @CsvSource(
      value = {"Answer,Answer", "' ',null", "null,null"},
      nullValues = "null")
  void addCreatesAMissingTrack(final String requested, final String stored) throws Exception {
    change(Action.ADD, requested);

    final ArgumentCaptor<TrackEntity> created = ArgumentCaptor.forClass(TrackEntity.class);
    verify(trackRepository).save(created.capture());
    assertSame(album, created.getValue().getAlbumId());
    assertSame(song, created.getValue().getSongId());
    assertEquals(stored, created.getValue().getCustomAnswer());
    assertTouched();
  }

  @Test
  void addRestoresADeletedTrackWithTheRequestedAnswer() throws Exception {
    final TrackEntity track = givenTrack("Old answer", true);

    change(Action.ADD, null);

    assertFalse(track.getDeleted());
    assertNull(track.getCustomAnswer());
    verify(trackRepository, never()).save(any());
    assertTouched();
  }

  @Test
  void addKeepsAnActiveTrack() throws Exception {
    final TrackEntity track = givenTrack("Answer", false);

    change(Action.ADD, "New answer");

    assertEquals("Answer", track.getCustomAnswer());
    assertNotTouched();
  }

  @Test
  void updateReplacesTheAnswer() throws Exception {
    final TrackEntity track = givenTrack("Answer", false);

    change(Action.UPDATE, " ");

    assertNull(track.getCustomAnswer());
    assertTouched();
  }

  @Test
  void updateWithTheSameAnswerDoesNothing() throws Exception {
    givenTrack("Answer", false);

    change(Action.UPDATE, "Answer");

    assertNotTouched();
  }

  @Test
  void updateRequiresAnActiveTrack() {
    givenTrack("Answer", true);

    assertThrows(InvalidReferencedObjectException.class, () -> change(Action.UPDATE, "New answer"));
  }

  @Test
  void removeMarksAnActiveTrackAsDeleted() throws Exception {
    final TrackEntity track = givenTrack("Answer", false);

    change(Action.REMOVE, null);

    assertTrue(track.getDeleted());
    assertTouched();
  }

  @Test
  void removeKeepsADeletedTrack() throws Exception {
    givenTrack("Answer", true);

    change(Action.REMOVE, null);

    assertNotTouched();
  }

  @Test
  void addRequiresAnExistingAlbumAndSong() {
    final UUID missing = UUID.randomUUID();

    assertThrows(
        InvalidReferencedObjectException.class,
        () -> trackService.changeTracks(List.of(add(missing, song.getId(), null))));
    assertThrows(
        InvalidReferencedObjectException.class,
        () -> trackService.changeTracks(List.of(add(album.getId(), missing, null))));
  }

  @ParameterizedTest
  @EnumSource(value = Action.class, names = "ADD", mode = EnumSource.Mode.EXCLUDE)
  void updateAndRemoveRequireAnExistingTrack(final Action action) {
    assertThrows(InvalidReferencedObjectException.class, () -> change(action, null));
  }

  @ParameterizedTest
  @EnumSource(Action.class)
  void theSameAlbumAndSongCannotBeChangedTwice(final Action action) {
    givenTrack("Answer", false);
    final TrackChange first =
        new TrackChange(action, trackId, album.getId(), song.getId(), "New answer");

    for (final TrackChange second :
        List.of(
            add(album.getId(), song.getId(), null),
            new TrackChange(Action.REMOVE, trackId, null, null, null))) {
      assertThrows(
          InvalidArgumentException.class, () -> trackService.changeTracks(List.of(first, second)));
    }
  }

  @Test
  void emptyListsAndIncompleteChangesAreRejected() {
    final UUID id = UUID.randomUUID();

    assertThrows(MissingArgumentException.class, () -> trackService.changeTracks(List.of()));
    for (final TrackChange change :
        Arrays.asList(
            null,
            new TrackChange(null, id, id, id, null),
            new TrackChange(Action.ADD, id, null, id, null),
            new TrackChange(Action.ADD, id, id, null, null),
            new TrackChange(Action.UPDATE, null, id, id, null),
            new TrackChange(Action.REMOVE, null, id, id, null))) {
      assertThrows(
          MissingArgumentException.class, () -> trackService.changeTracks(Arrays.asList(change)));
    }

    verifyNoInteractions(trackRepository);
  }

  private void change(final Action action, final String customAnswer) throws Exception {
    trackService.changeTracks(
        List.of(
            action == Action.ADD
                ? add(album.getId(), song.getId(), customAnswer)
                : new TrackChange(action, trackId, null, null, customAnswer)));
  }

  private TrackChange add(final UUID albumId, final UUID songId, final String customAnswer) {
    return new TrackChange(Action.ADD, null, albumId, songId, customAnswer);
  }

  private TrackEntity givenTrack(final String customAnswer, final boolean deleted) {
    final TrackEntity track = new TrackEntity(trackId);
    track.setAlbumId(album);
    track.setSongId(song);
    track.setCustomAnswer(customAnswer);
    track.setDeleted(deleted);
    lenient().when(trackRepository.findByAlbumsAndSongs(any(), any())).thenReturn(List.of(track));
    lenient().when(trackRepository.findAllChangeable(Set.of(trackId))).thenReturn(List.of(track));
    return track;
  }

  private void assertTouched() {
    assertNotNull(album.getChangedAt());
    assertEquals(album.getChangedAt(), song.getChangedAt());
  }

  private void assertNotTouched() {
    assertNull(album.getChangedAt());
    assertNull(song.getChangedAt());
  }
}
