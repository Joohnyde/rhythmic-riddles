package com.cevapinxile.cestereg.prep.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MusicProviderTypeTest {

  @ParameterizedTest
  @CsvSource({
    "https://open.spotify.com/track/1,SPOTIFY",
    "https://www.youtube.com/watch?v=1,YOUTUBE",
    "https://youtu.be/1,YOUTUBE",
    "https://music.apple.com/us/song/1,APPLE_MUSIC",
    "https://open.spotify.com.evil.example/track/1,",
    "https://example.com/song,"
  })
  void recognizesOnlyLinksOfTheProvider(final String link, final MusicProviderType expected) {
    final MusicProviderType actual =
        Arrays.stream(MusicProviderType.values())
            .filter(type -> type.matches(link))
            .findFirst()
            .orElse(null);

    assertEquals(expected, actual);
  }
}
