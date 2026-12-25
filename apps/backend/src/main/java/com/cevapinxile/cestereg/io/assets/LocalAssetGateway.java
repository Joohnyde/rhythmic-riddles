package com.cevapinxile.cestereg.io.assets;

import static com.cevapinxile.cestereg.common.cancellation.CancellationUtils.checkCancellation;

import com.cevapinxile.cestereg.api.quiz.dto.response.ImageAsset;
import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.config.AssetProperties;
import com.cevapinxile.cestereg.core.gateway.AssetGateway;
import com.mpatric.mp3agic.BaseException;
import com.mpatric.mp3agic.Mp3File;
import com.mpatric.mp3agic.MpegFrame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

/**
 * Local filesystem-based asset gateway.
 *
 * <p>Base directory is configured via: app.assets.base-dir: /absolute/path/to/data
 *
 * <p>Expected structure under base-dir: audio/snippets/<songId>.mp3 audio/answers/<songId>.mp3
 * audio/temp/<draftId>.mp3 images/teams/<teamId>.(png|jpg|jpeg|webp)
 * images/albums/<albumId>.(png|jpg|jpeg|webp)
 *
 * @author denijal
 */
@Component
public class LocalAssetGateway implements AssetGateway {

  private static final Logger LOG = LoggerFactory.getLogger(LocalAssetGateway.class);

  private static final int MAX_DURATION_SECONDS = 600;

  private final Path basePath;
  private final DataSize maxFileSize;

  public LocalAssetGateway(AssetProperties props) {
    this.basePath = Path.of(props.getBaseDir()).toAbsolutePath().normalize();
    this.maxFileSize = props.getMaxFileSize();
    LOG.info("LocalAssetGateway basePath={}", basePath);
  }

  // -------------------- Audio --------------------
  @Override
  public byte[] readSnippetMp3(final UUID songId) throws DerivedException {
    return readFile(
        resolveAudioPath(songId, AudioType.SNIPPET),
        "Snippet not found for song " + songId,
        "Failed reading snippet for song " + songId);
  }

  @Override
  public byte[] readAnswerMp3(final UUID songId) throws DerivedException {
    return readFile(
        resolveAudioPath(songId, AudioType.ANSWER),
        "Answer not found for song " + songId,
        "Failed reading answer for song " + songId);
  }

  private Path resolveAudioPath(final UUID songId, final AudioType type) {
    return basePath.resolve("audio").resolve(type.folder()).resolve(songId + ".mp3");
  }

  @Override
  public void saveSnippetMp3(final UUID songId, final byte[] content) throws DerivedException {
    saveMp3(resolveAudioPath(songId, AudioType.SNIPPET), content);
  }

  @Override
  public void saveAnswerMp3(final UUID songId, final byte[] content) throws DerivedException {
    saveMp3(resolveAudioPath(songId, AudioType.ANSWER), content);
  }

  @Override
  public void removeSongMp3s(final UUID songId) {
    for (AudioType type : AudioType.values()) {
      final Path path = resolveAudioPath(songId, type);
      try {
        Files.deleteIfExists(path);
      } catch (IOException e) {
        LOG.error("Failed removing {}", path, e);
      }
    }
  }

  private void saveMp3(final Path path, final byte[] content) throws DerivedException {
    try {
      Files.createDirectories(path.getParent());
      Files.write(path, content);
    } catch (IOException e) {
      LOG.error("Failed saving {}", path, e);
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed saving audio file " + path.getFileName());
    }
  }

  // -------------------- Drafts --------------------
  @Override
  public Optional<UUID> findCurrentDraftId() throws DerivedException {
    try (Stream<Path> files = Files.list(draftFolder())) {
      return files
          .map(file -> file.getFileName().toString())
          .filter(name -> name.matches("[0-9a-f-]{36}\\.mp3"))
          .map(name -> UUID.fromString(StringUtils.removeEnd(name, ".mp3")))
          .findFirst();
    } catch (NoSuchFileException e) {
      // The folder is created with the first draft
      return Optional.empty();
    } catch (IOException e) {
      LOG.error("Failed reading the current draft", e);
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed reading the current draft");
    }
  }

  @Override
  public Resource readDraftMp3(final UUID draftId) throws DerivedException {
    final Path path = resolveDraftPath(draftId);

    if (!Files.isRegularFile(path)) {
      throw new AssetAccessException(
          AssetAccessException.Reason.NOT_FOUND, "Draft not found " + draftId);
    }

    return new FileSystemResource(path);
  }

  @Override
  public UUID saveDraftMp3(final byte[] content) throws DerivedException {
    validateSize(content.length);
    return saveDraftMp3(path -> Files.write(path, content));
  }

  @Override
  public UUID saveDraftMp3(final MultipartFile file) throws DerivedException {
    validateSize(file.getSize());
    return saveDraftMp3(path -> file.transferTo(path.toFile()));
  }

