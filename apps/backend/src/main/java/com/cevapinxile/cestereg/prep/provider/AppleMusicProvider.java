/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.prep.provider;

import static com.cevapinxile.cestereg.prep.provider.MusicProviderType.APPLE_MUSIC;

import org.springframework.stereotype.Service;

/**
 * @author denijal
 */
@Service
public class AppleMusicProvider implements MusicProvider {

  @Override
  public MusicProviderType getType() {
    return APPLE_MUSIC;
  }

  // TODO: Search Apple Music
}
