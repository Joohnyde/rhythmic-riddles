/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Album metadata and the first page of its songs.
 *
 * @param id album ID
 * @param name display name
 * @param customQuestion custom question, null for the default one
 * @param changedAt last change in server time, null for albums created before it was tracked
 * @param songs first page of the songs in the album, with their track IDs and custom answers
 * @author denijal
 */
public record AlbumDetailsResponse(
    UUID id,
    String name,
    String customQuestion,
    LocalDateTime changedAt,
    PageResponse<SongPreview> songs) {}
