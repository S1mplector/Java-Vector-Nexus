package com.jvn.fx.image;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class RecentMissesTest {
  // System.nanoTime may be negative.
  private final AtomicLong now = new AtomicLong(-1_000);
  private final RecentMisses misses = new RecentMisses(now::get);

  @Test
  void aFailedSearchCountsOnlyForAMoment() {
    assertFalse(misses.contains("hero.png"));
    misses.add("hero.png");
    assertTrue(misses.contains("hero.png"));
    assertFalse(misses.contains("other.png"));

    now.addAndGet(RecentMisses.RETRY_NANOS - 1);
    assertTrue(misses.contains("hero.png"));
    now.addAndGet(1);
    assertFalse(misses.contains("hero.png"));

    misses.add("hero.png");
    assertTrue(misses.contains("hero.png"));
  }

  @Test
  void clearForgetsAllFailedSearches() {
    misses.add("hero.png");
    misses.clear();
    assertFalse(misses.contains("hero.png"));
  }

  @Test
  void onlyALimitedNumberOfPathsIsRemembered() {
    for (int i = 0; i < 1_000; i++) misses.add("image-" + i);
    assertFalse(misses.contains("image-0"));
    assertTrue(misses.contains("image-999"));
  }
}
