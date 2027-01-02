/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.quiz.dto.request.CreateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.StageIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.UpdateGameRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.GameDetailsResponse;
import com.cevapinxile.cestereg.api.quiz.dto.response.RoomCodeResponse;
import com.cevapinxile.cestereg.common.util.RoomCodePath;
import com.cevapinxile.cestereg.core.service.GameService;
import com.cevapinxile.cestereg.core.service.support.Paging;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * @author denijal
 */
@Tag(name = "Games")
@RestController
@RequestMapping("/api/v1/games")
@CrossOrigin(origins = "*")
public class GameController {

  private static final Logger LOG = LoggerFactory.getLogger(GameController.class);

  @Autowired private GameService gameService;

  @Operation(
      summary = "Create a new game",
      description =
"""
Creates a new game in the database. It has to be started before Admin and TV can join it.

Workflow:
- Performs sanity checks on provided game parameters (maxSongs, maxAlbums and albumIds). All of them are optional.
- Generates a random 4-character room code until a unique one is found, with a limited number of attempts.
- Persists the new game with creation time = now and default state = -1 (not started).
- Returns the created room code to be used for joining/manipulating the game.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Game created successfully (roomCode returned).",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = RoomCodeResponse.class),
                examples = @ExampleObject(value = "{\"roomCode\":\"AKKU\"}"))),
    @ApiResponse(
        responseCode = "400",
        description = "An album ID is null or malformed.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Album ID must be given\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "An album does not exist or was deleted.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Album with id edf940fb-250d-4f5a-ad61-f1d4f254a435 does not exist\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "Non-positive integer in one of the parameters, or a repeated album.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"maxSongs and maxAlbums must be positive integers.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @PostMapping(produces = "application/json")
  public ResponseEntity<?> createGame(@RequestBody CreateGameRequest cgr) {
    try {
      return ResponseEntity.ok(new RoomCodeResponse(gameService.createGame(cgr)));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Change game stage",
      description =
"""
Transitions a game to a new stage (admin-only action).

Workflow:
- Validates that the game exists for the given roomCode.
- Validates stage_id is within [0..3] and different from current stage.
- Validates legal transitions only: 0->1, 1->2, 2->1, 2->3.
- Persists the stage change and broadcasts the update to connected apps.
- Fails if the TV app is not present.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Stage changed successfully."),
    @ApiResponse(
        responseCode = "422",
        description = "Stage id is invalid or already in that stage.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"stage_id must be between 0 and 3 and must differ from the current stage.\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "Illegal state transition.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Illegal stage transition: only 0->1, 1->2, 2->1, 2->3 are allowed.\"}"))),
    @ApiResponse(
        responseCode = "503",
        description = "TV app isn't present / not reachable.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E004 - App not reachable\","
                                + "\"message\":\"TV app is not reachable; cannot broadcast stage change.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @PutMapping("/{roomCode}/stage")
  public ResponseEntity<?> changeState(
      @RoomCodePath @PathVariable String roomCode, @RequestBody StageIdRequest stageId) {
    try {
      gameService.changeStage(stageId.stageId(), roomCode);
      return ResponseEntity.ok().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "List finished or upcoming games",
      description =
"""
Returns one page of finished games, the most recently started first, or of upcoming games, the newest first.

Notes:
- `finished` selects between finished and upcoming games. The ongoing game is not listed.
- `players` counts the teams of the game.
- `maxSongs` and `maxAlbums` are the configured limits. `pickedAlbums` counts the picked albums.
- `createdAt` is null for games from before it was tracked.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page of games.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(ref = "PageResponseGamePreview"))),
    @ApiResponse(
        responseCode = "400",
        description = "Page, size or finished is malformed.",
        content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "Page or size is out of range.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Size must be between 1 and 100\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @GetMapping
  public ResponseEntity<?> getGames(
      @Parameter(description = "Part of the room code, ignoring case.")
          @RequestParam(defaultValue = "")
          final String search,
      @Parameter(description = "Whether to list finished or upcoming games.")
          @RequestParam(defaultValue = "true")
          final boolean finished,
      @Parameter(description = "Page number, starting at 0.") @RequestParam(defaultValue = "0")
          final int page,
      @Parameter(description = "Page size, from 1 to 100.")
          @RequestParam(defaultValue = "" + Paging.DEFAULT_SIZE)
          final int size) {
    try {
      return ResponseEntity.ok(gameService.getGames(search, finished, page, size));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get the ongoing game",
      description =
"""
Returns the details of the game that was started and has not finished.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Details of the ongoing game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = GameDetailsResponse.class))),
    @ApiResponse(responseCode = "204", description = "No game is ongoing.", content = @Content),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @GetMapping("/current")
  public ResponseEntity<?> getCurrentGame() {
    try {
      final Optional<GameDetailsResponse> maybeGame = gameService.getCurrentGame();
      if (maybeGame.isEmpty()) {
        return ResponseEntity.noContent().build();
      }
      return ResponseEntity.ok(maybeGame.get());
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get game details",
      description =
"""
Returns the parameters, progress, albums and scores of a game.

Notes:
- `stage` is -1 before the start, 0 to 2 while the game is ongoing and 3 once it has finished.
- `albums.picked` is in the order the albums were picked. The `id` of an album is its category ID, `image` its album ID.
- `scores` is empty until the lobby closes.
- `startProblem` tells why the configuration does not allow a start, and is null if it does or the game has started.
  Albums with too few songs are listed by name.
- `createdAt` and `finishedAt` are null for games from before they were tracked.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Game details.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = GameDetailsResponse.class))),
    @ApiResponse(
        responseCode = "404",
        description = "The game does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game with code AKKU does not exist\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @GetMapping("/{roomCode}")
  public ResponseEntity<?> getGameDetails(@RoomCodePath @PathVariable final String roomCode) {
    try {
      return ResponseEntity.ok(gameService.getGameDetails(roomCode));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Update a game",
      description =
"""
Changes the parameters of a game that has not been started. Missing parameters are kept.

Notes:
- Albums are changed through POST and DELETE /api/v1/games/{roomCode}/categories.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Game updated.", content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The game does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game with code AKKU does not exist\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "The game has already been started.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Game with code AKKU already started\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "Non-positive integer in one of the parameters.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Number of songs must be a positive integer\"}"))),
    @ApiResponse(
        responseCode = "423",
        description = "Another request is already changing this game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E010 - Room busy\","
                                + "\"message\":\"Another request is already changing game AKKU.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @PatchMapping("/{roomCode}")
  public ResponseEntity<?> updateGame(
      @RoomCodePath @PathVariable final String roomCode,
      @RequestBody final UpdateGameRequest request) {
    try {
      gameService.updateGame(roomCode, request);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Delete a game",
      description =
"""
Deletes a game that has not been started. Its albums are kept in the library.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Game deleted.", content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The game does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game with code AKKU does not exist\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "The game has already been started.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Game with code AKKU already started\"}"))),
    @ApiResponse(
        responseCode = "423",
        description = "Another request is already changing this game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E010 - Room busy\","
                                + "\"message\":\"Another request is already changing game AKKU.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @DeleteMapping("/{roomCode}")
  public ResponseEntity<?> deleteGame(@RoomCodePath @PathVariable final String roomCode) {
    try {
      gameService.deleteGame(roomCode);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Start a game",
      description =
"""
Opens the lobby (stage 0) of a prepared game.

Workflow:
- Validates that the game has not been started and that no other game is ongoing.
- Validates that the game has at least maxAlbums albums and each of them at least maxSongs songs.
- Sets the start time and moves the game to stage 0, so that Admin and TV can connect.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Game started.", content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The game does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game with code AKKU does not exist\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "The game has already been started or another game is ongoing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Game with code AKKU has to finish first\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "The game has too few albums or an album has too few songs.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"The game has 2 albums but needs at least 3\"}"))),
    @ApiResponse(
        responseCode = "423",
        description = "Another request is already changing this game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E010 - Room busy\","
                                + "\"message\":\"Another request is already changing game AKKU.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @PostMapping("/{roomCode}/start")
  public ResponseEntity<?> startGame(@RoomCodePath @PathVariable final String roomCode) {
    try {
      gameService.startGame(roomCode);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Finish a game early",
      description =
"""
Ends an ongoing game before all of its albums were played.

Workflow:
- Validates that the game is ongoing (stage 0 to 2).
- Sets the end time and moves the game to stage 3, so that another game can start.
- Broadcasts the final scores. Admin and TV do not have to be connected.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Game finished.", content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The game does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game with code AKKU does not exist\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "The game has not been started or has already finished.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Game with code AKKU is not ongoing\"}"))),
    @ApiResponse(
        responseCode = "423",
        description = "Another request is already changing this game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E010 - Room busy\","
                                + "\"message\":\"Another request is already changing game AKKU.\"}"))),
    @ApiResponse(
        responseCode = "500",
        description = "Unexpected internal server error.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E999 - Internal Server Error\","
                                + "\"message\":\"Unexpected internal error.\"}")))
  })
  @PostMapping("/{roomCode}/finish")
  public ResponseEntity<?> finishGame(@RoomCodePath @PathVariable final String roomCode) {
    try {
      gameService.finishGame(roomCode);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
