package com.cevapinxile.cestereg.io.assets;

import static com.cevapinxile.cestereg.prep.service.support.Mp3TestFixture.mp3;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cevapinxile.cestereg.api.quiz.dto.response.ImageAsset;
import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.config.AssetProperties;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

class LocalAssetGatewayTest {

  @TempDir Path tempDir;

  @Nested
  class AlbumImages {

    @ParameterizedTest
    @CsvSource({"png,image/png", "jpg,image/jpeg", "jpeg,image/jpeg", "webp,image/webp"})
    void resolvesSupportedExtensionsWithTheirMimeTypes(
        final String extension, final String mimeType) throws Exception {
      final UUID albumId = UUID.randomUUID();
      final byte[] expectedBytes = new byte[] {3, 1, 4, 1, 5};
      writeImage("albums", albumId, extension, expectedBytes);

      final ImageAsset actual = gateway().readAlbumImage(albumId);

      assertArrayEquals(expectedBytes, actual.bytes());
      assertEquals(mimeType, actual.mimeType());
    }

    @Test
    void prefersFirstSupportedExtensionWhenDuplicateAlbumAssetsExist() throws Exception {
      final UUID albumId = UUID.randomUUID();
      writeImage("albums", albumId, "webp", new byte[] {9});
      writeImage("albums", albumId, "jpeg", new byte[] {8});
      writeImage("albums", albumId, "png", new byte[] {7});

      final ImageAsset actual = gateway().readAlbumImage(albumId);

      assertArrayEquals(new byte[] {7}, actual.bytes());
      assertEquals("image/png", actual.mimeType());
    }

    @Test
    void missingAlbumImageUsesAssetNotFoundContract() {
      final UUID albumId = UUID.randomUUID();

      final AssetAccessException actual =
          assertThrows(AssetAccessException.class, () -> gateway().readAlbumImage(albumId));

      assertEquals(
          "{\"error\":\"E007 - Asset Not Found\", \"message\":\"Image not found for album "
              + albumId
              + "\"}",
          actual.toString());
    }
  }

  @Nested
  class TeamImages {

    @Test
    void resolvesTeamImagesFromTheTeamDirectoryWithMimeMetadata() throws Exception {
      final UUID teamId = UUID.randomUUID();
      final byte[] expectedBytes = new byte[] {6, 2, 6};
      writeImage("teams", teamId, "webp", expectedBytes);

      final ImageAsset actual = gateway().readTeamImage(teamId);

      assertArrayEquals(expectedBytes, actual.bytes());
      assertEquals("image/webp", actual.mimeType());
    }

    @Test
    void missingTeamImageUsesTeamSpecificAssetNotFoundContract() {
      final UUID teamId = UUID.randomUUID();

      final AssetAccessException actual =
          assertThrows(AssetAccessException.class, () -> gateway().readTeamImage(teamId));

      assertEquals(
          "{\"error\":\"E007 - Asset Not Found\", \"message\":\"Image not found for team "
              + teamId
              + "\"}",
          actual.toString());
    }
  }

  @Nested
  class Drafts {

    @Test
    void newDraftReplacesThePreviousOne() throws Exception {
      final UUID previous = gateway().saveDraftMp3(mp3(100));

      final UUID current = gateway().saveDraftMp3(mp3(50));

      assertArrayEquals(mp3(50), gateway().readDraftMp3(current).getContentAsByteArray());
      assertThrows(AssetAccessException.class, () -> gateway().readDraftMp3(previous));
    }

    @Test
    void findsCurrentDraftUntilItIsRemoved() throws Exception {
      assertEquals(Optional.empty(), gateway().findCurrentDraftId());

      final UUID draftId = gateway().saveDraftMp3(mp3(100));
      assertEquals(Optional.of(draftId), gateway().findCurrentDraftId());

      gateway().removeDraftMp3(draftId);
      assertEquals(Optional.empty(), gateway().findCurrentDraftId());
    }

