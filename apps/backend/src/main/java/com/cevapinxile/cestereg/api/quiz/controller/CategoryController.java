/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.quiz.dto.request.AlbumIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.request.TeamIdRequest;
import com.cevapinxile.cestereg.api.quiz.dto.response.LastCategory;
import com.cevapinxile.cestereg.common.util.RoomCodePath;
import com.cevapinxile.cestereg.core.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * @author denijal
 */
@Tag(name = "Categories")
@RestController
@RequestMapping("/api/v1/games/{roomCode}/categories")
@CrossOrigin(origins = "*")
public class CategoryController {

  private static final Logger LOG = LoggerFactory.getLogger(CategoryController.class);

  @Autowired private CategoryService categoryService;

  @Operation(
      summary = "Add an album to a game",
      description =
"""
Adds an album to a game that has not been started and returns the ID of the new category.

Notes:
- GET /api/v1/albums lists the available albums, GET /api/v1/games/{roomCode} the ones of the game.
- An album can have too few songs at this point. This is checked when the game is started.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Album added. Returns the category ID.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(type = "string", format = "uuid"))),
    @ApiResponse(
        responseCode = "400",
        description = "Album ID is missing or malformed.",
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
        description = "The game or album does not exist.",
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
        description = "The game already contains the album.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Each album can be added only once per game\"}"))),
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
  @PostMapping
  public ResponseEntity<?> addCategory(
      @RoomCodePath @PathVariable final String roomCode,
      @RequestBody final AlbumIdRequest request) {
    try {
      return ResponseEntity.status(HttpStatus.CREATED)
          .body(categoryService.addCategory(roomCode, request));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Remove an album from a game",
      description =
"""
Removes a category from a game that has not been started. The album is kept in the library.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Category removed.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Category ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The game or category does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Category with id a6d91448-0344-464d-944b-d891de888ffc does not exist\"}"))),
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
        description = "The category belongs to a different game.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Room code AKKU isn't consistent with the category\"}"))),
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
  @DeleteMapping("/{categoryId}")
  public ResponseEntity<?> removeCategory(
      @RoomCodePath @PathVariable final String roomCode,
      @Parameter(description = "Unique identifier of the category.", required = true) @PathVariable
          final UUID categoryId) {
    try {
      categoryService.removeCategory(categoryId, roomCode);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Pick an album category for stage 1",
      description =
"""
Admin selects a category to be played next (stage 1: album selection).

Workflow:
- Validates request body presence and required fields.
- Validates the game exists, is in stage 1, and that the teamId (if provided) belongs to this game.
- Validates the chosen category exists and belongs to the given roomCode (it must have been added before the game was started).
- Marks the selected category with the next ordinal number (incremental), used to differentiate picked categories.
- Returns the selected album UUID consumed by the image endpoint to get the album thumbnail.
- Persists who picked the category and notifies the TV via socket.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Category picked successfully (LastCategory returned).",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = LastCategory.class),
                examples =
                    @ExampleObject(
                        value =
"""
{
  "categoryId":"2f2c2b9b-6f7b-4d57-a3a5-0a6d1d3a9d61",
  "chosenCategoryPreview":{"title":"Best of 2000s","image":"7d26d0ea-dbc1-44fe-976f-88186f86a3aa"},
  "pickedByTeam":{"id":"b8c57c1d-4e91-4a1f-9a0d-0a65c3f4d2d1","name":"Team Cyan","image":"https://example.com/team.png"},
  "started":false,
  "ordinalNumber":1
}
"""))),
    @ApiResponse(
        responseCode = "400",
        description = "A required argument is missing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"name, buttonCode, and image are required.\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "Request body is missing or invalid.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Request body must contain a valid teamId (UUID).\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "Team_ID or ROOM_CODE or Category_ID not existing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Game, team, or category was not found for the provided identifiers.\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "Game isn't in stage 1.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Category picking is only allowed in stage 1 (album selection).\"}"))),
    @ApiResponse(
        responseCode = "503",
        description = "TV app isn't present.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E004 - App not reachable\","
                                + "\"message\":\"TV app is not reachable; cannot display picked category.\"}"))),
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
  @PutMapping(value = "/{categoryId}/pick", produces = "application/json")
  public ResponseEntity<?> pickAlbum(
      @RoomCodePath @PathVariable String roomCode,
      @Parameter(
              name = "categoryId",
              description = "Unique identifier of the category.",
              required = true,
              example = "a6d91448-0344-464d-944b-d891de888ffc",
              schema = @Schema(type = "string", format = "uuid"))
          @PathVariable
          UUID categoryId,
      @RequestBody TeamIdRequest par) {
    try {
      return ResponseEntity.ok(categoryService.pickAlbum(categoryId, par, roomCode));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Start playing a picked category",
      description =
"""
Starts the gameplay for the chosen category.

Workflow:
- Validates roomCode and categoryId, verifies the game exists and is in stage 1.
- Ensures the category belongs to the game (was added to that roomCode before the start).
- Fetches game's maxSongs and all songs in the selected category.
- Randomly picks maxSongs songs, songs that were not played in this game yet first.
- Creates Schedule rows for them and sets the first start_time to now.
- Transitions game state to 2 (song playing) and broadcasts that the song snippet has started.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Category started successfully."),
    @ApiResponse(
        responseCode = "422",
        description = "Found category wasn't added to the game with that ROOM_CODE.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Category exists but is not part of the specified game (roomCode).\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "Category_ID is not existing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Category was not found for the provided categoryId.\"}"))),
    @ApiResponse(
        responseCode = "409",
        description = "Game isn't in stage 1.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E003 - Wrong game-state\","
                                + "\"message\":\"Starting a category is only allowed in stage 1 (album selection).\"}"))),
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
  @PostMapping("/{categoryId}/start")
  public ResponseEntity<?> start(
      @RoomCodePath @PathVariable String roomCode,
      @Parameter(
              name = "categoryId",
              description = "Unique identifier of the category.",
              required = true,
              example = "a6d91448-0344-464d-944b-d891de888ffc",
              schema = @Schema(type = "string", format = "uuid"))
          @PathVariable
          UUID categoryId) {
    try {
      categoryService.startCategory(categoryId, roomCode);
      return ResponseEntity.ok().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