  private UUID saveDraftMp3(final DraftWriter writer) throws DerivedException {
    final UUID draftId = UUID.randomUUID();
    final Path upload = draftFolder().resolveSibling("draft.part");

    checkCancellation();
    try {
      Files.createDirectories(draftFolder());
      writer.write(upload);
      validateMp3(upload);
      checkCancellation();

      // Only one draft exists at a time, and only a valid MP3 may replace it
      FileSystemUtils.deleteRecursively(draftFolder());
      Files.createDirectories(draftFolder());
      Files.move(upload, resolveDraftPath(draftId));
    } catch (IOException e) {
      checkCancellation();
      LOG.error("Failed saving draft {}", draftId, e);
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed saving draft " + draftId);
    }

    return draftId;
  }

  @Override
  public void removeDraftMp3(final UUID draftId) throws DerivedException {
    try {
      Files.deleteIfExists(resolveDraftPath(draftId));
    } catch (IOException e) {
      LOG.error("Failed removing draft {}", draftId, e);
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed removing draft " + draftId);
    }
  }

  private Path resolveDraftPath(final UUID draftId) {
    return draftFolder().resolve(draftId + ".mp3");
  }

  private Path draftFolder() {
    return basePath.resolve("audio").resolve("temp");
  }

  private void validateSize(final long size) throws InvalidArgumentException {
    if (size <= 0) {
      throw new InvalidArgumentException("MP3 file is empty");
    }

    if (size > maxFileSize.toBytes()) {
      throw new InvalidArgumentException("MP3 file exceeds " + maxFileSize.toMegabytes() + " MB");
    }
  }

  private void validateMp3(final Path path) throws InvalidArgumentException {
    checkCancellation();
    final Mp3File mp3;

    try {
      mp3 = new Mp3File(path);
    } catch (IOException | BaseException | IllegalArgumentException e) {
      throw new InvalidArgumentException("File is not a valid MP3");
    }

    // mp3agic miscalculates frame lengths of low sample rate (MPEG-2) files
    if (!MpegFrame.MPEG_LAYER_3.equals(mp3.getLayer())
        || !MpegFrame.MPEG_VERSION_1_0.equals(mp3.getVersion())) {
      throw new InvalidArgumentException("Only MP3 files with at least 32 kHz are supported");
    }

    if (mp3.getLengthInSeconds() >= MAX_DURATION_SECONDS) {
      throw new InvalidArgumentException("MP3 duration must be under 10 minutes");
    }
  }

  @FunctionalInterface
  private interface DraftWriter {
    void write(Path path) throws IOException;
  }

  // -------------------- Images --------------------
  @Override
  public ImageAsset readTeamImage(final UUID teamId) throws DerivedException {
    return readImage(
        basePath.resolve("images").resolve("teams"),
        teamId,
        "Image not found for team " + teamId,
        "Failed reading image for team " + teamId);
  }

  @Override
  public ImageAsset readAlbumImage(final UUID albumId) throws DerivedException {
    return readImage(
        basePath.resolve("images").resolve("albums"),
        albumId,
        "Image not found for album " + albumId,
        "Failed reading image for album " + albumId);
  }

  private ImageAsset readImage(
      final Path folder,
      final UUID id,
      final String notFoundMessage,
      final String unreadableMessage)
      throws DerivedException {

    final Optional<ImagePath> imagePath = findImage(folder, id);

    if (imagePath.isEmpty()) {
      throw new AssetAccessException(AssetAccessException.Reason.NOT_FOUND, notFoundMessage);
    }

    final ImagePath image = imagePath.get();

    return new ImageAsset(
        readFile(image.path(), notFoundMessage, unreadableMessage), image.extension().mimeType());
  }

  private Optional<ImagePath> findImage(final Path folder, final UUID id) {
    for (ImageExtension extension : ImageExtension.values()) {
      final Path candidate = folder.resolve(id + "." + extension.extension());

      if (Files.isRegularFile(candidate)) {
        return Optional.of(new ImagePath(candidate, extension));
      }
    }

    return Optional.empty();
  }

  // -------------------- File reading --------------------
  private byte[] readFile(
      final Path path, final String notFoundMessage, final String unreadableMessage)
      throws DerivedException {

    if (!Files.isRegularFile(path)) {
      throw new AssetAccessException(AssetAccessException.Reason.NOT_FOUND, notFoundMessage);
    }

    try {
      return Files.readAllBytes(path);
    } catch (IOException e) {
      throw new AssetAccessException(AssetAccessException.Reason.UNREADABLE, unreadableMessage);
    }
  }

  private record ImagePath(Path path, ImageExtension extension) {}
}

enum AudioType {
  SNIPPET("snippets"),
  ANSWER("answers");

  private final String folderName;

  AudioType(String folderName) {
    this.folderName = folderName;
  }

  public String folder() {
    return folderName;
  }

  @Override
  public String toString() {
    return folderName;
  }
}

enum ImageExtension {
  PNG("png", "image/png"),
  JPG("jpg", "image/jpeg"),
  JPEG("jpeg", "image/jpeg"),
  WEBP("webp", "image/webp");

  private final String extension;
  private final String mimeType;

  ImageExtension(String extension, String mimeType) {
    this.extension = extension;
    this.mimeType = mimeType;
  }

  public String extension() {
    return extension;
  }

  public String mimeType() {
    return mimeType;
  }
}
