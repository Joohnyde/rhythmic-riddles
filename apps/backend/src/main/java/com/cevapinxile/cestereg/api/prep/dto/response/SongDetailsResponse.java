/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Song metadata and the first page of its albums.
 *
 * @param id song ID
 * @param authors song authors
 * @param title song title
 * @param changedAt last change in server time, null for songs created before it was tracked
 * @param albums first page of the albums that contain the song, with its track IDs and custom
 *     answers
 * @author denijal
 */
public record SongDetailsResponse(
    UUID id,
    String authors,
    String title,
    LocalDateTime changedAt,
    PageResponse<AlbumPreview> albums) {}
