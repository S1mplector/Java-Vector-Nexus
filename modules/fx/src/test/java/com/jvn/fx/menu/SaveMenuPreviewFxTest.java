package com.jvn.fx.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.menu.LoadMenuScene;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class SaveMenuPreviewFxTest {
  private static final int RED = 0xffff0000;
  private static final int BLUE = 0xff0000ff;

  @TempDir
  Path saves;

  @Test
  void aPictureIsReadAgainOnlyAfterItsFileChanged() throws Exception {
    File file = picture("slot", RED, 1_000);
    FxToolkit.runFx(() -> {
      SavePreviewImages previews = new SavePreviewImages();
      Image first = previews.load(file);
      assertSame(first, previews.load(file));
      assertSame(first, previews.loadSelected(file));
      assertEquals(RED, first.getPixelReader().getArgb(5, 5));

      picture("slot", BLUE, 5_000);
      Image changed = previews.loadSelected(file);
      assertEquals(BLUE, changed.getPixelReader().getArgb(5, 5));
      assertSame(changed, previews.load(file));

      previews.clear();
      assertNotSame(changed, previews.loadSelected(file));
      return null;
    });
  }

  @Test
  void aDamagedPictureIsReportedAndReadAgainOnceItIsRepaired() throws Exception {
    File file = saves.resolve("slot.png").toFile();
    Files.writeString(file.toPath(), "not a picture");
    assertTrue(file.setLastModified(1_000));
    FxToolkit.runFx(() -> {
      SavePreviewImages previews = new SavePreviewImages();
      Image damaged = previews.load(file);
      assertTrue(damaged.isError());
      assertSame(damaged, previews.load(file));

      picture("slot", BLUE, 5_000);
      assertEquals(BLUE, previews.load(file).getPixelReader().getArgb(5, 5));
      return null;
    });
  }

  @Test
  void theLoadMenuShowsTheNewPictureOfAnOverwrittenSave() throws Exception {
    VnSaveManager manager = new VnSaveManager(saves.toString());
    VnState state = new VnScene(new VnScenarioBuilder("story").dialogue("Ada", "Hello").build()).getState();
    state.setSourceScriptName("story.vns");
    manager.save(state, "slot");
    picture("slot", RED, 1_000);
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(640, 360);
      MenuRenderer renderer = new MenuRenderer(canvas.getGraphicsContext2D());
      LoadMenuScene menu = new LoadMenuScene(null, manager, "story.vns", null, null);
      assertEquals(1, menu.getSaves().size());

      renderer.renderLoadMenu(menu, 640, 360);
      int red = count(canvas, RED);
      assertTrue(red > 1_000, "red pixels: " + red);

      picture("slot", BLUE, 5_000);
      renderer.renderLoadMenu(menu, 640, 360);
      assertEquals(0, count(canvas, RED));
      assertEquals(red, count(canvas, BLUE));
      return null;
    });
  }

  private File picture(String name, int argb, long lastModified) throws Exception {
    BufferedImage image = new BufferedImage(160, 90, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < 90; y++) {
      for (int x = 0; x < 160; x++) image.setRGB(x, y, argb);
    }
    File file = saves.resolve(name + ".png").toFile();
    ImageIO.write(image, "png", file);
    assertTrue(file.setLastModified(lastModified));
    return file;
  }

  private static int count(Canvas canvas, int argb) {
    PixelReader pixels = canvas.snapshot(null, null).getPixelReader();
    int found = 0;
    for (int y = 0; y < 360; y++) {
      for (int x = 0; x < 640; x++) if (pixels.getArgb(x, y) == argb) found++;
    }
    return found;
  }
}
