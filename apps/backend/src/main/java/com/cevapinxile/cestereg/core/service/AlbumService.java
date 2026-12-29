/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import java.util.UUID;

/*
 * @author denijal
 */
public interface AlbumService {

  /**
   * Lists albums by name. Unknown song IDs match nothing, or exclude nothing.
   *
   * @param search part of the album name, empty for all
   * @param withSong only albums that contain this song, null for all
   * @param withoutSong only albums that do not contain this song, null for all
   * @param page page number, starting at 0
   * @param size page size, from 1 to 100
   * @return matching albums, with the track ID and custom answer of withSong
   * @throws DerivedException if the page or size is out of range
   */
  PageResponse<AlbumPreview> getAlbums(
      String search, UUID withSong, UUID withoutSong, int page, int size) throws DerivedException;

  AlbumDetailsResponse getAlbumDetails(UUID albumId) throws DerivedException;

  UUID createAlbum(SaveAlbumRequest request) throws DerivedException;

  void updateAlbum(UUID albumId, SaveAlbumRequest request) throws DerivedException;

  /**
   * Hides the album and removes its songs from it. Rows are kept, because games that already
   * scheduled its songs still play them.
   *
   * @param albumId album to delete
   * @throws DerivedException if the album does not exist or was already deleted
   */
  void deleteAlbum(UUID albumId) throws DerivedException;
}
