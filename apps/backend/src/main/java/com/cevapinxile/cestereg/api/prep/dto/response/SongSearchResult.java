/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

/**
 * Song found by a music provider.
 *
 * @param url link to the song
 * @param image link to its cover image
 * @param name display name
 * @author denijal
 */
public record SongSearchResult(String url, String image, String name) {}
