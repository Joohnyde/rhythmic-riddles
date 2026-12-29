package com.cevapinxile.cestereg.api.prep.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cevapinxile.cestereg.api.prep.dto.request.SaveAlbumRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumDetailsResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.AlbumPreview;
import com.cevapinxile.cestereg.api.prep.dto.response.PageResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongPreview;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.InvalidReferencedObjectException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.service.AlbumService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AlbumController.class)
class AlbumControllerTest {

  private static final String ALBUMS = "/api/v1/albums";

  private final UUID albumId = UUID.randomUUID();

  @Autowired private MockMvc mockMvc;
  @MockitoBean private AlbumService albumService;

  @Test
  void firstPageIsReturnedByDefault() throws Exception {
    when(albumService.getAlbums("", null, null, 0, 20))
        .thenReturn(
            new PageResponse<>(
                List.of(new AlbumPreview(albumId, "Album", "Question", 3, null, null)), 0, 20, 1));

    mockMvc
        .perform(get(ALBUMS))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[0].id").value(albumId.toString()))
        .andExpect(jsonPath("$.items[0].name").value("Album"))
        .andExpect(jsonPath("$.items[0].customQuestion").value("Question"))
        .andExpect(jsonPath("$.items[0].songCount").value(3))
        .andExpect(jsonPath("$.items[0].trackId").doesNotHaveJsonPath())
        .andExpect(jsonPath("$.items[0].customAnswer").doesNotHaveJsonPath())
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(jsonPath("$.size").value(20))
        .andExpect(jsonPath("$.total").value(1));
  }

  @Test
  void albumDetailsAreReturnedAsJson() throws Exception {
    final UUID trackId = UUID.randomUUID();
    when(albumService.getAlbumDetails(albumId))
        .thenReturn(
            new AlbumDetailsResponse(
                albumId,
                "Album",
                "Question",
                LocalDateTime.of(2026, 12, 28, 15, 29, 4),
                new PageResponse<>(
                    List.of(
                        new SongPreview(UUID.randomUUID(), "Artist", "Song", trackId, "Answer")),
                    0,
                    20,
                    1)));

    mockMvc
        .perform(get(ALBUMS + "/{albumId}", albumId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(albumId.toString()))
        .andExpect(jsonPath("$.name").value("Album"))
        .andExpect(jsonPath("$.customQuestion").value("Question"))
        .andExpect(jsonPath("$.changedAt").value("2026-12-28T15:29:04"))
        .andExpect(jsonPath("$.songs.items[0].title").value("Song"))
        .andExpect(jsonPath("$.songs.items[0].trackId").value(trackId.toString()))
        .andExpect(jsonPath("$.songs.total").value(1));
  }

  @Test
  void createdAlbumIdIsReturned() throws Exception {
    when(albumService.createAlbum(new SaveAlbumRequest("Album", null, null))).thenReturn(albumId);

    mockMvc
        .perform(
            post(ALBUMS).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Album\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$").value(albumId.toString()));
  }

  @Test
  void updatePassesAllFields() throws Exception {
    mockMvc
        .perform(
            patch(ALBUMS + "/{albumId}", albumId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    { "name": "Album", "customQuestion": "Question", "removeCustomAnswers": true }
                    """))
        .andExpect(status().isNoContent());

    verify(albumService).updateAlbum(albumId, new SaveAlbumRequest("Album", "Question", true));
  }

  @Test
  void pageOutOfRangeReturnsUnprocessableContent() throws Exception {
    when(albumService.getAlbums("", null, null, 0, 101))
        .thenThrow(new InvalidArgumentException("Size must be between 1 and 100"));

    mockMvc
        .perform(get(ALBUMS + "?size=101"))
        .andExpect(status().is(422))
        .andExpect(jsonPath("$.error").value("E002 - Malformed argument"));
  }

  @Test
  void creationReturnsBadRequestForMissingName() throws Exception {
    when(albumService.createAlbum(any()))
        .thenThrow(new MissingArgumentException("Album name must be given"));

    mockMvc
        .perform(post(ALBUMS).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("E000 - An argument is missing"));
  }

  @Test
  void deleteDoesNotRequireBody() throws Exception {
    mockMvc.perform(delete(ALBUMS + "/{albumId}", albumId)).andExpect(status().isNoContent());

    verify(albumService).deleteAlbum(albumId);
  }

  @Test
  void deletingMissingAlbumReturnsNotFound() throws Exception {
    doThrow(new InvalidReferencedObjectException("Album does not exist"))
        .when(albumService)
        .deleteAlbum(albumId);

    mockMvc
        .perform(delete(ALBUMS + "/{albumId}", albumId))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("E001 - Invalid referenced object"));
  }

  @Test
  void malformedAlbumIdIsRejected() throws Exception {
    mockMvc.perform(delete(ALBUMS + "/{albumId}", "not-a-uuid")).andExpect(status().isBadRequest());

    verifyNoInteractions(albumService);
  }
}
