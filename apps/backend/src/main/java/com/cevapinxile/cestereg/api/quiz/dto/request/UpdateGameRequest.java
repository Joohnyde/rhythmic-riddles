/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.request;

/**
 * New parameters of a game that has not been started.
 *
 * @param maxSongs number of songs per album, null to keep it
 * @param maxAlbums number of albums to play, null to keep it
 * @author denijal
 */
public record UpdateGameRequest(Integer maxSongs, Integer maxAlbums) {}
