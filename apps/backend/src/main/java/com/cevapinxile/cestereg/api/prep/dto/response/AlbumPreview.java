/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import java.util.UUID;

/**
 * Album that contains a song.
 *
 * @param id album ID
 * @param name display name
 * @author denijal
 */
public record AlbumPreview(UUID id, String name) {

  public AlbumPreview(final AlbumEntity album) {
    this(album.getId(), album.getName());
  }
}
