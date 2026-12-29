/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.entity;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.e2e.E2eGameFixtureRequest;
import jakarta.persistence.Basic;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.xml.bind.annotation.XmlTransient;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/*
 * @author denijal
 */
@Entity
@Table(name = "album")
@NamedQueries({
  @NamedQuery(name = "AlbumEntity.findAll", query = "SELECT a FROM AlbumEntity a"),
  @NamedQuery(
      name = "AlbumEntity.findByName",
      query = "SELECT a FROM AlbumEntity a WHERE a.name = :name"),
  @NamedQuery(
      name = "AlbumEntity.findByCustomQuestion",
      query = "SELECT a FROM AlbumEntity a WHERE a.customQuestion = :customQuestion"),
  @NamedQuery(
      name = "AlbumEntity.findActive",
      query = "SELECT a FROM AlbumEntity a WHERE a.id = :id AND a.deleted = false"),
  @NamedQuery(
      name = "AlbumEntity.findAllActive",
      query = "SELECT a FROM AlbumEntity a WHERE a.id IN :ids AND a.deleted = false"),
  @NamedQuery(
      name = "AlbumEntity.findPage",
      query =
          """
          SELECT NEW com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview(
              a.id,
              a.name,
              a.customQuestion,
              (SELECT COUNT(c)
               FROM   TrackEntity c
               WHERE  c.albumId = a
                 AND c.deleted = false
                 AND c.songId.deleted = false),
              t.id,
              t.customAnswer)
          FROM   AlbumEntity a
          LEFT JOIN a.trackList t
            ON t.songId.id = :withSong
            AND t.deleted = false
            AND t.songId.deleted = false
          WHERE  a.deleted = false
            AND LOCATE(LOWER(:search), LOWER(a.name)) > 0
            AND (:withSong IS NULL OR t.id IS NOT NULL)
            AND NOT EXISTS (
              SELECT 1
              FROM   TrackEntity e
              WHERE  e.albumId = a
                AND e.songId.id = :withoutSong
                AND e.deleted = false
                AND e.songId.deleted = false)
          ORDER  BY LOWER(a.name) ASC,
                    a.id ASC
          """)
})
public class AlbumEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @Basic(optional = false)
  @NotNull
  @Lob
  @Column(name = "id")
  private UUID id;

  @Basic(optional = false)
  @NotNull
  @Size(min = 1, max = 2147483647)
  @Column(name = "name")
  private String name;

  @Size(max = 2147483647)
  @Column(name = "custom_question")
  private String customQuestion;

  @Column(name = "changed_at")
  private LocalDateTime changedAt;

  @Column(name = "deleted", nullable = false)
  private Boolean deleted = false;

  @OneToMany(cascade = CascadeType.ALL, mappedBy = "albumId")
  private List<CategoryEntity> categoryList;

  @OneToMany(mappedBy = "albumId")
  private List<TrackEntity> trackList;

  public AlbumEntity() {}

  public AlbumEntity(UUID id) {
    this.id = id;
  }

  public AlbumEntity(UUID id, String name) {
    this.id = id;
    this.name = name;
  }

  public AlbumEntity(UUID id, SaveAlbumRequest request) {
    this.id = id;
    this.name = request.name();
    this.customQuestion = request.customQuestion();
    this.changedAt = LocalDateTime.now();
  }

  public AlbumEntity(E2eGameFixtureRequest.Album albumFixture) {
    this.id = albumFixture.id();
    this.name = albumFixture.name();
    this.customQuestion = albumFixture.customQuestion();
    this.categoryList = new ArrayList<>();
    this.changedAt = LocalDateTime.now();
  }

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCustomQuestion() {
    return customQuestion;
  }

  public void setCustomQuestion(String customQuestion) {
    this.customQuestion = customQuestion;
  }

  public LocalDateTime getChangedAt() {
    return changedAt;
  }

  public void setChangedAt(LocalDateTime changedAt) {
    this.changedAt = changedAt;
  }

  public Boolean getDeleted() {
    return deleted;
  }

  public void setDeleted(Boolean deleted) {
    this.deleted = deleted;
  }

  @XmlTransient
  public List<CategoryEntity> getCategoryList() {
    return categoryList;
  }

  public void setCategoryList(List<CategoryEntity> categoryList) {
    this.categoryList = categoryList;
  }

  @XmlTransient
  public List<TrackEntity> getTrackList() {
    return trackList;
  }

  public void setTrackList(List<TrackEntity> trackList) {
    this.trackList = trackList;
  }

  @Override
  public String toString() {
    return "com.cevapinxile.cestereg.persistence.entity.Album[ id=" + id + " ]";
  }
}
