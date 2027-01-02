/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

import com.cevapinxile.cestereg.api.quiz.dto.request.AlbumIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.TeamIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.LastCategory;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.persistence.entity.GameEntity;
import java.util.UUID;

/*
 * @author denijal
 */
public interface CategoryService {

  /**
   * Adds an album to an upcoming game.
   *
   * @param roomCode room identifier
   * @param request album to add
   * @return ID of the new category
   * @throws DerivedException if the game was already started, or the album is unknown or was
   *     already added
   */
  UUID addCategory(String roomCode, AlbumIdRequest request) throws DerivedException;

  void removeCategory(UUID categoryId, String roomCode) throws DerivedException;

  LastCategory pickAlbum(UUID categoryId, TeamIdRequest par, String roomCode)
      throws DerivedException;

  void startCategory(UUID categoryId, String roomCode) throws DerivedException;

  int finishAndNext(GameEntity game) throws DerivedException;
}
