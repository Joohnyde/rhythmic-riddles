/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Configured limit of a game and how much of it was used.
 *
 * @param max configured limit
 * @param actual how much of the limit was used, left out if it is not counted
 * @author denijal
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameParameter(int max, Long actual) {

  public GameParameter(final int max) {
    this(max, null);
  }
}
