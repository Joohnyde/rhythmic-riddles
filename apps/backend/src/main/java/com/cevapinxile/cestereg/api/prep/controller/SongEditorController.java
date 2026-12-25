/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.controller;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResponse;
import com.cevapinxile.cestereg.common.cancellation.Cancelable;
import com.cevapinxile.cestereg.prep.service.SongEditorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * @author denijal
 */
@Tag(name = "Song Editor")
@RestController
@RequestMapping("/api/v1/song-editor")
@CrossOrigin(origins = "*")
public class SongEditorController {

  private static final Logger LOG = LoggerFactory.getLogger(SongEditorController.class);

  @Autowired private SongEditorService songEditorService;

  @Operation(
      summary = "Search for songs",
      description =
"""
Searches all music providers at once. A provider link is only looked up by that provider.

Notes:
- A provider that fails or takes longer than 10 seconds is left out of the response.
- Can be canceled with DELETE /api/v1/requests/{id}, using the X-Request-ID of this request.
""",
      parameters =
          @Parameter(
              name = "X-Request-ID",
              in = ParameterIn.HEADER,
              required = true,
              description =
                  "Client-generated UUIDv7, at most 30 seconds old. Used to cancel the request.",
              schema = @Schema(type = "string", format = "uuid")))
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Results grouped by provider.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = SongSearchResponse.class))),
    @ApiResponse(responseCode = "204", description = "Request was canceled.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Search term is missing or blank, or X-Request-ID is missing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"You must provide a search term\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "X-Request-ID is invalid.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Request ID must be a UUIDv7\"}"))),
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
  @Cancelable
  @GetMapping("search")
  public ResponseEntity<?> search(
      @Parameter(description = "Search text or a link to a song.", required = true)
          @RequestParam("term")
          final String term)
      throws InterruptedException {
    try {
      return ResponseEntity.ok(songEditorService.search(term));
    } catch (CancellationException | InterruptedException ex) {
      throw ex;
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Create a draft",
      description =
"""
Stores an MP3 as the current draft and returns its ID.

Workflow:
- Exactly one of file or url must be provided. Links are rejected until the providers are implemented.
- A valid MP3 replaces the previous draft. A rejected one does not.
- The MP3 must be sampled at 32 kHz or more, be shorter than 10 minutes and fit the size limit (25 MB by default).

Notes:
- Can be canceled with DELETE /api/v1/requests/{id}, using the X-Request-ID of this request.
""",
      parameters =
          @Parameter(
              name = "X-Request-ID",
              in = ParameterIn.HEADER,
              required = true,
              description =
                  "Client-generated UUIDv7, at most 30 seconds old. Used to cancel the request.",
              schema = @Schema(type = "string", format = "uuid")))
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Draft created. Returns its ID.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(type = "string", format = "uuid"))),
    @ApiResponse(responseCode = "204", description = "Request was canceled.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Both or neither of file and url were provided, or X-Request-ID is missing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"You must provide either a song URL or a local file but not both\"}"))),
    @ApiResponse(
        responseCode = "413",
        description = "Upload is larger than 25 MB. The response has no body.",
        content = @Content),
    @ApiResponse(
        responseCode = "422",
        description = "File is not a supported MP3, or the link or X-Request-ID is invalid.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"File is not a valid MP3\"}"))),
    @ApiResponse(
        responseCode = "503",
        description = "Draft could not be stored.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E008 - Asset Unavailable\","
                                + "\"message\":\"Failed saving draft\"}"))),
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
  @Cancelable
  @PostMapping(value = "drafts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<?> createDraft(
      @Parameter(description = "Link to a song.") @RequestParam(required = false) final String url,
      @Parameter(description = "Local MP3 file.") @RequestParam(required = false)
          final MultipartFile file) {
    try {
      return ResponseEntity.status(HttpStatus.CREATED)
          .body(songEditorService.createDraft(url, file));
    } catch (CancellationException ex) {
      throw ex;
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get the current draft ID",
      description =
"""
Returns the ID of the current draft, so that editing can continue after a page refresh or restart.

Notes:
- A draft that is still being created is not returned.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "ID of the current draft.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(type = "string", format = "uuid"))),
    @ApiResponse(responseCode = "204", description = "There is no draft.", content = @Content),
    @ApiResponse(
        responseCode = "503",
        description = "Drafts could not be read.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E008 - Asset Unavailable\","
                                + "\"message\":\"Failed reading the current draft\"}"))),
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
  @GetMapping("drafts/current")
  public ResponseEntity<?> findCurrentDraftId() {
    try {
      final Optional<UUID> maybeDraftId = songEditorService.findCurrentDraftId();
      return maybeDraftId.isPresent()
          ? ResponseEntity.ok(maybeDraftId.get())
          : ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Get draft audio (mp3)",
      description =
"""
Returns the draft as audio/mpeg.

Notes:
- Supports HTTP Range requests, so the player can seek.
""")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Whole draft.",
        content =
            @Content(
                mediaType = "audio/mpeg",
                schema = @Schema(type = "string", format = "binary"))),
    @ApiResponse(
        responseCode = "206",
        description = "Requested part of the draft.",
        content =
            @Content(
                mediaType = "audio/mpeg",
                schema = @Schema(type = "string", format = "binary"))),
    @ApiResponse(
        responseCode = "400",
        description = "Draft ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "404",
        description = "Draft does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E007 - Asset Not Found\","
                                + "\"message\":\"Draft not found\"}"))),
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
  @GetMapping("drafts/{draftId}")
  public ResponseEntity<?> readDraftMp3(
      @Parameter(description = "Unique identifier of the draft.", required = true) @PathVariable
          final UUID draftId) {
    try {
      return ResponseEntity.ok()
          .contentType(MediaType.valueOf("audio/mpeg"))
          .body(songEditorService.readDraftMp3(draftId));
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Save a draft as a song",
      description =
"""
Crops the snippet and the answer from the draft and creates the song.

Workflow:
- Crop ranges are in seconds from the beginning of the draft and may overlap.
- The song keeps the ID of the draft.
- The draft is removed once the song is saved. If saving fails, it stays available for another try.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Song created.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Authors, title or a crop range is missing.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E000 - An argument is missing\","
                                + "\"message\":\"Song needs a crop range for both snippet and answer\"}"))),
    @ApiResponse(
        responseCode = "404",
        description = "Draft does not exist.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E007 - Asset Not Found\","
                                + "\"message\":\"Draft not found\"}"))),
    @ApiResponse(
        responseCode = "422",
        description = "Crop range is invalid, or the song already exists.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E002 - Malformed argument\","
                                + "\"message\":\"Crop range exceeds the draft duration\"}"))),
    @ApiResponse(
        responseCode = "503",
        description = "Audio could not be read or stored.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E008 - Asset Unavailable\","
                                + "\"message\":\"Failed saving audio file\"}"))),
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
  @PostMapping("drafts/{draftId}/commit")
  public ResponseEntity<?> saveSong(
      @Parameter(description = "Unique identifier of the draft.", required = true) @PathVariable
          final UUID draftId,
      @RequestBody final SaveSongRequest request) {
    try {
      songEditorService.saveSong(draftId, request);
      return ResponseEntity.status(HttpStatus.CREATED).build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }

  @Operation(
      summary = "Discard a draft",
      description =
"""
Removes the draft. Succeeds even if it was already removed.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Draft removed.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Draft ID is not a valid UUID.",
        content = @Content),
    @ApiResponse(
        responseCode = "503",
        description = "Draft could not be removed.",
        content =
            @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = ErrorResponse.class),
                examples =
                    @ExampleObject(
                        value =
                            "{\"error\":\"E008 - Asset Unavailable\","
                                + "\"message\":\"Failed removing draft\"}"))),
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
  @DeleteMapping("drafts/{draftId}")
  public ResponseEntity<?> discardDraft(
      @Parameter(description = "Unique identifier of the draft.", required = true) @PathVariable
          final UUID draftId) {
    try {
      songEditorService.discardDraft(draftId);
      return ResponseEntity.noContent().build();
    } catch (Exception ex) {
      return handleApiException(LOG, ex);
    }
  }
}
