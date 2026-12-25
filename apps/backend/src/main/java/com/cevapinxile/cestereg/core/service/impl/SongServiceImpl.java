/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.core.service.impl;

import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import jakarta.transaction.Transactional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/*
 * @author denijal
 */
@Service
public class SongServiceImpl implements SongService {

  @Autowired private SongRepository songRepository;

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
}
