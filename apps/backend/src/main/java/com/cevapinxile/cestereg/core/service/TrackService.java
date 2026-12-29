/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import java.util.List;

/*
 * @author denijal
 */
public interface TrackService {

  /**
   * Adds songs to albums, changes their custom answers and removes them. Either all changes are
   * applied or none.
   *
   * @param changes changes to apply, at most one per album and song
   * @throws DerivedException if a change is incomplete or repeated, or its album, song or track
   *     does not exist
   */
  void changeTracks(List<TrackChange> changes) throws DerivedException;
}
