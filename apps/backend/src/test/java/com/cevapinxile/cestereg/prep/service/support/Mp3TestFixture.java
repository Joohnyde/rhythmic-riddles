package com.cevapinxile.cestereg.prep.service.support;

/** Builds MP3s whose frames carry their own number, so tests can tell which ones were kept. */
public final class Mp3TestFixture {

  /** Length of a 128 kbit/s, 44.1 kHz frame. */
  public static final int FRAME_BYTES = 417;

  /** One second of audio is slightly more than 38 frames. */
  public static final double FRAME_SECONDS = 1152 / 44100.0;

  private Mp3TestFixture() {}

  public static byte[] mp3(final int frames) {
    final byte[] mp3 = new byte[frames * FRAME_BYTES];
    for (int i = 0; i < frames; i++) {
      final int offset = i * FRAME_BYTES;
      mp3[offset] = (byte) 0xFF;
      mp3[offset + 1] = (byte) 0xFB;
      mp3[offset + 2] = (byte) 0x90;
      mp3[offset + 100] = (byte) i;
    }
    return mp3;
  }
}