    @Test
    void currentDraftIgnoresUnexpectedFiles() throws Exception {
      final UUID draftId = gateway().saveDraftMp3(mp3(100));
      final Path folder = tempDir.resolve("audio/temp");
      Files.createFile(folder.resolve("my song.mp3"));
      Files.createFile(folder.resolve("1-1-1-1-1.mp3"));
      Files.createFile(folder.resolve("._" + draftId + ".mp3"));

      assertEquals(Optional.of(draftId), gateway().findCurrentDraftId());

      gateway().removeDraftMp3(draftId);
      assertEquals(Optional.empty(), gateway().findCurrentDraftId());
    }

    @Test
    void rejectedFileKeepsThePreviousDraft() throws Exception {
      final UUID previous = gateway().saveDraftMp3(mp3(100));

      assertThrows(
          InvalidArgumentException.class, () -> gateway().saveDraftMp3(new byte[] {1, 2, 3}));

      assertEquals(Optional.of(previous), gateway().findCurrentDraftId());
      assertArrayEquals(mp3(100), gateway().readDraftMp3(previous).getContentAsByteArray());
    }

    @Test
    void canceledUploadKeepsThePreviousDraft() throws Exception {
      final UUID previous = gateway().saveDraftMp3(mp3(100));
      final MultipartFile upload =
          new MockMultipartFile("file", mp3(50)) {
            @Override
            public void transferTo(final File destination) throws IOException {
              super.transferTo(destination);
              Thread.currentThread().interrupt();
            }
          };

      try {
        assertThrows(CancellationException.class, () -> gateway().saveDraftMp3(upload));
      } finally {
        Thread.interrupted();
      }

      assertEquals(Optional.of(previous), gateway().findCurrentDraftId());
    }

    @Test
    void rejectsEmptyAndNonMp3Files() {
      assertThrows(InvalidArgumentException.class, () -> gateway().saveDraftMp3(new byte[] {}));
      assertThrows(
          InvalidArgumentException.class, () -> gateway().saveDraftMp3(new byte[] {1, 2, 3}));
      assertThrows(InvalidArgumentException.class, () -> gateway().saveDraftMp3(new byte[10_000]));
    }

    @Test
    void rejectsDraftLongerThanTenMinutes() {
      assertThrows(InvalidArgumentException.class, () -> gateway().saveDraftMp3(mp3(24_000)));
    }

    @Test
    void rejectsLowSampleRate() {
      final byte[] mp3 = new byte[5_220];
      for (int i = 0; i < mp3.length; i += 522) {
        // MPEG-2 Layer III, 80 kbit/s, 22.05 kHz
        System.arraycopy(new byte[] {(byte) 0xFF, (byte) 0xF3, (byte) 0x90, 0}, 0, mp3, i, 4);
      }

      final InvalidArgumentException actual =
          assertThrows(InvalidArgumentException.class, () -> gateway().saveDraftMp3(mp3));

      assertTrue(actual.toString().contains("at least 32 kHz"));
    }

    @Test
    void rejectsFileAboveSizeLimit() {
      final AssetProperties properties = new AssetProperties();
      properties.setBaseDir(tempDir.toString());
      properties.setMaxFileSize(DataSize.ofKilobytes(10));
      final LocalAssetGateway gateway = new LocalAssetGateway(properties);

      assertThrows(InvalidArgumentException.class, () -> gateway.saveDraftMp3(mp3(25)));
    }

    @Test
    void removingMissingDraftSucceeds() throws Exception {
      final UUID draftId = gateway().saveDraftMp3(mp3(100));

      gateway().removeDraftMp3(draftId);
      gateway().removeDraftMp3(draftId);

      assertThrows(AssetAccessException.class, () -> gateway().readDraftMp3(draftId));
    }
  }

  private LocalAssetGateway gateway() {
    final AssetProperties properties = new AssetProperties();
    properties.setBaseDir(tempDir.toString());
    return new LocalAssetGateway(properties);
  }

  private void writeImage(
      final String directory, final UUID id, final String extension, final byte[] bytes)
      throws Exception {
    final Path folder = Files.createDirectories(tempDir.resolve("images").resolve(directory));
    Files.write(folder.resolve(id + "." + extension), bytes);
  }
}
