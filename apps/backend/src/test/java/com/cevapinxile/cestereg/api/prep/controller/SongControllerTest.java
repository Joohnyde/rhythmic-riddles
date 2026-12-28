package com.cevapinxile.cestereg.api.prep.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cevapinxile.cestereg.api.prep.dto.request.UpdateSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.SongDetailsResponse;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.service.SongService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SongController.class)
class SongControllerTest {

  private static final String SONG = "/api/v1/songs/{songId}";

  private final UUID songId = UUID.randomUUID();

  @Autowired private MockMvc mockMvc;
  @MockitoBean private SongService songService;

  @Test
  void songDetailsAreReturnedAsJson() throws Exception {
    final AlbumPreview album = new AlbumPreview(UUID.randomUUID(), "Album");
    when(songService.getSongDetails(songId))
        .thenReturn(
            new SongDetailsResponse(
                songId,
                "Artist",
                "Song",
                List.of(album),
                LocalDateTime.of(2026, 12, 28, 15, 29, 4)));

    mockMvc
        .perform(get(SONG, songId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(songId.toString()))
        .andExpect(jsonPath("$.authors").value("Artist"))
        .andExpect(jsonPath("$.title").value("Song"))
        .andExpect(jsonPath("$.albums[0].name").value("Album"))
        .andExpect(jsonPath("$.changedAt").value("2026-12-28T15:29:04"));
  }

  @Test
  void updatePassesAuthorsAndTitle() throws Exception {
    mockMvc
        .perform(
            patch(SONG, songId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"authors\":\"Artist\",\"title\":\"Song\"}"))
        .andExpect(status().isNoContent());

    verify(songService).updateSong(songId, new UpdateSongRequest("Artist", "Song"));
  }

  @Test
  void updateReturnsBadRequestForMissingMetadata() throws Exception {
    doThrow(new MissingArgumentException("Song authors and title must be given"))
        .when(songService)
        .updateSong(eq(songId), any());

    mockMvc
        .perform(patch(SONG, songId).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("E000 - An argument is missing"));
  }

  @Test
  void deleteDoesNotRequireBody() throws Exception {
    mockMvc.perform(delete(SONG, songId)).andExpect(status().isNoContent());

    verify(songService).deleteSong(songId);
  }

  @Test
  void deletingMissingSongReturnsNotFound() throws Exception {
    doThrow(new InvalidReferencedObjectException("Song does not exist"))
        .when(songService)
        .deleteSong(songId);

    mockMvc
        .perform(delete(SONG, songId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("E001 - Invalid referenced object"));
  }

  @Test
  void malformedSongIdIsRejected() throws Exception {
    mockMvc.perform(delete(SONG, "not-a-uuid")).andExpect(status().isBadRequest());

    verifyNoInteractions(songService);
  }
}
