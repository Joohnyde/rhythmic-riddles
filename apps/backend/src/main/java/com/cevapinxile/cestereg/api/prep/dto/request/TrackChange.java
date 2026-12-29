/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.request;

import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

/**
 * Change of one song in one album. Only adding uses the album and song ID, and only updating and
 * removing use the track ID.
 *
 * @param action what to do
 * @param trackId track to update or remove
 * @param albumId album to add the song to
 * @param songId song to add
 * @param customAnswer answer shown instead of the authors and title, null or blank for none.
 *     Ignored when removing
 * @author denijal
 */
public record TrackChange(
    Action action, UUID trackId, UUID albumId, UUID songId, String customAnswer) {

  public enum Action {
    ADD,
    UPDATE,
    REMOVE
  }

  public TrackChange {
    customAnswer = StringUtils.defaultIfBlank(customAnswer, null);
  }
}
