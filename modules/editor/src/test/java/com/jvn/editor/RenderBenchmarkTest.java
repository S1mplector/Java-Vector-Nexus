package com.jvn.editor;

import java.util.ArrayList;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderBenchmarkTest {
  @Test void averagesSlowestPercentAndCountsMissedIntervals() {
    var samples = new ArrayList<>(Collections.nCopies(198, 10.0));
    samples.add(30.0);
    samples.add(50.0);
    String result = RenderBenchmark.measure(samples, 100, 256L << 20);
    assertTrue(result.contains("1% low 25.0"));
    assertTrue(result.contains("P95 10.00 ms"));
    assertTrue(result.contains("2 spikes"));
    assertTrue(result.contains("~6 missed"));
    assertTrue(result.contains("256 MiB"));
  }
}
