package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FxStartupWarmupTest {
  @Test
  void theJavaFxVersionInUseStillHasTheSlowClass() {
    assertTrue(FxStartupWarmup.load(FxStartupWarmup.CONTRAST_THEMES),
        "check whether this JavaFX version still needs the warm-up");
  }

  @Test
  void aMissingClassIsSkipped() {
    assertFalse(FxStartupWarmup.load("com.example.NotThere"));
  }
}
