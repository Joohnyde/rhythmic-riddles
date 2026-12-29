/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import java.util.UUID;

/*
 * @author denijal
 */
public interface SongService {

  void createSong(SongEntity song, byte[] snippetMp3, byte[] answerMp3) throws DerivedException;

  byte[] playSnippet(UUID songId) throws DerivedException;

  byte[] playAnswer(UUID songId) throws DerivedException;

  /**
   * Lists songs by title. Unknown album IDs match nothing, or exclude nothing.
   *
   * @param search part of the authors or title, empty for all
   * @param inAlbum only songs in this album, null for all
   * @param notInAlbum only songs that are not in this album, null for all
   * @param page page number, starting at 0
   * @param size page size, from 1 to 100
   * @return matching songs, with their track ID and custom answer in inAlbum
   * @throws DerivedException if the page or size is out of range
   */
  PageResponse<SongPreview> getSongs(
      String search, UUID inAlbum, UUID notInAlbum, int page, int size) throws DerivedException;

  SongDetailsResponse getSongDetails(UUID songId) throws DerivedException;

  void updateSong(UUID songId, UpdateSongRequest request) throws DerivedException;

  /**
   * Hides the song and removes it from its albums. Rows and MP3s are kept, because games that
   * already scheduled the song still play it.
   *
   * @param songId song to delete
   * @throws DerivedException if the song does not exist or was already deleted
   */
  void deleteSong(UUID songId) throws DerivedException;
}
