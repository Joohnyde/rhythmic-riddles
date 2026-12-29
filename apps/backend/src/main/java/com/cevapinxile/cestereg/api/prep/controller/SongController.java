/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.core.service.support.Paging;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reads and changes existing songs. New songs are created from a draft by {@link
 * SongEditorController}.
 *
 * @author denijal
 */
@Tag(name = "Songs")
@RestController
@RequestMapping("/api/v1/songs")
@CrossOrigin(origins = "*")
public class SongController {

  private static final Logger LOG = LoggerFactory.getLogger(SongController.class);

  @Autowired private SongService songService;

  @Operation(
      summary = "List songs",
      description =
"""
Returns one page of songs, sorted by title.

Notes:
- `trackId` and `customAnswer` belong to the song in `inAlbum`. Null fields are left out.
- An unknown album ID is not an error. It matches nothing, or excludes nothing.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page of songs.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(ref = "PageResponseSongPreview"))),
    @ApiResponse(
        responseCode = "400",
        description = "An album ID, page or size is malformed.",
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
  public ResponseEntity<?> getSongs(
      @Parameter(description = "Part of the authors or title, ignoring case.")
          @RequestParam(defaultValue = "")
          final String search,
      @Parameter(description = "Only songs in this album.") @RequestParam(required = false)
          final UUID inAlbum,
      @Parameter(description = "Only songs that are not in this album.")
          @RequestParam(required = false)
          final UUID notInAlbum,
      @Parameter(description = "Page number, starting at 0.") @RequestParam(defaultValue = "0")
          final int page,
      @Parameter(description = "Page size, from 1 to 100.")
          @RequestParam(defaultValue = "" + Paging.DEFAULT_SIZE)
          final int size) {
    try {
      return ResponseEntity.ok(songService.getSongs(search, inAlbum, notInAlbum, page, size));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get song details",
      description =
"""
Returns the metadata of a song and the first page of the albums that contain it.

Notes:
- `albums` is the first page of GET /api/v1/albums with `withSong`, which also returns the other pages.
- `changedAt` is null for songs created before changes were tracked.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Song details.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = SongDetailsResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Song ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The song does not exist or was deleted.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Song with id 746d47f0-1f98-4ac5-8f02-7fe420bc1f5a does not exist\"}"))),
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
  @GetMapping("/{songId}")
  public ResponseEntity<?> getSongDetails(
      @Parameter(description = "Unique identifier of the song.", required = true) @PathVariable
          final UUID songId) {
    try {
      return ResponseEntity.ok(songService.getSongDetails(songId));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Update a song",
      description =
"""
Replaces the authors and title of a song. Both are required.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Song updated.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Authors or title are missing, or the song ID is not a valid UUID.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Song authors and title must be given\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "The song does not exist or was deleted.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Song with id 746d47f0-1f98-4ac5-8f02-7fe420bc1f5a does not exist\"}"))),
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
  @PatchMapping("/{songId}")
  public ResponseEntity<?> updateSong(
      @Parameter(description = "Unique identifier of the song.", required = true) @PathVariable
          final UUID songId,
      @RequestBody final UpdateSongRequest request) {
    try {
      songService.updateSong(songId, request);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Delete a song",
      description =
"""
Removes a song from the library and from all albums.

Notes:
- Games that already scheduled the song still play it.
- Deleting the same song again returns 404.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Song deleted.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Song ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The song does not exist or was deleted.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E001 - Invalid referenced object\","
                                + "\"message\":\"Song with id 746d47f0-1f98-4ac5-8f02-7fe420bc1f5a does not exist\"}"))),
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
  @DeleteMapping("/{songId}")
  public ResponseEntity<?> deleteSong(
      @Parameter(description = "Unique identifier of the song.", required = true) @PathVariable
          final UUID songId) {
    try {
      songService.deleteSong(songId);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
