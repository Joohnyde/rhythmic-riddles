/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.core.service.impl;

import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.quiz.dto.request.CreateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.UpdateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.AlbumArtwork;
import com.cevapinxile.cestereg.api.quiz.dto.response.ChoosingTeam;
import com.cevapinxile.cestereg.api.quiz.dto.response.CreateTeamResponse;
import com.cevapinxile.cestereg.api.quiz.dto.response.GameAlbums;
import com.cevapinxile.cestereg.api.quiz.dto.response.GameDetailsResponse;
import com.cevapinxile.cestereg.api.quiz.dto.response.GamePreview;
import com.cevapinxile.cestereg.api.quiz.dto.response.LastCategory;
import com.cevapinxile.cestereg.common.exception.AppNotRegisteredException;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InternalServerErrorException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.common.exception.WrongGameStateException;
import com.cevapinxile.cestereg.core.gateway.BroadcastGateway;
import com.cevapinxile.cestereg.core.gateway.PresenceGateway;
import com.cevapinxile.cestereg.core.service.GameService;
import com.cevapinxile.cestereg.core.service.InterruptService;
import com.cevapinxile.cestereg.core.service.TeamService;
import com.cevapinxile.cestereg.core.service.support.Paging;
import com.cevapinxile.cestereg.core.service.support.RoomLocks;
import com.cevapinxile.cestereg.core.service.support.TransactionCallbacks;
import com.cevapinxile.cestereg.persistence.entity.AlbumEntity;
import com.cevapinxile.cestereg.persistence.entity.CategoryEntity;
import com.cevapinxile.cestereg.persistence.entity.GameEntity;
import com.cevapinxile.cestereg.persistence.entity.InterruptEntity;
import com.cevapinxile.cestereg.persistence.entity.ScheduleEntity;
import com.cevapinxile.cestereg.persistence.entity.TeamEntity;
import com.cevapinxile.cestereg.persistence.repository.AlbumRepository;
import com.cevapinxile.cestereg.persistence.repository.CategoryRepository;
import com.cevapinxile.cestereg.persistence.repository.GameRepository;
import com.cevapinxile.cestereg.persistence.repository.ScheduleRepository;
import com.cevapinxile.cestereg.persistence.repository.SongRepository;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/*
 * @author denijal
 */
@Service
public class GameServiceImpl implements GameService {
  private static final Logger LOG = LoggerFactory.getLogger(GameServiceImpl.class);
  private static final int MAX_ROOM_CODE_ATTEMPTS = 20;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @Autowired private TeamService teamService;

  @Autowired private InterruptService interruptService;

  @Autowired private GameRepository gameRepository;

  @Autowired private AlbumRepository albumRepository;

  @Autowired private SongRepository songRepository;

  @Autowired private CategoryRepository categoryRepository;

  @Autowired private ScheduleRepository scheduleRepository;

  @Autowired private BroadcastGateway broadcastGateway;
  @Autowired private PresenceGateway presenceGateway;

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public String createGame(final CreateGameRequest cgr) throws DerivedException {
    // Request validation (fail fast on invalid input).
    validateParameters(cgr.maxSongs(), cgr.maxAlbums());
    final GameEntity game = newGameWithUniqueCode(cgr);
    final Set<UUID> addedAlbums = new HashSet<>();
    for (final UUID albumId : cgr.albumIds()) {
      if (!addedAlbums.add(albumId)) {
        throw new InvalidArgumentException("Each album can be added only once per game");
      }
      game.getCategoryList().add(new CategoryEntity(findAlbum(albumId), game));
    }
    gameRepository.saveAndFlush(game);
    LOG.info("Created game {} with {} albums", game.getCode(), addedAlbums.size());
    return game.getCode();
  }

