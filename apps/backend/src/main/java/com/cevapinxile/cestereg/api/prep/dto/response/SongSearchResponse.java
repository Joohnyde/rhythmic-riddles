/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Search results per provider. A provider that fails or times out is left out.
 *
 * @param youtubeResults songs found on YouTube
 * @param spotifyResults songs found on Spotify
 * @param appleMusicResults songs found on Apple Music
 * @author denijal
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SongSearchResponse(
    List<SongSearchResult> youtubeResults,
    List<SongSearchResult> spotifyResults,
    List<SongSearchResult> appleMusicResults) {}
