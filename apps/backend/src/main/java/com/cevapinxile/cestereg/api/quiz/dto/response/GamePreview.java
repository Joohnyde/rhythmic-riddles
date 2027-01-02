/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.response;

import java.time.LocalDateTime;

/**
 * Game in a list.
 *
 * @param code room code
 * @param startedAt start in server time, null before the start
 * @param players number of teams
 * @param songs configured number of songs per album
 * @param albums configured number of albums and how many were picked
 * @author denijal
 */
public record GamePreview(
    String code, LocalDateTime startedAt, long players, GameParameter songs, GameParameter albums) {

  public GamePreview(
      final String code,
      final LocalDateTime startedAt,
      final long players,
      final int maxSongs,
      final int maxAlbums,
      final long pickedAlbums) {
    this(
        code,
        startedAt,
        players,
        new GameParameter(maxSongs),
        new GameParameter(maxAlbums, pickedAlbums));
  }
}
