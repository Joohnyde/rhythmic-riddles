/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.request;

import org.apache.commons.lang3.StringUtils;

/**
 * Metadata of a new or existing album.
 *
 * @param name display name
 * @param customQuestion question shown instead of the default one, null or blank for none
 * @param removeCustomAnswers whether an update without a custom question also clears the custom
 *     answers of the album, false by default
 * @author denijal
 */
public record SaveAlbumRequest(String name, String customQuestion, Boolean removeCustomAnswers) {

  public SaveAlbumRequest {
    customQuestion = StringUtils.defaultIfBlank(customQuestion, null);
  }
}
