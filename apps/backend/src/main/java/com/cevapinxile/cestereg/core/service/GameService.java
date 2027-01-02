/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.core.service;

import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.quiz.dto.request.CreateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.UpdateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.GameDetailsResponse;
import com.cevapinxile.cestereg.api.quiz.dto.response.GamePreview;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.persistence.entity.GameEntity;
import java.util.HashMap;
import java.util.Optional;

/**
 * @author denijal Game runtime service responsible for building frontend context payloads and
 *     applying stage-based transitions for the quiz.
 *     <p>The service produces payloads that allow clients to render correct UI state after
 *     reconnects. Stage logic is derived from persisted timestamps (schedule start/reveal) and
 *     interrupt frames.
 */
public interface GameService {

  /**
   * Creates an upcoming game. It can be incomplete, because {@link #startGame(String)} checks it.
   *
   * @param cgr game parameters and albums
   * @return room code of the new game
   * @throws DerivedException if a parameter is not positive or an album is unknown or repeated
   */
  String createGame(CreateGameRequest cgr) throws DerivedException;

  /**
   * Lists finished games, the most recently started first, or upcoming ones, the newest first.
   *
   * @param search part of the room code, empty for all
   * @param finished whether to list finished or upcoming games
   * @param page page number, starting at 0
   * @param size page size, from 1 to 100
   * @return matching games
   * @throws DerivedException if the page or size is out of range
   */
  PageResponse<GamePreview> getGames(String search, boolean finished, int page, int size)
      throws DerivedException;

  GameDetailsResponse getGameDetails(String roomCode) throws DerivedException;

  Optional<GameDetailsResponse> getCurrentGame() throws DerivedException;

  void updateGame(String roomCode, UpdateGameRequest request) throws DerivedException;

  void deleteGame(String roomCode) throws DerivedException;

  /**
   * Opens the lobby of an upcoming game. Only one game can be ongoing at a time.
   *
   * @param roomCode room identifier
   * @throws DerivedException if the game was already started, another game is ongoing or the albums
   *     do not fit the game parameters
   */
  void startGame(String roomCode) throws DerivedException;

  /**
   * Ends an ongoing game before all of its albums were played, so that another one can start.
   *
   * @param roomCode room identifier
   * @throws DerivedException if the game does not exist, was not started or has already finished
   */
  void finishGame(String roomCode) throws DerivedException;

  /**
   * Builds the runtime context payload for the given room and stage.
   *
   * <p>Stage 2 is reconstruction-heavy: it derives the current song playback state from persisted
   * timestamps and interrupt frames so clients can recover after refreshes or disconnects without
   * relying on in-memory state.
   *
   * <p>The returned payload includes mandatory fields expected by the frontend in all scenarios:
   * {@code songId}, {@code question}, {@code answer}, {@code scheduleId}, {@code answerDuration}.
   *
   * @param roomCode room identifier
   * @return context payload consumable by both admin and TV clients
   * @throws DerivedException if the room does not exist or the persisted state is inconsistent
   */
  HashMap<String, Object> contextFetch(String roomCode) throws DerivedException;

  GameEntity isChangeStageLegal(int newStage, String roomCode) throws DerivedException;

  void changeStage(int stageId, String roomCode) throws DerivedException;

  int getStage(String roomCode);

  GameEntity findByCode(String roomCode, Integer stageId) throws DerivedException;
}
