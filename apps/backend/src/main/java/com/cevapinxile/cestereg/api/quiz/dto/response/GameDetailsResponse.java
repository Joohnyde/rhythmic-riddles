/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.response;

import java.time.LocalDateTime;

/**
 * Parameters, progress and albums of a game.
 *
 * @param code room code
 * @param stage -1 before the start, 0 to 2 while the game is ongoing, 3 once it has finished
 * @param createdAt creation in server time, null for games created before it was tracked
 * @param startedAt start in server time, null before the start
 * @param finishedAt end in server time, null before the end or if it was not tracked
 * @param maxSongs configured number of songs per album
 * @param albums assigned albums
 * @param scores teams and their scores, empty until the lobby closes
 * @param startProblem why the configuration does not allow a start, null if it does or if the game
 *     has already been started
 * @author denijal
 */
public record GameDetailsResponse(
    String code,
    int stage,
    LocalDateTime createdAt,
    LocalDateTime startedAt,
    LocalDateTime finishedAt,
    int maxSongs,
    GameAlbums albums,
    Object scores,
    String startProblem) {}
