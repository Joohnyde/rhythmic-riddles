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
 * @param createdAt creation in server time, null for games created before it was tracked
 * @param startedAt start in server time, null before the start
 * @param players number of teams
 * @param maxSongs configured number of songs per album
 * @param maxAlbums configured number of albums to play
 * @param pickedAlbums number of picked albums
 * @author denijal
 */
public record GamePreview(
    String code,
    LocalDateTime createdAt,
    LocalDateTime startedAt,
    long players,
    int maxSongs,
    int maxAlbums,
    long pickedAlbums) {}
