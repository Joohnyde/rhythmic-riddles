/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.persistence.entity;

import com.cevapinxile.cestereg.api.quiz.dto.request.CreateGameRequest;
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
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;

/*
 * @author denijal
 */
@Entity
@Table(name = "game")
@NamedQueries({
  @NamedQuery(name = "GameEntity.findAll", query = "SELECT g FROM GameEntity g"),
  @NamedQuery(
      name = "GameEntity.findActive",
      query =
          "SELECT g FROM GameEntity g WHERE g.stage BETWEEN 0 AND 2 ORDER BY g.startedAt DESC LIMIT 1"),
  @NamedQuery(
      name = "GameEntity.findByStartedAt",
      query = "SELECT g FROM GameEntity g WHERE g.startedAt = :startedAt"),
  @NamedQuery(
      name = "GameEntity.findByStage",
      query = "SELECT g FROM GameEntity g WHERE g.stage = :stage"),
  @NamedQuery(
      name = "GameEntity.findByMaxSongs",
      query = "SELECT g FROM GameEntity g WHERE g.maxSongs = :maxSongs"),
  @NamedQuery(
      name = "GameEntity.findByMaxAlbums",
      query = "SELECT g FROM GameEntity g WHERE g.maxAlbums = :maxAlbums"),
  @NamedQuery(
      name = "GameEntity.findByCode",
      query = "SELECT g FROM GameEntity g WHERE g.code = :roomCode"),
  @NamedQuery(
      name = "GameEntity.findByPasswordHash",
      query = "SELECT g FROM GameEntity g WHERE g.passwordHash = :passwordHash"),
  @NamedQuery(
      name = "GameEntity.findPage",
      query =
          """
          SELECT NEW com.cevapinxile.cestereg.api.quiz.dto.response.GamePreview(
              g.code,
              g.startedAt,
              (SELECT COUNT(t)
               FROM   TeamEntity t
               WHERE  t.gameId = g),
              g.maxSongs,
              g.maxAlbums,
              (SELECT COUNT(c)
               FROM   CategoryEntity c
               WHERE  c.gameId = g
                 AND c.ordinalNumber IS NOT NULL))
          FROM   GameEntity g
          WHERE  g.stage = CASE WHEN :finished = true THEN 3 ELSE -1 END
            AND LOCATE(LOWER(:search), LOWER(g.code)) > 0
          ORDER  BY g.startedAt DESC,
                    g.createdAt DESC,
                    g.id ASC
          """)
})
public class GameEntity implements Serializable {

  private static final long serialVersionUID = 1L;

  @Id
  @Basic(optional = false)
  @NotNull
  @Lob
  @Column(name = "id")
  private UUID id;

  @Column(name = "started_at")
  private LocalDateTime startedAt;

  @Column(name = "created_at")
  private LocalDateTime createdAt;

  @Column(name = "finished_at")
  private LocalDateTime finishedAt;

  // -1 until the game is started
  @Basic(optional = false)
  @Column(name = "stage")
  private int stage = -1;

  @Basic(optional = false)
  @Column(name = "max_songs")
  private int maxSongs = 10;

  @Basic(optional = false)
  @Column(name = "max_albums")
  private int maxAlbums = 10;

  @Size(max = 4)
  @Column(name = "code")
  private String code;

  @Size(max = 128)
  @Column(name = "password_hash")
  private String passwordHash;

  @OneToMany(mappedBy = "gameId")
  private List<TeamEntity> teamList;

  @OneToMany(cascade = CascadeType.ALL, mappedBy = "gameId")
  private List<CategoryEntity> categoryList = new ArrayList<>();

  public GameEntity() {}

  public GameEntity(UUID id) {
    this.id = id;
  }

  public GameEntity(UUID id, LocalDateTime startedAt, int stage, int maxSongs, int maxAlbums) {
    this.id = id;
    this.startedAt = startedAt;
    this.stage = stage;
    this.maxSongs = maxSongs;
    this.maxAlbums = maxAlbums;
  }

  public GameEntity(CreateGameRequest cgr) {
    this.id = UUID.randomUUID();
    this.createdAt = LocalDateTime.now();

    if (cgr.maxAlbums() != null) {
      this.maxAlbums = cgr.maxAlbums();
    }
    if (cgr.maxSongs() != null) {
      this.maxSongs = cgr.maxSongs();
    }

    this.code =
        new Random()
            .ints(4, (int) 'A', (int) 'Z' + 1)
            .mapToObj(i -> "" + (char) i)
            .collect(Collectors.joining());
  }

  public GameEntity(E2eGameFixtureRequest gameFixture) {
    this.id = gameFixture.id();
    this.createdAt = LocalDateTime.now();
    this.startedAt = this.createdAt;
    this.maxAlbums = gameFixture.maxAlbums();
    this.maxSongs = gameFixture.maxSongs();
    this.stage = gameFixture.stage();
    this.code = gameFixture.roomCode();
  }

  public UUID getId() {
    return id;
  }

  public void setId(UUID id) {
    this.id = id;
  }

  public LocalDateTime getStartedAt() {
    return startedAt;
  }

  public void setStartedAt(LocalDateTime startedAt) {
    this.startedAt = startedAt;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public LocalDateTime getFinishedAt() {
    return finishedAt;
  }

  public void setFinishedAt(LocalDateTime finishedAt) {
    this.finishedAt = finishedAt;
  }

  public int getStage() {
    return stage;
  }

  public void setStage(int stage) {
    this.stage = stage;
  }

  public int getMaxSongs() {
    return maxSongs;
  }

  public void setMaxSongs(int maxSongs) {
    this.maxSongs = maxSongs;
  }

  public int getMaxAlbums() {
    return maxAlbums;
  }

  public void setMaxAlbums(int maxAlbums) {
    this.maxAlbums = maxAlbums;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  @XmlTransient
  public List<TeamEntity> getTeamList() {
    return teamList;
  }

  public void setTeamList(List<TeamEntity> teamList) {
    this.teamList = teamList;
  }

  @XmlTransient
  public List<CategoryEntity> getCategoryList() {
    return categoryList;
  }

  public void setCategoryList(List<CategoryEntity> categoryList) {
    this.categoryList = categoryList;
  }

  @Override
  public String toString() {
    return "com.cevapinxile.cestereg.persistence.entity.Game[ id=" + id + " ]";
  }
}
