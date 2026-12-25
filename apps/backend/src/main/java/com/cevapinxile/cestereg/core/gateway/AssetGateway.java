/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.gateway;

import com.cevapinxile.cestereg.api.quiz.dto.response.ImageAsset;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/*
 * @author denijal
 */
public interface AssetGateway {

  // ---- Audio ----
  byte[] readSnippetMp3(UUID songId) throws DerivedException;

  byte[] readAnswerMp3(UUID songId) throws DerivedException;

  void saveSnippetMp3(UUID songId, byte[] content) throws DerivedException;

  void saveAnswerMp3(UUID songId, byte[] content) throws DerivedException;

  /**
   * Removes both clips if present. Failures are logged, not thrown.
   *
   * @param songId song whose clips are removed
   */
  void removeSongMp3s(UUID songId);

  // ---- Draft ----
  Optional<UUID> findCurrentDraftId() throws DerivedException;

  Resource readDraftMp3(UUID draftId) throws DerivedException;

  UUID saveDraftMp3(byte[] content) throws DerivedException;

  UUID saveDraftMp3(MultipartFile file) throws DerivedException;

  void removeDraftMp3(UUID draftId) throws DerivedException;

  // ---- Images (teams/albums) ----
  ImageAsset readTeamImage(UUID teamId) throws DerivedException;

  ImageAsset readAlbumImage(UUID albumId) throws DerivedException;
}