  private GameEntity newGameWithUniqueCode(final CreateGameRequest cgr)
      throws InternalServerErrorException {
    for (int attempt = 0; attempt < MAX_ROOM_CODE_ATTEMPTS; attempt++) {
      final GameEntity game = new GameEntity(cgr);
      if (gameRepository.findByCode(game.getCode()).isEmpty()) {
        return game;
      }
    }
    LOG.error("No free room code found in {} attempts", MAX_ROOM_CODE_ATTEMPTS);
    throw new InternalServerErrorException();
  }

  private AlbumEntity findAlbum(final UUID albumId)
      throws MissingArgumentException, InvalidReferencedObjectException {
    if (albumId == null) {
      throw new MissingArgumentException("Album ID must be given");
    }
    return albumRepository
        .findActive(albumId)
        .orElseThrow(() ->
            new InvalidReferencedObjectException("Album with id " + albumId + " does not exist"));
  }

  private void validateParameters(final Integer maxSongs, final Integer maxAlbums)
      throws InvalidArgumentException {
    if (maxAlbums != null && maxAlbums <= 0) {
      throw new InvalidArgumentException("Number of albums must be a positive integer");
    }
    if (maxSongs != null && maxSongs <= 0) {
      throw new InvalidArgumentException("Number of songs must be a positive integer");
    }
  }

  @Override
  public PageResponse<GamePreview> getGames(
      final String search, final boolean finished, final int page, final int size)
      throws DerivedException {
    return new PageResponse<>(
        gameRepository.findPage(search, finished ? 3 : -1, Paging.of(page, size)));
  }

  @Override
  public GameDetailsResponse getGameDetails(final String roomCode) throws DerivedException {
    return toDetails(gameRepository.findByCode(roomCode, null));
  }

