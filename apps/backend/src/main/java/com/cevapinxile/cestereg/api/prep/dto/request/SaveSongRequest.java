/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.request;

/**
 * Song metadata and the parts of the draft MP3 used as its snippet and answer.
 *
 * @param snippet part played as the question
 * @param answer part played when the song is revealed
 * @param authors song authors
 * @param title song title
 * @author denijal
 */
public record SaveSongRequest(
    Mp3CropRange snippet, Mp3CropRange answer, String authors, String title) {}
