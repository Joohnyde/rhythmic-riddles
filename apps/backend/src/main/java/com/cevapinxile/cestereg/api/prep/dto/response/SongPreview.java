/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

/**
 * Song in a list.
 *
 * @param id song ID
 * @param authors song authors
 * @param title song title
 * @param trackId track of this song in the requested album, left out if no album was requested
 * @param customAnswer custom answer of this song in the requested album, left out if there is none
 * @author denijal
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SongPreview(
    UUID id, String authors, String title, UUID trackId, String customAnswer) {}
