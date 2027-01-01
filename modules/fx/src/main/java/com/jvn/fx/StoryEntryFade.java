package com.jvn.fx;

import javafx.animation.FadeTransition;
import javafx.scene.layout.Background;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** Covers the title before starting the story, then reveals the first story frame. */
final class StoryEntryFade extends Region {
  private final FadeTransition fade = new FadeTransition();

  StoryEntryFade() {
    setVisible(false);
    // Keep the settings button under the fade even when the controls move to the front.
    setViewOrder(-1);
    setPickOnBounds(true);
    fade.setNode(this);
  }

  void start(int durationMs, Color color, Runnable enter) {
    if (isVisible()) return;
    if (durationMs <= 0) {
      enter.run();
      return;
    }
    setBackground(Background.fill(Color.color(color.getRed(), color.getGreen(), color.getBlue())));
    setOpacity(0);
    setVisible(true);
    fade.setDuration(Duration.millis(durationMs * .45));
    fade.setFromValue(0);
    fade.setToValue(1);
    fade.setOnFinished(event -> {
      try {
        enter.run();
      } finally {
        // Time spent loading the script must not consume the reveal.
        fade.setDuration(Duration.millis(durationMs * .55));
        fade.setFromValue(1);
        fade.setToValue(0);
        fade.setOnFinished(done -> reset());
        fade.playFromStart();
      }
    });
    fade.playFromStart();
  }

  void reset() {
    fade.stop();
    fade.setOnFinished(null);
    setVisible(false);
  }
}
