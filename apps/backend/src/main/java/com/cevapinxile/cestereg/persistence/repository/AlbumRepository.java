/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.repository;

import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author denijal
 */
public interface AlbumRepository extends JpaRepository<AlbumEntity, UUID> {

  Optional<AlbumEntity> findActive(UUID id);

  List<AlbumEntity> findAllActive(Collection<UUID> ids);

  /**
   * Lists active albums by name.
   *
   * @param search part of the album name, empty for all
   * @param withSong only albums that contain this song, null for all
   * @param withoutSong only albums that do not contain this song, null for all
   * @param pageable requested page
   * @return matching albums, with the track ID and custom answer of withSong
   */
  Page<AlbumPreview> findPage(String search, UUID withSong, UUID withoutSong, Pageable pageable);
}
