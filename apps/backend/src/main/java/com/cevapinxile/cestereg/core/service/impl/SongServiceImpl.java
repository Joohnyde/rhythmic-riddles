/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.core.service.impl;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.support.Paging;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/*
 * @author denijal
 */
@Service
public class SongServiceImpl implements SongService {

  @Autowired private SongRepository songRepository;

  @Autowired private AlbumRepository albumRepository;

  @Autowired private AssetGateway assetGateway;

  @Override
  public byte[] playSnippet(final UUID songId) throws DerivedException {
    return assetGateway.readSnippetMp3(songId);
  }

  @Override
  public byte[] playAnswer(final UUID songId) throws DerivedException {
    return assetGateway.readAnswerMp3(songId);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void createSong(final SongEntity song, final byte[] snippetMp3, final byte[] answerMp3)
      throws DerivedException {
    songRepository.lockCatalog();
    final UUID songId = song.getId();
    // Saving would otherwise overwrite the existing song and its files
    if (songRepository.existsById(songId)) {
      throw new InvalidArgumentException("Song with id " + songId + " already exists");
    }
    songRepository.saveAndFlush(song);

    /* Files are not cleaned up after a failed commit: if only its reply was lost, the song exists
    and needs them. Otherwise they are harmless, and saving again overwrites them. */
    try {
      assetGateway.saveSnippetMp3(songId, snippetMp3);
      assetGateway.saveAnswerMp3(songId, answerMp3);
    } catch (DerivedException | RuntimeException e) {
      assetGateway.removeSongMp3s(songId);
      throw e;
    }
  }

  @Override
  public PageResponse<SongPreview> getSongs(
      final String search,
      final UUID inAlbum,
      final UUID notInAlbum,
      final int page,
      final int size)
      throws DerivedException {
    return new PageResponse<>(
        songRepository.findPage(search, inAlbum, notInAlbum, Paging.of(page, size)));
  }

  @Override
  public SongDetailsResponse getSongDetails(final UUID songId) throws DerivedException {
    final SongEntity song = findSong(songId);
    return new SongDetailsResponse(
        song.getId(),
        song.getAuthors(),
        song.getName(),
        song.getChangedAt(),
        new PageResponse<>(
            albumRepository.findPage("", songId, null, Paging.of(0, Paging.DEFAULT_SIZE))));
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void updateSong(final UUID songId, final UpdateSongRequest request)
      throws DerivedException {
    if (StringUtils.isAnyBlank(request.authors(), request.title())) {
      throw new MissingArgumentException("Song authors and title must be given");
    }

    songRepository.lockCatalog();
    final SongEntity song = findSong(songId);
    song.setAuthors(request.authors());
    song.setName(request.title());
    song.setChangedAt(LocalDateTime.now());
    songRepository.saveAndFlush(song);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void deleteSong(final UUID songId) throws DerivedException {
    songRepository.lockCatalog();
    final SongEntity song = findSong(songId);
    final LocalDateTime now = LocalDateTime.now();
    song.setDeleted(true);
    song.setChangedAt(now);

    for (final TrackEntity track : song.getTrackList()) {
      if (track.getDeleted()) {
        continue;
      }
      track.setDeleted(true);
      if (track.getAlbumId() != null) {
        track.getAlbumId().setChangedAt(now);
      }
    }

    // Also writes the tracks and albums, because they were loaded in this transaction
    songRepository.saveAndFlush(song);
  }

  private SongEntity findSong(final UUID songId) throws DerivedException {
    return songRepository
        .findActive(songId)
        .orElseThrow(() ->
            new InvalidReferencedObjectException("Song with id " + songId + " does not exist"));
  }
}
