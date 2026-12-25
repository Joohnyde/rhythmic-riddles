/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.prep.service;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResponse;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * @author denijal
 */
public interface SongEditorService {

  SongSearchResponse search(String term) throws InterruptedException, DerivedException;

  UUID createDraft(String url, MultipartFile file) throws DerivedException;

  Optional<UUID> findCurrentDraftId() throws DerivedException;

  Resource readDraftMp3(UUID draftId) throws DerivedException;

  void saveSong(UUID draftId, SaveSongRequest request) throws DerivedException;

  void discardDraft(UUID draftId) throws DerivedException;
}
