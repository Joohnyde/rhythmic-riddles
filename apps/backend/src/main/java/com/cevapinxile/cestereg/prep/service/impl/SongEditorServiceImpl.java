/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.prep.service.impl;

import static com.cevapinxile.cestereg.common.cancellation.CancellationUtils.checkCancellation;

import com.cevapinxile.cestereg.api.prep.dto.request.Mp3CropRange;
import com.cevapinxile.cestereg.api.prep.dto.request.SaveSongRequest;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResponse;
import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResult;
import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.cevapinxile.cestereg.core.service.SongService;
import com.cevapinxile.cestereg.persistence.entity.SongEntity;
import com.cevapinxile.cestereg.prep.provider.AppleMusicProvider;
import com.cevapinxile.cestereg.prep.provider.MusicProvider;
import com.cevapinxile.cestereg.prep.provider.MusicProviderType;
import com.cevapinxile.cestereg.prep.provider.SpotifyMusicProvider;
import com.cevapinxile.cestereg.prep.provider.YoutubeMusicProvider;
import com.cevapinxile.cestereg.prep.service.SongEditorService;
import com.cevapinxile.cestereg.prep.service.support.Mp3Cropper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Creates songs from a temporary draft MP3.
 *
 * <p>Only one draft exists at a time, so methods that change it are synchronized. The song is saved
 * in a transaction of {@link SongService}, which completes before the lock is released.
 *
 * @author denijal
 */
@Service
public class SongEditorServiceImpl implements SongEditorService {

  private static final Logger LOG = LoggerFactory.getLogger(SongEditorServiceImpl.class);

  @Autowired private SongService songService;

  @Autowired private SpotifyMusicProvider spotifyProvider;
  @Autowired private YoutubeMusicProvider youtubeProvider;
  @Autowired private AppleMusicProvider appleMusicProvider;

  @Autowired private AssetGateway assetGateway;

  private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

  private final Cache<SearchCacheKey, List<SongSearchResult>> searchCache =
      Caffeine.newBuilder().maximumSize(1_000).expireAfterWrite(Duration.ofMinutes(15)).build();

  @Override
  public SongSearchResponse search(final String term)
      throws InterruptedException, DerivedException {

    if (StringUtils.isBlank(term)) {
      throw new MissingArgumentException("You must provide a search term");
    }

    final List<Callable<List<SongSearchResult>>> tasks =
        List.of(
            () -> cachedSearch(youtubeProvider, term),
            () -> cachedSearch(spotifyProvider, term),
            () -> cachedSearch(appleMusicProvider, term));

    final List<Future<List<SongSearchResult>>> results =
        executor.invokeAll(tasks, 10, TimeUnit.SECONDS);

    return new SongSearchResponse(
        getSuccessfulResult(results.get(0)),
        getSuccessfulResult(results.get(1)),
        getSuccessfulResult(results.get(2)));
  }

  /**
   * Returns cached results if there are any. Failed searches are not cached.
   *
   * <p>The provider is called outside of the cache, because an atomic load would make other
   * searches wait for a slow or canceled one. At worst, two equal searches both call the provider.
   */
  private List<SongSearchResult> cachedSearch(final MusicProvider provider, final String term)
      throws DerivedException {
    final SearchCacheKey key = new SearchCacheKey(provider.getType(), term);
    final List<SongSearchResult> cached = searchCache.getIfPresent(key);
    if (cached != null) {
      return cached;
    }

    final List<SongSearchResult> songs = provider.search(term);
    checkCancellation();
    searchCache.put(key, songs);
    return songs;
  }

  private List<SongSearchResult> getSuccessfulResult(final Future<List<SongSearchResult>> result)
      throws InterruptedException {
    try {
      return result.get();
    } catch (ExecutionException | CancellationException e) {
      LOG.warn("Music provider failed or timed out", e);
      return null;
    }
  }

  @Override
  public synchronized UUID createDraft(final String url, final MultipartFile file)
      throws DerivedException {
    final boolean isUrlBlank = StringUtils.isBlank(url);
    final boolean isFileBlank = (file == null);
    if (isUrlBlank == isFileBlank) {
      throw new MissingArgumentException(
          "You must provide either a song URL or a local file but not both");
    }

    if (!isFileBlank) {
      // User uploaded his own file
      return assetGateway.saveDraftMp3(file);
    }

    for (MusicProvider provider : List.of(spotifyProvider, youtubeProvider, appleMusicProvider)) {
      if (provider.getType().matches(url)) {
        return assetGateway.saveDraftMp3(provider.download(url));
      }
    }
    throw new InvalidArgumentException("URL must be a valid YouTube/Spotify/Apple Music link");
  }

  // Not synchronized, so that it does not wait for a draft that is still being downloaded
  @Override
  public Optional<UUID> findCurrentDraftId() throws DerivedException {
    return assetGateway.findCurrentDraftId();
  }

  @Override
  public Resource readDraftMp3(final UUID draftId) throws DerivedException {
    if (draftId == null) {
      throw new MissingArgumentException("Missing draft ID");
    }
    return assetGateway.readDraftMp3(draftId);
  }

  @Override
  public synchronized void saveSong(final UUID draftId, final SaveSongRequest request)
      throws DerivedException {
    if (draftId == null
        || request == null
        || StringUtils.isAnyBlank(request.authors(), request.title())) {
      throw new MissingArgumentException("Song needs a draft ID, authors and a title to be saved");
    }
    final Mp3CropRange snippet = request.snippet();
    final Mp3CropRange answer = request.answer();
    if (snippet == null || answer == null) {
      throw new MissingArgumentException("Song needs a crop range for both snippet and answer");
    }
    if (!snippet.isValid() || !answer.isValid()) {
      throw new InvalidArgumentException("Crop ranges must have a valid start and end");
    }

    final Resource draftMp3 = readDraftMp3(draftId);
    songService.createSong(
        new SongEntity(draftId, request), cropMp3(draftMp3, snippet), cropMp3(draftMp3, answer));

    try {
      assetGateway.removeDraftMp3(draftId);
    } catch (DerivedException e) {
      // The song is already saved, and the next draft replaces this one anyway
      LOG.warn("Song {} was saved but its draft was not removed", draftId);
    }
  }

  private byte[] cropMp3(final Resource draftMp3, final Mp3CropRange range)
      throws DerivedException {
    try {
      return Mp3Cropper.crop(draftMp3.getFile().toPath(), range.startSeconds(), range.endSeconds());
    } catch (IOException e) {
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed reading the draft");
    }
  }

  @Override
  public synchronized void discardDraft(final UUID draftId) throws DerivedException {
    if (draftId == null) {
      throw new MissingArgumentException("Draft ID must be provided in order to discard it");
    }
    assetGateway.removeDraftMp3(draftId);
  }

  private record SearchCacheKey(MusicProviderType type, String term) {}
}
