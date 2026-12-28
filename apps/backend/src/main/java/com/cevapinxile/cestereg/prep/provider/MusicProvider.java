/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.cevapinxile.cestereg.prep.provider;

import com.cevapinxile.cestereg.api.prep.dto.response.SongSearchResult;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/**
 * @author denijal
 */
public interface MusicProvider {

  /** Tells links apart from search text. */
  String LINK_PREFIX = "http";

  MusicProviderType getType();

  default byte[] download(final String url) {
    return new byte[] {};
  }

  /**
   * Searches this provider. Failed and interrupted searches must throw instead of returning an
   * empty list, because returned results are cached.
   *
   * @param term search text or a link of this provider
   * @return found songs, empty if there are none
   */
  default List<SongSearchResult> doSearch(final String term) {
    return List.of();
  }

  default List<SongSearchResult> search(final String term) throws DerivedException {
    if (StringUtils.isBlank(term)) {
      throw new InvalidArgumentException("Search term must be given");
    }
    if (term.startsWith(MusicProvider.LINK_PREFIX) && !getType().matches(term)) {
      return List.of();
    }

    return doSearch(term);
  }
}
