package com.cevapinxile.cestereg.prep.service.support;

import static com.cevapinxile.cestereg.prep.service.support.Mp3TestFixture.FRAME_BYTES;
import static com.cevapinxile.cestereg.prep.service.support.Mp3TestFixture.FRAME_SECONDS;
import static com.cevapinxile.cestereg.prep.service.support.Mp3TestFixture.mp3;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Mp3CropperTest {

  @TempDir Path tempDir;

  @Test
  void keepsOnlyFramesInsideTheRange() throws Exception {
    final byte[] source = mp3(100);

    final byte[] clip = Mp3Cropper.crop(write(source), 10.5 * FRAME_SECONDS, 19.5 * FRAME_SECONDS);

    assertArrayEquals(frames(source, 10, 20), clip);
  }

  @Test
  void ignoresTagAndInfoFrameBeforeTheAudio() throws Exception {
    final byte[] audio = mp3(101);
    System.arraycopy("Info".getBytes(StandardCharsets.US_ASCII), 0, audio, 36, 4);
    final byte[] tag = new byte[30];
    System.arraycopy(new byte[] {'I', 'D', '3', 3, 0, 0, 0, 0, 0, 20}, 0, tag, 0, 10);
    final byte[] source = Arrays.copyOf(tag, tag.length + audio.length);
    System.arraycopy(audio, 0, source, tag.length, audio.length);

    final byte[] clip = Mp3Cropper.crop(write(source), 0, 4.5 * FRAME_SECONDS);

    assertArrayEquals(frames(audio, 1, 6), clip);
  }

  @Test
  void rejectsRangeOutsideTheAudio() throws Exception {
    final Path source = write(mp3(100));

    assertThrows(InvalidArgumentException.class, () -> Mp3Cropper.crop(source, 0, 5));
    assertThrows(InvalidArgumentException.class, () -> Mp3Cropper.crop(source, 5, 6));
  }

  private Path write(final byte[] content) throws Exception {
    return Files.write(tempDir.resolve("source"), content);
  }

  private static byte[] frames(final byte[] source, final int from, final int to) {
    return Arrays.copyOfRange(source, from * FRAME_BYTES, to * FRAME_BYTES);
  }
}
