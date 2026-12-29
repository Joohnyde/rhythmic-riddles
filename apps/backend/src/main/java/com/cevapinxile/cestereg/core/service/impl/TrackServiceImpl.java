/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.core.service.impl;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.service.TrackService;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import com.cevapinxile.cestereg.persistence.repository.TrackRepository;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/*
 * @author denijal
 */
@Service
public class TrackServiceImpl implements TrackService {

  @Autowired private AlbumRepository albumRepository;

  @Autowired private SongRepository songRepository;

  @Autowired private TrackRepository trackRepository;

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void changeTracks(final List<TrackChange> changes) throws DerivedException {
    validate(changes);

    songRepository.lockCatalog();
    final Map<UUID, AlbumEntity> albums =
        albumRepository.findAllActive(ids(changes, TrackChange::albumId)).stream()
            .collect(Collectors.toMap(AlbumEntity::getId, Function.identity()));
    final Map<UUID, SongEntity> songs =
        songRepository.findAllActive(ids(changes, TrackChange::songId)).stream()
            .collect(Collectors.toMap(SongEntity::getId, Function.identity()));
    final Map<TrackKey, TrackEntity> tracksToAdd =
        trackRepository.findByAlbumsAndSongs(albums.values(), songs.values()).stream()
            .collect(
                Collectors.toMap(
                    track -> new TrackKey(track.getAlbumId().getId(), track.getSongId().getId()),
                    Function.identity()));
    final Map<UUID, TrackEntity> tracksToChange =
        trackRepository.findAllChangeable(ids(changes, TrackChange::trackId)).stream()
            .collect(Collectors.toMap(TrackEntity::getId, Function.identity()));

    final LocalDateTime now = LocalDateTime.now();
    final Set<TrackKey> changedKeys = new HashSet<>();
    for (final TrackChange change : changes) {
      final AlbumEntity album;
      final SongEntity song;
      final TrackEntity track;
      if (change.action() == TrackChange.Action.ADD) {
        album = find(albums, change.albumId(), "Album");
        song = find(songs, change.songId(), "Song");
        track = tracksToAdd.get(new TrackKey(album.getId(), song.getId()));
      } else {
        track = find(tracksToChange, change.trackId(), "Track");
        album = track.getAlbumId();
        song = track.getSongId();
      }

      if (!changedKeys.add(new TrackKey(album.getId(), song.getId()))) {
        throw new InvalidArgumentException("Each song can be changed only once per album");
      }
      if (applyChange(change, album, song, track)) {
        album.setChangedAt(now);
        song.setChangedAt(now);
      }
    }
  }

  private void validate(final List<TrackChange> changes) throws DerivedException {
    if (changes.isEmpty()) {
      throw new MissingArgumentException("At least one track change must be given");
    }

    for (final TrackChange change : changes) {
      if (change == null || change.action() == null) {
        throw new MissingArgumentException("Action must be given");
      }
      if (change.action() == TrackChange.Action.ADD) {
        if (change.albumId() == null || change.songId() == null) {
          throw new MissingArgumentException("Album ID and song ID must be given");
        }
      } else if (change.trackId() == null) {
        throw new MissingArgumentException("Track ID must be given");
      }
    }
  }

  private Set<UUID> ids(final List<TrackChange> changes, final Function<TrackChange, UUID> id) {
    return changes.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
  }

  private <T> T find(final Map<UUID, T> entities, final UUID id, final String name)
      throws DerivedException {
    final T entity = entities.get(id);
    if (entity == null) {
      throw new InvalidReferencedObjectException(name + " with id " + id + " does not exist");
    }
    return entity;
  }

  /** Returns whether the change had an effect. */
  private boolean applyChange(
      final TrackChange change,
      final AlbumEntity album,
      final SongEntity song,
      final TrackEntity track)
      throws DerivedException {
    final boolean active = track != null && !track.getDeleted();
    switch (change.action()) {
      case ADD -> {
        if (active) {
          return false;
        }
        if (track == null) {
          trackRepository.save(new TrackEntity(change, album, song));
        } else {
          track.setDeleted(false);
          track.setCustomAnswer(change.customAnswer());
        }
      }
      case UPDATE -> {
        if (!active) {
          throw new InvalidReferencedObjectException(
              "Track with id " + change.trackId() + " does not exist");
        }
        if (Objects.equals(track.getCustomAnswer(), change.customAnswer())) {
          return false;
        }
        track.setCustomAnswer(change.customAnswer());
      }
      case REMOVE -> {
        if (!active) {
          return false;
        }
        track.setDeleted(true);
      }
      default ->
          throw new InvalidArgumentException(
              "Track action " + change.action() + " is not supported");
    }
    return true;
  }

  private record TrackKey(UUID albumId, UUID songId) {}
}
