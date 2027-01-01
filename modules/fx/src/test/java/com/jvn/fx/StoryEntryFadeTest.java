package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class StoryEntryFadeTest {
  @Test void storyOpensOnceAtFullCoverageThenInputIsRestored() throws Exception {
    var finished = new CountDownLatch(1);
    List<Double> entries = new ArrayList<>();
    var fade = FxToolkit.runFx(() -> {
      var layer = new StoryEntryFade();
      layer.visibleProperty().addListener((o, previous, visible) -> {
        if (!visible) finished.countDown();
      });
      layer.start(160, Color.WHITE, () -> entries.add(layer.getOpacity()));
      layer.start(160, Color.WHITE, () -> entries.add(-1.0));
      assertTrue(layer.isVisible());
      assertTrue(entries.isEmpty());
      return layer;
    });
    assertTrue(finished.await(5, TimeUnit.SECONDS));
    FxToolkit.runFx(() -> {
      assertFalse(fade.isVisible());
      assertEquals(List.of(1.0), entries);
    });
  }

  @Test void otherThemesAndDisabledMotionStartImmediately() throws Exception {
    FxToolkit.runFx(() -> {
      var theme = MenuTheme.defaults();
      assertEquals(0, theme.getStoryEntryFadeMs());
      var properties = new Properties();
      properties.setProperty("storyEntryFadeMs", "1100");
      properties.setProperty("menuMotion", "false");
      theme.apply(properties);
      var layer = new StoryEntryFade();
      List<String> entries = new ArrayList<>();
      layer.start(theme.getStoryEntryFadeMs(), Color.WHITE, () -> entries.add("story"));
      assertFalse(layer.isVisible());
      assertEquals(List.of("story"), entries);
    });
  }
}
