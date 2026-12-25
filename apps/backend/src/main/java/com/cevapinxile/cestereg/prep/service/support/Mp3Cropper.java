/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.prep.service.support;

import com.cevapinxile.cestereg.common.exception.AssetAccessException;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.mpatric.mp3agic.BaseException;
import com.mpatric.mp3agic.InvalidDataException;
import com.mpatric.mp3agic.Mp3File;
import com.mpatric.mp3agic.MpegFrame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Crops an MP3 by copying whole frames (about 26 ms each), without re-encoding.
 *
 * @author denijal
 */
public final class Mp3Cropper {

  private static final int SAMPLES_PER_FRAME = 1152;
  // Browsers can report a slightly longer duration than the frames add up to
  private static final int END_TOLERANCE_FRAMES = 4;

  private Mp3Cropper() {}

  public static byte[] crop(final Path path, final double startSeconds, final double endSeconds)
      throws DerivedException {
    try {
      final Mp3File mp3 = new Mp3File(path);
      final double framesPerSecond = (double) mp3.getSampleRate() / SAMPLES_PER_FRAME;
      final int firstFrame = (int) (startSeconds * framesPerSecond);
      final int endFrame = (int) Math.ceil(endSeconds * framesPerSecond);
      if (firstFrame >= mp3.getFrameCount()
          || endFrame > mp3.getFrameCount() + END_TOLERANCE_FRAMES) {
        throw new InvalidArgumentException("Crop range exceeds the draft duration");
      }

      final byte[] content = Files.readAllBytes(path);
      final int from = skipFrames(content, mp3.getStartOffset(), firstFrame);
      final int to =
          skipFrames(content, from, Math.min(endFrame, mp3.getFrameCount()) - firstFrame);
      return Arrays.copyOfRange(content, from, to);
    } catch (IOException | BaseException e) {
      throw new AssetAccessException(
          AssetAccessException.Reason.UNREADABLE, "Failed cropping " + path.getFileName());
    }
  }

  private static int skipFrames(final byte[] content, final int offset, final int count)
      throws InvalidDataException {
    int position = offset;
    for (int i = 0; i < count; i++) {
      final byte[] header = Arrays.copyOfRange(content, position, position + 4);
      position += new MpegFrame(header).getLengthInBytes();
    }
    return position;
  }
}
