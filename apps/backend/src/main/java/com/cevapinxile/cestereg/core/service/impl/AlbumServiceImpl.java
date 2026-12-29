/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.core.service.impl;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.service.AlbumService;
import com.cevapinxile.cestereg.core.service.support.Paging;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/*
 * @author denijal
 */
@Service
public class AlbumServiceImpl implements AlbumService {

  @Autowired private AlbumRepository albumRepository;

  @Autowired private SongRepository songRepository;

  @Override
  public PageResponse<AlbumPreview> getAlbums(
      final String search,
      final UUID withSong,
      final UUID withoutSong,
      final int page,
      final int size)
      throws DerivedException {
    return new PageResponse<>(
        albumRepository.findPage(search, withSong, withoutSong, Paging.of(page, size)));
  }

  @Override
  public AlbumDetailsResponse getAlbumDetails(final UUID albumId) throws DerivedException {
    final AlbumEntity album = findAlbum(albumId);
    return new AlbumDetailsResponse(
        album.getId(),
        album.getName(),
        album.getCustomQuestion(),
        album.getChangedAt(),
        new PageResponse<>(
            songRepository.findPage("", albumId, null, Paging.of(0, Paging.DEFAULT_SIZE))));
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public UUID createAlbum(final SaveAlbumRequest request) throws DerivedException {
    if (StringUtils.isBlank(request.name())) {
      throw new MissingArgumentException("Album name must be given");
    }

    songRepository.lockCatalog();
    final AlbumEntity album = new AlbumEntity(UUID.randomUUID(), request);
    albumRepository.saveAndFlush(album);
    return album.getId();
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void updateAlbum(final UUID albumId, final SaveAlbumRequest request)
      throws DerivedException {
    if (StringUtils.isBlank(request.name())) {
      throw new MissingArgumentException("Album name must be given");
    }

    songRepository.lockCatalog();
    final AlbumEntity album = findAlbum(albumId);
    final LocalDateTime now = LocalDateTime.now();
    boolean changed =
        !request.name().equals(album.getName())
            || !Objects.equals(request.customQuestion(), album.getCustomQuestion());
    album.setName(request.name());
    album.setCustomQuestion(request.customQuestion());

    if (Boolean.TRUE.equals(request.removeCustomAnswers()) && request.customQuestion() == null) {
      for (final TrackEntity track : album.getTrackList()) {
        if (track.getDeleted() || track.getCustomAnswer() == null) {
          continue;
        }
        track.setCustomAnswer(null);
        updateSongChangedAt(track, now);
        changed = true;
      }
    }

    if (changed) {
      album.setChangedAt(now);
    }
    // Also writes the tracks and songs, because they were loaded in this transaction
    albumRepository.saveAndFlush(album);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void deleteAlbum(final UUID albumId) throws DerivedException {
    songRepository.lockCatalog();
    final AlbumEntity album = findAlbum(albumId);
    final LocalDateTime now = LocalDateTime.now();
    album.setDeleted(true);
    album.setChangedAt(now);

    for (final TrackEntity track : album.getTrackList()) {
      if (track.getDeleted()) {
        continue;
      }
      track.setDeleted(true);
      updateSongChangedAt(track, now);
    }

    // Also writes the tracks and songs, because they were loaded in this transaction
    albumRepository.saveAndFlush(album);
  }

  private void updateSongChangedAt(final TrackEntity track, final LocalDateTime now) {
    if (track.getSongId() != null) {
      track.getSongId().setChangedAt(now);
    }
  }

  private AlbumEntity findAlbum(final UUID albumId) throws DerivedException {
    return albumRepository
        .findActive(albumId)
        .orElseThrow(() ->
            new InvalidReferencedObjectException("Album with id " + albumId + " does not exist"));
  }
}
