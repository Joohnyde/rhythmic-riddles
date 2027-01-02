/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.request;

import java.util.List;
import java.util.UUID;

/**
 * Configuration of a new game.
 *
 * @param maxSongs number of songs per album, null for the default
 * @param maxAlbums number of albums to play, null for the default
 * @param albumIds albums to choose from, null for none yet
 * @author denijal
 */
public record CreateGameRequest(Integer maxSongs, Integer maxAlbums, List<UUID> albumIds) {

  public CreateGameRequest {
    albumIds = albumIds == null ? List.of() : albumIds;
  }

  public CreateGameRequest(final Integer maxSongs, final Integer maxAlbums) {
    this(maxSongs, maxAlbums, null);
  }
}
