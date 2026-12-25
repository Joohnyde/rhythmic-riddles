/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.support;

import com.cevapinxile.cestereg.common.cancellation.CancelableRequestRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author denijal
 */
@Tag(name = "Song Editor")
@RestController
@RequestMapping("/api/v1/requests")
@CrossOrigin(origins = "*")
public class RequestCancellationController {

  @Autowired private CancelableRequestRegistry registry;

  @Operation(
      summary = "Cancel a request",
      description =
"""
Cancels a running song search or draft creation.

Notes:
- Safe to repeat, and to call before the request itself arrives or after it has finished.
""")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Cancellation accepted.", content = @Content),
    @ApiResponse(
        responseCode = "400",
        description = "Request ID is not a valid UUID.",
        content = @Content),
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
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> cancel(
      @Parameter(description = "X-Request-ID of the request to cancel.", required = true)
          @PathVariable
          final UUID id) {
    registry.cancel(id);
    return ResponseEntity.noContent().build();
  }
}
