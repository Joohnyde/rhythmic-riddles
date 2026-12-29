/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

/**
 * Album in a list.
 *
 * @param id album ID
 * @param name display name
 * @param customQuestion custom question, left out if the album uses the default one
 * @param songCount number of songs in the album
 * @param trackId track of the requested song in this album, left out if no song was requested
 * @param customAnswer custom answer of the requested song in this album, left out if there is none
 * @author denijal
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AlbumPreview(
    UUID id,
    String name,
    String customQuestion,
    long songCount,
    UUID trackId,
    String customAnswer) {}
