/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.request;

/**
 * Part of a draft MP3 to keep, as offsets from its beginning.
 *
 * @param startSeconds start of the range, in seconds
 * @param endSeconds end of the range, in seconds
 * @author denijal
 */
public record Mp3CropRange(Double startSeconds, Double endSeconds) {

  public boolean isValid() {
    return startSeconds != null
        && endSeconds != null
        && Double.isFinite(endSeconds)
        && startSeconds >= 0
        && endSeconds > startSeconds;
  }

  public Double durationSeconds() {
    return endSeconds - startSeconds;
  }
}
