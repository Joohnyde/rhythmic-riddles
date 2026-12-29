package com.cevapinxile.cestereg.api.prep.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cevapinxile.cestereg.api.prep.dto.request.TrackChange;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.service.TrackService;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TrackController.class)
class TrackControllerTest {

  private final UUID albumId = UUID.randomUUID();
  private final UUID songId = UUID.randomUUID();

  @Autowired private MockMvc mockMvc;
  @MockitoBean private TrackService trackService;

  @Test
  void changesAreReadFromAList() throws Exception {
    mockMvc
        .perform(
            patch("/api/v1/tracks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    [
                      { "action": "ADD", "albumId": "%1$s", "songId": "%2$s", "customAnswer": "A" },
                      { "action": "UPDATE", "trackId": "%2$s", "customAnswer": null },
                      { "action": "REMOVE", "trackId": "%1$s" }
                    ]
                    """
                        .formatted(albumId, songId)))
        .andExpect(status().isNoContent());

    verify(trackService)
        .changeTracks(
            List.of(
                new TrackChange(TrackChange.Action.ADD, null, albumId, songId, "A"),
                new TrackChange(TrackChange.Action.UPDATE, songId, null, null, null),
                new TrackChange(TrackChange.Action.REMOVE, albumId, null, null, null)));
  }

  @Test
  void unknownActionIsRejected() throws Exception {
    mockMvc
        .perform(
            patch("/api/v1/tracks")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    [{ "action": "DELETE", "albumId": "%s", "songId": "%s" }]
                    """
                        .formatted(albumId, songId)))
        .andExpect(status().isBadRequest());

    verifyNoInteractions(trackService);
  }

  @ParameterizedTest
  @MethodSource("serviceErrors")
  void serviceErrorsAreMappedToTheirStatusAndCode(
      final DerivedException exception, final int status, final String error) throws Exception {
    doThrow(exception).when(trackService).changeTracks(any());

    mockMvc
        .perform(patch("/api/v1/tracks").contentType(MediaType.APPLICATION_JSON).content("[]"))
        .andExpect(status().is(status))
        .andExpect(jsonPath("$.error").value(error));
  }

  private static Stream<Arguments> serviceErrors() {
    return Stream.of(
        Arguments.of(
            new MissingArgumentException("Track ID must be given"),
            400,
            "E000 - An argument is missing"),
        Arguments.of(
            new InvalidReferencedObjectException("Album does not exist"),
            404,
            "E001 - Invalid referenced object"),
        Arguments.of(
            new InvalidArgumentException("Each song can be changed only once per album"),
            422,
            "E002 - Malformed argument"));
  }
}
