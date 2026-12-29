/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.repository;

import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.persistence.entity.TrackEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author denijal
 */
public interface TrackRepository extends JpaRepository<TrackEntity, UUID> {

  Optional<TrackEntity> findByAlbumAndSong(AlbumEntity album, SongEntity song);

  /**
   * Finds tracks whose album and song are not deleted. The tracks themselves can be deleted.
   *
   * @param ids track IDs
   * @return matching tracks, with their album and song
   */
  List<TrackEntity> findAllChangeable(Collection<UUID> ids);

  List<TrackEntity> findByAlbumsAndSongs(
      Collection<AlbumEntity> albums, Collection<SongEntity> songs);
}
