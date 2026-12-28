/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Song metadata and the albums that contain it.
 *
 * @param id song ID
 * @param authors song authors
 * @param title song title
 * @param albums albums that contain the song
 * @param changedAt last change in server time, null for songs created before it was tracked
 * @author denijal
 */
public record SongDetailsResponse(
    UUID id, String authors, String title, List<AlbumPreview> albums, LocalDateTime changedAt) {}