  @Override
  public Optional<GameDetailsResponse> getCurrentGame() throws DerivedException {
    final Optional<GameEntity> maybeGame = gameRepository.findActive();
    if (maybeGame.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(toDetails(maybeGame.get()));
  }

  private GameDetailsResponse toDetails(final GameEntity game) throws DerivedException {
    /* Reading the scores caches the teams of the room, so they must not change anymore.
    Teams can only be added and removed in the lobby. */
    final Object scores =
        game.getStage() > 0 ? teamService.getTeamScores(game.getCode()) : List.of();
    return new GameDetailsResponse(
        game.getCode(),
        game.getStage(),
        game.getCreatedAt(),
        game.getStartedAt(),
        game.getFinishedAt(),
        game.getMaxSongs(),
        new GameAlbums(game.getMaxAlbums(), categoryRepository.findByGameId(game.getId())),
        scores,
        game.getStage() == -1 ? findStartProblem(game).orElse(null) : null);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void updateGame(final String roomCode, final UpdateGameRequest request)
      throws DerivedException {
    // Request validation (fail fast on invalid input before taking the room lock).
    validateParameters(request.maxSongs(), request.maxAlbums());
    RoomLocks.tryLock(gameRepository, roomCode);
    final GameEntity game = gameRepository.findByCode(roomCode, -1);
    if (request.maxSongs() != null) {
      game.setMaxSongs(request.maxSongs());
    }
    if (request.maxAlbums() != null) {
      game.setMaxAlbums(request.maxAlbums());
    }
    gameRepository.saveAndFlush(game);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void deleteGame(final String roomCode) throws DerivedException {
    RoomLocks.tryLock(gameRepository, roomCode);
    gameRepository.findByCode(roomCode, -1);
    gameRepository.deleteByCode(roomCode);
    LOG.info("Deleted game {}", roomCode);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void startGame(final String roomCode) throws DerivedException {
    RoomLocks.tryLock(gameRepository, roomCode);
    // Lets only one game start at a time and keeps its albums from changing while they are checked
    songRepository.lockCatalog();
    final GameEntity game = gameRepository.findByCode(roomCode, -1);
    final Optional<GameEntity> ongoingGame = gameRepository.findActive();
    if (ongoingGame.isPresent()) {
      throw new WrongGameStateException(
          "Game with code " + ongoingGame.get().getCode() + " has to finish first");
    }
    final Optional<String> startProblem = findStartProblem(game);
    if (startProblem.isPresent()) {
      throw new InvalidArgumentException(startProblem.get());
    }
    game.setStartedAt(LocalDateTime.now());
    game.setStage(0);
    gameRepository.saveAndFlush(game);
    LOG.info("Started game {}", roomCode);
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void finishGame(final String roomCode) throws DerivedException {
    RoomLocks.tryLock(gameRepository, roomCode);
    final GameEntity game = gameRepository.findByCode(roomCode, null);
    if (game.getStage() == -1 || game.getStage() == 3) {
      throw new WrongGameStateException("Game with code " + roomCode + " is not ongoing");
    }
    saveStage(game, 3, roomCode);
  }

  /* Any assigned album can be picked, so all of them need enough songs. */
  private Optional<String> findStartProblem(final GameEntity game) {
    final long albumCount = categoryRepository.countAssigned(game.getId());
    if (albumCount < game.getMaxAlbums()) {
      return Optional.of(
          "The game has " + albumCount + " albums but needs at least " + game.getMaxAlbums());
    }
    final List<String> shortAlbums =
        categoryRepository.findAlbumsWithTooFewSongs(game.getId(), game.getMaxSongs());
    if (!shortAlbums.isEmpty()) {
      return Optional.of("Albums with less than " + game.getMaxSongs() + " songs: " + shortAlbums);
    }
    return Optional.empty();
  }

  /**
   * Populates fields required by the frontend in all scenarios.
   *
   * <p>These fields form a stable payload contract so the client can render without
   * scenario-specific reconstruction. Used by songs-stage welcome and song_next payloads.
   *
   * @param json target JSON object to populate
   * @param lastPlayedSong schedule entry representing the current/last played song
   * @throws DerivedException if the scheduled category or its album is missing
   */
  public static void putDefaultFields(
      final ScheduleEntity lastPlayedSong, final HashMap<String, Object> json)
      throws DerivedException {
    String question = lastPlayedSong.getTrackId().getAlbumId().getCustomQuestion();
    String answer = lastPlayedSong.getTrackId().getCustomAnswer();
    final AlbumArtwork albumArtwork = AlbumArtwork.fromCategory(lastPlayedSong.getCategoryId());
    if (question == null) {
      question = "GUESS THE SONG";
    }
    if (answer == null) {
      answer = lastPlayedSong.getTrackId().getSongId().toString();
    }
    json.put("album", albumArtwork);
    json.put("songId", lastPlayedSong.getTrackId().getSongId().getId());
    json.put("question", question);
    json.put("answer", answer);
    json.put("scheduleId", lastPlayedSong.getId());
    json.put("answerDuration", lastPlayedSong.getTrackId().getSongId().getAnswerDuration());
  }

  @Override
  public HashMap<String, Object> contextFetch(final String roomCode) throws DerivedException {
    final HashMap<String, Object> json = new HashMap<>();
    final Optional<GameEntity> maybeGame = gameRepository.findByCode(roomCode);
    if (maybeGame.isEmpty()) {
      return json;
    }
    final GameEntity game = maybeGame.get();
    json.put("type", "welcome");
    switch (game.getStage()) {
      case 0:
        // Return a list of teams to show
        json.put("teams", teamService.findByRoomCode(roomCode));
        json.put("stage", "lobby");
        break;
      case 1:
        final LastCategory lastChosenCategory = categoryRepository.findLastCategory(game.getId());
        /* Stage 1 always returns the complete album list so reconnecting clients can rebuild
        both the grid and the selected-album animation from one snapshot. The remaining field
        identifies the current sub-state:
        - team: no album is waiting to start, so this team picks next (null means Admin picks)
        - selected: an album was picked but has not started yet
        A started final album while the game is still in stage 1 is a defensive inconsistent-state
        case; it returns the albums list without a picker or selection. Picker rotation follows the
        predefined button order. */
        if (lastChosenCategory == null
            || lastChosenCategory.isStarted()
                && lastChosenCategory.getOrdinalNumber() != game.getMaxAlbums()) {
          // Calculate whose turn it is to choose.
          final ChoosingTeam choosingTeam =
              teamService.findNextChoosingTeam(game.getId(), game.getMaxAlbums());
          json.put(
              "team", choosingTeam == null ? choosingTeam : new CreateTeamResponse(choosingTeam));
        } else if (!lastChosenCategory.isStarted()) {
          // A category was chosen but has not started yet -- show the choice display.
          json.put("selected", lastChosenCategory);
        }
        // Otherwise the final album is already complete while the persisted game still says
        // stage 1.
        json.put("albums", categoryRepository.findByGameId(game.getId()));
        json.put("stage", "albums");
        break;
      case 2:
        /* Stage 2 reconstructs the current song state from persisted timestamps.
        We determine whether the snippet is playing, paused, revealed,
        or waiting for admin action based on stored interrupt frames. */
        json.put("stage", "songs");
        final ScheduleEntity lastPlayedSong = scheduleRepository.findLastPlayed(game.getId());
        validateRecoverableSongState(game, lastPlayedSong);
        /* Default fields
        album, songId, question, answer, answerDuration and scheduleId */
        GameServiceImpl.putDefaultFields(lastPlayedSong, json);
        /* Logically a default field, but depends on teamService + roomCode.
        Kept outside putDefaultFields to avoid polluting its signature.*/
        json.put("scores", teamService.getTeamScores(roomCode));
        if (lastPlayedSong.getRevealedAt() != null) {
          /* If the last played song is revealed (revealedAt != null on the latest track),
          we are in the post-song state.
          UI: play the answer and show the "progress" button.
          Payload: revealed = true, bravo = UUID of the correct team. */
          json.put("revealed", true);
          json.put("bravo", interruptService.findCorrectAnswer(lastPlayedSong.getId(), roomCode));
          break;
        }
        /* The song isn't revealed so we have to figure out if it finished
        "seek" = effective playback time, excluding pauses/interrupts, computed from interrupt frames. */
        final double seek =
            interruptService.calculateSeek(lastPlayedSong.getStartedAt(), lastPlayedSong.getId());
        final double remaining =
            lastPlayedSong.getTrackId().getSongId().getSnippetDuration() - seek;
        if (remaining < 0) {
          /* Seek went past the end which means the song had finished
          UI: Show "replay" and "reveal" buttons
          Payload: revealed = false. */
          json.put("revealed", false);
          break;
        }
        /* Seek didn't go past the end which means the song didn't finish
        Fields neccesairy for proper, continued playback */
        json.put("seek", seek);
        json.put("remaining", remaining);
        // TV registers a fresh or existing attempt before audio starts after recovery.
        // We need to figure out if we are interrupted. Find last unresolved team and system
        // interrupt.
        final InterruptEntity[] interrupts =
            interruptService.getLastTwoInterrupts(
                lastPlayedSong.getStartedAt(), lastPlayedSong.getId());
        final InterruptEntity teamInterrupt = interrupts[0];
        final InterruptEntity systemInterrupt = interrupts[1];
        if (teamInterrupt != null && teamInterrupt.isCorrect() == null) {
          /* Last team interrupt doesn't have correct field means that the team is still answering
          UI: Show who is answering, the answer, "correct" and "wrong" buttons
          Payload: answeringTeam, interruptId = UUID of the team interrupt. */
          final TeamEntity team = teamInterrupt.getTeamId();
          json.put("answeringTeam", new CreateTeamResponse(team));
          json.put("interruptId", teamInterrupt.getId());
          break;
        }
        if (systemInterrupt != null && systemInterrupt.getResolvedAt() == null) {
          /* No team is answering but there is an unresolved system interrupt.
          UI: Show "technical difficulties" and "unpause" button
          Payload: error = true */
          json.put("error", true);
          break;
        }
        /* Seek didn't pass the end and there are no active pauses
        UI: Play the song
        Payload: Alredy covered by default fields*/
        break;
      case 3:
        /* Stage 3 just shows the leaderboard
        Send all teams and their scores. */
        json.put("stage", "winner");
        json.put("scores", teamService.getTeamScores(roomCode));
        break;
      default:
        throw new WrongGameStateException("Game state has to be between 0 and 3");
    }
    return json;
  }

  private static void validateRecoverableSongState(
      final GameEntity game, final ScheduleEntity schedule) throws WrongGameStateException {
    if (schedule == null) {
      throw new WrongGameStateException(
          "Game " + game.getCode() + " is in song stage without a played schedule");
    }
    if (schedule.getStartedAt() == null
        || schedule.getTrackId() == null
        || schedule.getTrackId().getAlbumId() == null
        || schedule.getTrackId().getSongId() == null) {
      throw new WrongGameStateException(
          "Game " + game.getCode() + " has an incomplete persisted song schedule");
    }
  }

  @Override
  public GameEntity isChangeStageLegal(final int newStage, final String roomCode)
      throws DerivedException {
    // Request validation (fail fast on invalid input).
    final Optional<GameEntity> maybeGame = gameRepository.findByCode(roomCode);
    if (maybeGame.isEmpty()) {
      throw new InvalidReferencedObjectException("Game with code " + roomCode + " does not exist");
    }
    final GameEntity game = maybeGame.get();
    final int currentStage = game.getStage();
    // Log here
    if (newStage < 0 || newStage > 3) {
      throw new InvalidArgumentException("Game state has to be a number between 0 and 3");
    }
    if (newStage == currentStage) {
      throw new InvalidArgumentException("Game is already in that state");
    }
    if (currentStage == -1) {
      throw new WrongGameStateException("Game with code " + roomCode + " has not been started yet");
    }
    if (currentStage == 0 && newStage != 1) {
      throw new WrongGameStateException(
          "This game is in lobby state. The only allowed state transition is to album selection (stage 1)");
    }
    if (currentStage == 1 && newStage != 2) {
      throw new WrongGameStateException(
          "Album selection is in progress. We can only move to song listening (stage 2)");
    }
    if (currentStage == 2 && newStage == 0) {
      throw new WrongGameStateException(
          "We're listening to a song. Stage has to be 1 (album selection) or 3 (finish)");
    }
    /* No state change is legal if both apps aren't present.
    This request is made by admin app so their app is obviously
    there, hence the error message. */
    if (!presenceGateway.areBothPresent(roomCode)) {
      throw new AppNotRegisteredException("TV app has to be connected to proceed");
    }
    return game;
  }

  @Override
  @Transactional(rollbackOn = DerivedException.class)
  public void changeStage(final int stageId, final String roomCode) throws DerivedException {
    RoomLocks.tryLock(gameRepository, roomCode);
    saveStage(isChangeStageLegal(stageId, roomCode), stageId, roomCode);
  }

  private void saveStage(final GameEntity game, final int stageId, final String roomCode)
      throws DerivedException {
    LOG.info("Changing stage of game {} from {} to {}", roomCode, game.getStage(), stageId);
    game.setStage(stageId);
    if (stageId == 3) {
      game.setFinishedAt(LocalDateTime.now());
    }
    gameRepository.saveAndFlush(game);
    final String payload = objectMapper.writeValueAsString(contextFetch(roomCode));
    TransactionCallbacks.afterCommitOrNow(() -> broadcastGateway.broadcast(roomCode, payload));
  }

  @Override
  public int getStage(final String roomCode) {
    // Request validation (fail fast on invalid input).
    final Optional<GameEntity> maybeGame = gameRepository.findByCode(roomCode);
    if (maybeGame.isEmpty()) {
      return -1;
    }
    return maybeGame.get().getStage();
  }

  @Override
  public GameEntity findByCode(final String roomCode, final Integer stageId)
      throws DerivedException {
    return gameRepository.findByCode(roomCode, stageId);
  }
}
