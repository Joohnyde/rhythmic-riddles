/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumDetailsResponse;
import com.cevapinxile.cestereg.core.service.AlbumService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reads and changes albums. Their songs are changed by {@link TrackController}.
 *
 * @author denijal
 */
@Tag(name = "Albums")
@RestController
@RequestMapping("/api/v1/albums")
@CrossOrigin(origins = "*")
public class AlbumController {

  private static final Logger LOG = LoggerFactory.getLogger(AlbumController.class);

  @Autowired private AlbumService albumService;

  @Operation(
      summary = "List albums",
      description =
"""
Returns one page of albums, sorted by name.

Notes:
- `songCount` counts the songs in the album.
- `customQuestion` is left out if the album uses the default question.
- `trackId` and `customAnswer` belong to the song in `withSong`. They are left out if there are none.
- An unknown song ID is not an error. It matches nothing, or excludes nothing.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Page of albums.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(ref = "PageResponseAlbumPreview"))),
    @ApiResponse(
        responseCode = "400",
        description = "A song ID, page or size is malformed.",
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
  public ResponseEntity<?> getAlbums(
      @Parameter(description = "Part of the album name, ignoring case.")
          @RequestParam(defaultValue = "")
          final String search,
      @Parameter(description = "Only albums that contain this song.")
          @RequestParam(required = false)
          final UUID withSong,
      @Parameter(description = "Only albums that do not contain this song.")
          @RequestParam(required = false)
          final UUID withoutSong,
      @Parameter(description = "Page number, starting at 0.") @RequestParam(defaultValue = "0")
          final int page,
      @Parameter(description = "Page size, from 1 to 100.")
          @RequestParam(defaultValue = "" + Paging.DEFAULT_SIZE)
          final int size) {
    try {
      return ResponseEntity.ok(albumService.getAlbums(search, withSong, withoutSong, page, size));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get album details",
      description =
"""
Returns the metadata of an album and the first page of its songs.

Notes:
- `songs` is the first page of GET /api/v1/songs with `inAlbum`, which also returns the other pages.
- `customQuestion` is null if the album uses the default question.
- `changedAt` is null for albums created before changes were tracked.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Album details.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = AlbumDetailsResponse.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Album ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The album does not exist or was deleted.",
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
  @GetMapping("/{albumId}")
  public ResponseEntity<?> getAlbumDetails(
      @Parameter(description = "Unique identifier of the album.", required = true) @PathVariable
          final UUID albumId) {
    try {
      return ResponseEntity.ok(albumService.getAlbumDetails(albumId));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Create an album",
      description =
"""
Creates an album without songs.

Notes:
- A missing or blank `customQuestion` means that the default question is used.
- `removeCustomAnswers` has no effect here.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Album created. Returns its ID.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(type = "string", format = "uuid"))),
    @ApiResponse(
        responseCode = "400",
        description = "Name is missing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Album name must be given\"}"))),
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
  public ResponseEntity<?> createAlbum(@RequestBody final SaveAlbumRequest request) {
    try {
      return ResponseEntity.status(HttpStatus.CREATED).body(albumService.createAlbum(request));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Update an album",
      description =
"""
Replaces the name and custom question of an album. The name is required.

Notes:
- A missing or blank `customQuestion` restores the default question.
- `removeCustomAnswers` also clears the custom answers of the album. It only has an effect if the
  album has no custom question after the update.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Album updated.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Name is missing, or the album ID is not a valid UUID.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Album name must be given\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "The album does not exist or was deleted.",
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
  @PatchMapping("/{albumId}")
  public ResponseEntity<?> updateAlbum(
      @Parameter(description = "Unique identifier of the album.", required = true) @PathVariable
          final UUID albumId,
      @RequestBody final SaveAlbumRequest request) {
    try {
      albumService.updateAlbum(albumId, request);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Delete an album",
      description =
"""
Removes an album from the library. Its songs are kept.

Notes:
- Games that already scheduled songs of the album still play them.
- Deleting the same album again returns 404.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Album deleted.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Album ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "The album does not exist or was deleted.",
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
  @DeleteMapping("/{albumId}")
  public ResponseEntity<?> deleteAlbum(
      @Parameter(description = "Unique identifier of the album.", required = true) @PathVariable
          final UUID albumId) {
    try {
      albumService.deleteAlbum(albumId);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
