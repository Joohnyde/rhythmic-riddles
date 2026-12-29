package com.cevapinxile.cestereg.core.service.support;

import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import org.springframework.data.domain.PageRequest;

/** Checks the page and size of list requests. */
public final class Paging {

  /** Page size of lists and details if none is requested. */
  public static final int DEFAULT_SIZE = 20;

  private static final int MAX_SIZE = 100;

  private Paging() {}

  /**
   * Creates a page request, rejecting invalid values instead of correcting them.
   *
   * @param page page number, starting at 0
   * @param size page size
   * @return the requested page
   * @throws InvalidArgumentException if the page or size is out of range
   */
  public static PageRequest of(final int page, final int size) throws InvalidArgumentException {
    if (size < 1 || size > MAX_SIZE) {
      throw new InvalidArgumentException("Size must be between 1 and " + MAX_SIZE);
    }
    // The database offset is an int
    if (page < 0 || (long) page * size > Integer.MAX_VALUE) {
      throw new InvalidArgumentException("Page is out of range");
    }
    return PageRequest.of(page, size);
  }
}
