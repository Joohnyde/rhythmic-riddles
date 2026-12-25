/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.prep.provider;

import static com.cevapinxile.cestereg.prep.provider.MusicProviderType.YOUTUBE;

import org.springframework.stereotype.Service;

/**
 * @author denijal
 */
@Service
public class YoutubeMusicProvider implements MusicProvider {

  @Override
  public MusicProviderType getType() {
    return YOUTUBE;
  }

  // TODO: Search YouTube
}
