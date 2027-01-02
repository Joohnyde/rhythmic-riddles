/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.quiz.dto.response;

import java.util.Comparator;
import java.util.List;

/**
 * Albums assigned to a game.
 *
 * @param max configured number of albums to play
 * @param picked picked albums, in the order they were picked
 * @param notPicked albums that were not picked
 * @author denijal
 */
public record GameAlbums(int max, List<CategorySimple> picked, List<CategorySimple> notPicked) {

  public GameAlbums(final int max, final List<CategorySimple> categories) {
    this(
        max,
        categories.stream()
            .filter(category -> category.getOrdinalNumber() != null)
            .sorted(Comparator.comparing(CategorySimple::getOrdinalNumber))
            .toList(),
        categories.stream().filter(category -> category.getOrdinalNumber() == null).toList());
  }
}
