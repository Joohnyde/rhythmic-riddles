package com.cevapinxile.cestereg.core.service.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;

class PagingTest {

  @Test
  void smallestAndLargestSizesAreAccepted() throws Exception {
    assertEquals(PageRequest.of(0, 1), Paging.of(0, 1));
    assertEquals(PageRequest.of(3, 100), Paging.of(3, 100));
  }

  @ParameterizedTest
  @CsvSource({"-1,20", "2147483647,2", "0,0", "0,-1", "0,101"})
  void valuesOutOfRangeAreRejected(final int page, final int size) {
    assertThrows(InvalidArgumentException.class, () -> Paging.of(page, size));
  }
}
