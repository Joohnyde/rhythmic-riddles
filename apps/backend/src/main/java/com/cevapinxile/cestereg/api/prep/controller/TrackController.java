/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.core.service.TrackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Changes which songs albums contain.
 *
 * @author denijal
 */
@Tag(name = "Tracks")
@RestController
@RequestMapping("/api/v1/tracks")
@CrossOrigin(origins = "*")
public class TrackController {

  private static final Logger LOG = LoggerFactory.getLogger(TrackController.class);

  @Autowired private TrackService trackService;

  @Operation(
      summary = "Change tracks",
      description =
"""
Adds songs to albums, changes their custom answers and removes them from albums. Either all changes
are applied or none.

Notes:
- `ADD` needs `albumId` and `songId`. It does nothing if the album already contains the song, not even change its custom answer.
- `UPDATE` needs `trackId` and replaces the custom answer. The album must still contain the song.
- `REMOVE` needs `trackId`. It does nothing if the song was already removed from the album.
- A missing or blank `customAnswer` means that the authors and title are shown.
- Each song can be changed only once per album in one request.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Tracks changed.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description =
            "The list is empty, an action or an ID it needs is missing, or the body is malformed.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Track ID must be given\"}"))),
    @ApiResponse(
        responseCode = "404",
        description =
            "An album, song or track does not exist, or an album, song or updated track was deleted.",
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
        description = "The same song is changed more than once in one album.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Each song can be changed only once per album\"}"))),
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
  @PatchMapping
  public ResponseEntity<?> changeTracks(@RequestBody final List<TrackChange> changes) {
    try {
      trackService.changeTracks(changes);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
