package com.cevapinxile.cestereg.api.prep.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cevapinxile.cestereg.api.prep.dto.request.Mp3CropRange;
import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResponse;
import com.cevapinxile.cestereg.prep.service.SongEditorService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SongEditorController.class)
class SongEditorControllerTest {

  private static final String DRAFTS = "/api/v1/song-editor/drafts";

  private final UUID draftId = UUID.randomUUID();

  @TempDir Path tempDir;

  @Autowired private MockMvc mockMvc;
  @MockitoBean private SongEditorService songEditorService;

  @Test
  void searchOmitsFailedProvider() throws Exception {
    when(songEditorService.search("song"))
        .thenReturn(new SongSearchResponse(List.of(), null, List.of()));

    mockMvc
        .perform(get("/api/v1/song-editor/search").param("term", "song"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.youtubeResults").isEmpty())
        .andExpect(jsonPath("$.spotifyResults").doesNotHaveJsonPath());
  }

  @Test
  void createDraftReturnsItsId() throws Exception {
    when(songEditorService.createDraft(isNull(), any())).thenReturn(draftId);

    mockMvc
        .perform(multipart(DRAFTS).file("file", new byte[] {1}))
        .andExpect(status().isCreated())
        .andExpect(content().string("\"" + draftId + "\""));
  }

  @Test
  void currentDraftReturnsItsIdOrNoContent() throws Exception {
    when(songEditorService.findCurrentDraftId())
        .thenReturn(Optional.of(draftId))
        .thenReturn(Optional.empty());

    mockMvc
        .perform(get(DRAFTS + "/current"))
        .andExpect(status().isOk())
        .andExpect(content().string("\"" + draftId + "\""));
    mockMvc
        .perform(get(DRAFTS + "/current"))
        .andExpect(status().isNoContent())
        .andExpect(content().string(""));
  }

  @Test
  void readDraftSupportsRangeRequests() throws Exception {
    final Path draft = Files.write(tempDir.resolve("draft"), new byte[] {1, 2, 3, 4});
    when(songEditorService.readDraftMp3(draftId)).thenReturn(new FileSystemResource(draft));

    mockMvc
        .perform(get(DRAFTS + "/{id}", draftId).header("Range", "bytes=1-2"))
        .andExpect(status().isPartialContent())
        .andExpect(content().contentType("audio/mpeg"))
        .andExpect(content().bytes(new byte[] {2, 3}));
  }

  @Test
  void saveSongPassesBothRangesInSeconds() throws Exception {
    mockMvc
        .perform(
            post(DRAFTS + "/{id}/commit", draftId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"authors": "Artist", "title": "Song",
                     "snippet": {"startSeconds": 0.5, "endSeconds": 2},
                     "answer": {"startSeconds": 3, "endSeconds": 4.5}}
                    """))
        .andExpect(status().isCreated());

    verify(songEditorService)
        .saveSong(
            eq(draftId),
            eq(
                new SaveSongRequest(
                    new Mp3CropRange(0.5, 2.0), new Mp3CropRange(3.0, 4.5), "Artist", "Song")));
  }

  @Test
  void discardDraftReturnsNoContent() throws Exception {
    mockMvc.perform(delete(DRAFTS + "/{id}", draftId)).andExpect(status().isNoContent());

    verify(songEditorService).discardDraft(draftId);
  }
}
