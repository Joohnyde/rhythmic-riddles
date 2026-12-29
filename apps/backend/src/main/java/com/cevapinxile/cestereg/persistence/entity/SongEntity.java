/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.entity;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import jakarta.persistence.Basic;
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
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/*
 * @author denijal
 */
// Writes only changed columns, so an edit cannot restore a song that is deleted at the same time
@DynamicUpdate
@Entity
@Table(name = "song")
@XmlRootElement
@NamedQueries({
  @NamedQuery(name = "SongEntity.findAll", query = "SELECT s FROM SongEntity s"),
  @NamedQuery(
      name = "SongEntity.findByAuthors",
      query = "SELECT s FROM SongEntity s WHERE s.authors = :authors"),
  @NamedQuery(
      name = "SongEntity.findByName",
      query = "SELECT s FROM SongEntity s WHERE s.name = :name"),
  @NamedQuery(
      name = "SongEntity.findBySnippetDuration",
      query = "SELECT s FROM SongEntity s WHERE s.snippetDuration = :snippetDuration"),
  @NamedQuery(
      name = "SongEntity.findByAnswerDuration",
      query = "SELECT s FROM SongEntity s WHERE s.answerDuration = :answerDuration"),
  @NamedQuery(
      name = "SongEntity.findActive",
      query = "SELECT s FROM SongEntity s WHERE s.id = :id AND s.deleted = false"),
  @NamedQuery(
      name = "SongEntity.findAllActive",
      query = "SELECT s FROM SongEntity s WHERE s.id IN :ids AND s.deleted = false"),
  @NamedQuery(
      name = "SongEntity.findPage",
      query =
          """
          SELECT NEW com.cevapinxile.cestereg.api.prep.dto.response.SongPreview(
              s.id, s.authors, s.name, t.id, t.customAnswer)
          FROM   SongEntity s
          LEFT JOIN s.trackList t
            ON t.albumId.id = :inAlbum
            AND t.deleted = false
            AND t.albumId.deleted = false
          WHERE  s.deleted = false
            AND (LOCATE(LOWER(:search), LOWER(s.authors)) > 0
              OR LOCATE(LOWER(:search), LOWER(s.name)) > 0)
            AND (:inAlbum IS NULL OR t.id IS NOT NULL)
            AND NOT EXISTS (
              SELECT 1
              FROM   TrackEntity e
              WHERE  e.songId = s
                AND e.albumId.id = :notInAlbum
                AND e.deleted = false
                AND e.albumId.deleted = false)
          ORDER  BY LOWER(s.name) ASC,
                    s.id ASC
          """)
})
public class SongEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @Basic(optional = false)
  @NotNull
  @Lob
  @Column(name = "id")
  private UUID id;

  @Size(max = 2147483647)
  @Column(name = "authors")
  private String authors;

  @Size(max = 2147483647)
  @Column(name = "name")
  private String name;

  @Column(name = "snippet_duration")
  private Double snippetDuration;

  @Column(name = "answer_duration")
  private Double answerDuration;

  @Column(name = "changed_at")
  private LocalDateTime changedAt;

  @Column(name = "deleted", nullable = false)
  private Boolean deleted = false;

  @OneToMany(mappedBy = "songId")
  private List<TrackEntity> trackList = new ArrayList<>();

  public SongEntity() {}

  public SongEntity(UUID id) {
    this.id = id;
  }

  public SongEntity(UUID id, SaveSongRequest request) {
    this.id = id;
    this.authors = request.authors();
    this.name = request.title();
    this.snippetDuration = request.snippet().durationSeconds();
    this.answerDuration = request.answer().durationSeconds();
    this.changedAt = LocalDateTime.now();
  }

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public String getAuthors() {
    return authors;
  }

  public void setAuthors(String authors) {
    this.authors = authors;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Double getSnippetDuration() {
    return snippetDuration;
  }

  public void setSnippetDuration(Double snippetDuration) {
    this.snippetDuration = snippetDuration;
  }

  public Double getAnswerDuration() {
    return answerDuration;
  }

  public void setAnswerDuration(Double answerDuration) {
    this.answerDuration = answerDuration;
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
  public List<TrackEntity> getTrackList() {
    return trackList;
  }

  public void setTrackList(List<TrackEntity> trackList) {
    this.trackList = trackList;
  }

  @Override
  public String toString() {
    return authors + " - " + name;
  }
}
