package com.jvn.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.jvn.core.config.ApplicationConfig;

class EngineTimeScaleAccuracyTest {
  @ParameterizedTest
  @ValueSource(doubles = {0.01, 0.03, 0.1, 0.33, 0.5, 1.0, 1.7, 10.0})
  void scaledTimeDoesNotDriftFromTheRequestedSpeed(double scale) {
    Engine engine = new Engine(ApplicationConfig.builder().build());
    long[] sceneTime = {0};
    engine.scenes().push(delta -> sceneTime[0] += delta);
    engine.setTimeScale(scale);
    engine.start();

    for (int i = 0; i < 1000; i++) engine.update(16);

    assertEquals(16_000 * scale, sceneTime[0], 1.0);
  }
}
