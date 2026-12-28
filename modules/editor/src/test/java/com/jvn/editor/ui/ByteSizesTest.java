package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ByteSizesTest {
  @ParameterizedTest
  @CsvSource({
      "0, 0 B, 0 B",
      "1023, 1023 B, 1023 B",
      "1536, 1.5 KB, 1.5 KB",
      "12700, 12.4 KB, 12 KB",
      "2097152, 2.0 MB, 2.0 MB",
      "1342177280, 1.25 GB, 1.3 GB",
      "2199023255552, 2048.00 GB, 2.0 TB"})
  void formatsSizes(long bytes, String precise, String rounded) {
    assertEquals(precise, ByteSizes.precise(bytes));
    assertEquals(rounded, ByteSizes.rounded(bytes));
  }

  @Test
  void megabytesAreWholeOrUnknown() {
    assertEquals("1 MB", ByteSizes.megabytes(2_000_000));
    assertEquals("unknown", ByteSizes.megabytes(-1));
  }
}
