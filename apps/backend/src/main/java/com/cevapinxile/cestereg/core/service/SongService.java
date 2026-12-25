/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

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
}
