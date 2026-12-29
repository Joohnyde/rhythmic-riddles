/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.prep.dto.response;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * One page of a list.
 *
 * @param items results on this page
 * @param page page number, starting at 0
 * @param size requested page size
 * @param total number of results on all pages
 * @param <T> type of the results
 * @author denijal
 */
public record PageResponse<T>(List<T> items, int page, int size, long total) {

  public PageResponse(final Page<T> result) {
    this(result.getContent(), result.getNumber(), result.getSize(), result.getTotalElements());
  }
}
