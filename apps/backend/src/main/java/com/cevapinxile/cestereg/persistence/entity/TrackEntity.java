/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.entity;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.e2e.E2eGameFixtureRequest;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;
import java.io.Serializable;
import java.util.List;
import java.util.UUID;

/*
 * @author denijal
 */
@Entity
@Table(name = "track")
@XmlRootElement
@NamedQueries({
  @NamedQuery(name = "TrackEntity.findAll", query = "SELECT t FROM TrackEntity t"),
  @NamedQuery(
      name = "TrackEntity.findByCustomAnswer",
      query = "SELECT t FROM TrackEntity t WHERE t.customAnswer = :customAnswer"),
  @NamedQuery(
      name = "TrackEntity.findByAlbumAndSong",
      query = "SELECT t FROM TrackEntity t WHERE t.albumId = :album AND t.songId = :song"),
  @NamedQuery(
      name = "TrackEntity.findAllChangeable",
      query =
          """
          SELECT t
          FROM   TrackEntity t
          JOIN FETCH t.albumId a
          JOIN FETCH t.songId s
          WHERE  t.id IN :ids
            AND a.deleted = false
            AND s.deleted = false
          """),
  @NamedQuery(
      name = "TrackEntity.findByAlbumsAndSongs",
      query = "SELECT t FROM TrackEntity t WHERE t.albumId IN :albums AND t.songId IN :songs")
})
public class TrackEntity implements Serializable {

  private static final long serialVersionUID = 1L;
  // Seeded songs with clips, one per fixture track position
  private static final List<SongEntity> E2E_SONGS =
      List.of(
          new SongEntity(UUID.fromString("c041398e-8e63-40ed-8f17-d7f1ca8ca405")),
          new SongEntity(UUID.fromString("51ebda2d-056e-407c-8a71-352a88fa0136")),
          new SongEntity(UUID.fromString("5a5096a5-14ed-4b46-ae6f-75ce8ed8df70")));

  @Id
  @Basic(optional = false)
  @NotNull
  @Lob
  @Column(name = "id")
  private UUID id;

  @Size(max = 2147483647)
  @Column(name = "custom_answer")
  private String customAnswer;

  @Column(name = "deleted", nullable = false)
  private Boolean deleted = false;

  @OneToMany(mappedBy = "trackId")
  private List<ScheduleEntity> scheduleList;

  @JoinColumn(name = "album_id", referencedColumnName = "id")
  @ManyToOne
  private AlbumEntity albumId;

  @JoinColumn(name = "song_id", referencedColumnName = "id")
  @ManyToOne
  private SongEntity songId;

  public TrackEntity() {}

  public TrackEntity(UUID id) {
    this.id = id;
  }

  public TrackEntity(TrackChange change, AlbumEntity album, SongEntity song) {
    this.id = UUID.randomUUID();
    this.customAnswer = change.customAnswer();
    this.albumId = album;
    this.songId = song;
  }

  public TrackEntity(E2eGameFixtureRequest.Track trackFixture, AlbumEntity newAlbum, int position) {
    this.id = UUID.randomUUID();
    this.customAnswer = trackFixture.customAnswer();
    this.songId = E2E_SONGS.get(position);
    this.albumId = newAlbum;
  }

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public String getCustomAnswer() {
    return customAnswer;
  }

  public void setCustomAnswer(String customAnswer) {
    this.customAnswer = customAnswer;
  }

  public Boolean getDeleted() {
    return deleted;
  }

  public void setDeleted(Boolean deleted) {
    this.deleted = deleted;
  }

  @XmlTransient
  public List<ScheduleEntity> getScheduleList() {
    return scheduleList;
  }

  public void setScheduleList(List<ScheduleEntity> scheduleList) {
    this.scheduleList = scheduleList;
  }

  public AlbumEntity getAlbumId() {
    return albumId;
  }

  public void setAlbumId(AlbumEntity albumId) {
    this.albumId = albumId;
  }

  public SongEntity getSongId() {
    return songId;
  }

  public void setSongId(SongEntity songId) {
    this.songId = songId;
  }

  @Override
  public String toString() {
    return "com.cevapinxile.cestereg.persistence.entity.Track[ id=" + id + " ]";
  }
}
