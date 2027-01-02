/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.repository;

import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import jakarta.transaction.Transactional;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * @author denijal
 */
public interface SongRepository extends JpaRepository<SongEntity, UUID> {

  /**
   * Lets only one transaction at a time change songs, albums and tracks, or add albums to games and
   * start them. Waits for the lock and holds it until the transaction ends. Call it before reading
   * the affected rows, because they could otherwise already be outdated.
   */
  @Transactional(Transactional.TxType.MANDATORY)
  @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(292)", nativeQuery = true)
  void lockCatalog();

  Optional<SongEntity> findActive(UUID id);

  List<SongEntity> findAllActive(Collection<UUID> ids);

  /**
   * Lists active songs by title.
   *
   * @param search part of the authors or title, empty for all
   * @param inAlbum only songs in this album, null for all
   * @param notInAlbum only songs that are not in this album, null for all
   * @param pageable requested page
   * @return matching songs, with their track ID and custom answer in inAlbum
   */
  Page<SongPreview> findPage(String search, UUID inAlbum, UUID notInAlbum, Pageable pageable);
}
