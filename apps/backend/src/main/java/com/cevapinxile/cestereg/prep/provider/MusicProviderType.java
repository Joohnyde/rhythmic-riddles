/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Enum.java to edit this template
 */
package com.cevapinxile.cestereg.prep.provider;

import org.apache.commons.lang3.StringUtils;

/**
 * @author denijal
 */
public enum MusicProviderType {
  SPOTIFY("https://open.spotify.com/"),
  YOUTUBE("https://www.youtube.com/", "https://youtube.com/", "https://youtu.be/"),
  APPLE_MUSIC("https://music.apple.com/");

  private final String[] linkPrefixes;

  MusicProviderType(String... linkPrefixes) {
    this.linkPrefixes = linkPrefixes;
  }

  public boolean matches(final String link) {
    return StringUtils.startsWithAny(link, linkPrefixes);
  }
}
