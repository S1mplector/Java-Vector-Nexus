package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.scene2d.Scene2DBase;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.vn.VnRenderer;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.canvas.Canvas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class FxLauncherSceneFxTest {
  private final FxLauncher launcher = new FxLauncher();

  @AfterEach
  void forgetEngine() {
    FxLauncher.engine = null;
  }

  @Test
  void theMouseFollowsTheScalingOf2dScenes() {
    FxLauncher.engine = new Engine(ApplicationConfig.builder().width(800).height(600).build());
    // Twice the size, with a 200 pixel bar on each side.
    launcher.canvas = new Canvas(2000, 1200);
    Scene2DBase scene = new Scene2DBase() {};

    assertEquals(0, launcher.toSceneX(200, scene), 1e-6);
    assertEquals(400, launcher.toSceneX(1000, scene), 1e-6);
    assertEquals(300, launcher.toSceneY(600, scene), 1e-6);
  }

  @Test
  void saveThumbnailsGoToTheFolderOfTheSaves(@TempDir Path saves) throws Exception {
    VnScene story = new VnScene(new VnScenarioBuilder("story").dialogue("N", "Hello").end().build());
    FxToolkit.runFx(() -> {
      launcher.canvas = new Canvas(64, 36);
      launcher.vnRenderer = new VnRenderer(launcher.canvas.getGraphicsContext2D());
      launcher.writeSaveThumbnail(story, saves.resolve("game").toString(), "slot_1");
    });

    assertTrue(Files.size(saves.resolve("game").resolve("slot_1.png")) > 0);
  }
}
