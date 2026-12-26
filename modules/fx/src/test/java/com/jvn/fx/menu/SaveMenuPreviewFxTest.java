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
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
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
      Image first = previews.load(file, 160, 90, false);
      assertSame(first, previews.load(file, 160, 90, false));
      assertSame(first, previews.load(file, 160, 90, false));
      assertEquals(RED, first.getPixelReader().getArgb(5, 5));

      picture("slot", BLUE, 5_000);
      Image changed = previews.load(file, 160, 90, false);
      assertEquals(BLUE, changed.getPixelReader().getArgb(5, 5));
      assertSame(changed, previews.load(file, 160, 90, false));

      previews.clear();
      assertNotSame(changed, previews.load(file, 160, 90, false));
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
      Image damaged = previews.load(file, 160, 90, false);
      assertTrue(damaged.isError());
      assertSame(damaged, previews.load(file, 160, 90, false));

      picture("slot", BLUE, 5_000);
      assertEquals(BLUE, previews.load(file, 160, 90, false).getPixelReader().getArgb(5, 5));
      return null;
    });
  }

  @Test
  void picturesAreKeptOnlyAsLargeAsTheyAreDrawn() throws Exception {
    File file = picture("slot", RED, 1_000, 1600, 900);
    FxToolkit.runFx(() -> {
      SavePreviewImages previews = new SavePreviewImages();
      Image small = previews.load(file, 160, 90, false);
      assertTrue(small.getWidth() >= 320 && small.getWidth() < 640, "width " + small.getWidth());
      assertEquals(16.0 / 9, small.getWidth() / small.getHeight(), 0.02);
      assertSame(small, previews.load(file, 100, 60, true));

      // To cover a tall area, the picture must be as high as the area.
      Image covering = previews.load(file, 90, 200, true);
      assertTrue(covering.getHeight() >= 400, "height " + covering.getHeight());
      Image large = previews.load(file, 1200, 700, false);
      assertEquals(1600, large.getWidth());
      assertSame(large, previews.load(file, 4000, 4000, true));
      assertSame(large, previews.load(file, 160, 90, false));
      return null;
    });
  }

  @Test
  void reducedPicturesAverageTheirPixels() throws Exception {
    FxToolkit.runFx(() -> {
      WritableImage full = new WritableImage(5, 2);
      PixelWriter pixels = full.getPixelWriter();
      for (int y = 0; y < 2; y++) {
        pixels.setArgb(0, y, 0xff000000);
        pixels.setArgb(1, y, 0xffffffff);
        pixels.setArgb(2, y, RED);
        pixels.setArgb(3, y, 0x00000000);
        pixels.setArgb(4, y, BLUE);
      }

      Image reduced = SavePreviewImages.reduced(full, 2);

      assertEquals(3, reduced.getWidth());
      assertEquals(1, reduced.getHeight());
      assertEquals(0xff808080, reduced.getPixelReader().getArgb(0, 0));
      // Half transparent, but as red as before.
      assertEquals(0x80ff0000, reduced.getPixelReader().getArgb(1, 0));
      assertEquals(BLUE, reduced.getPixelReader().getArgb(2, 0));
      return null;
    });
  }

  @Test
  void resizingTheWindowRarelyReadsAPictureAgain() throws Exception {
    File file = picture("slot", RED, 1_000, 1600, 900);
    FxToolkit.runFx(() -> {
      SavePreviewImages previews = new SavePreviewImages();
      for (int width = 100; width <= 800; width++) previews.load(file, width, width * 9 / 16.0, false);
      assertTrue(previews.readCount() <= 7, "read " + previews.readCount() + " times");
      return null;
    });
  }

  @Test
  void aLongListOfLargePicturesIsReadOnlyOnce() throws Exception {
    File first = picture("slot0", RED, 1_000, 3840, 2160);
    for (int i = 1; i < 24; i++) Files.copy(first.toPath(), saves.resolve("slot" + i + ".png"));
    FxToolkit.runFx(() -> {
      SavePreviewImages previews = new SavePreviewImages();
      for (int frame = 0; frame < 30; frame++) {
        for (int i = 0; i < 24; i++) previews.load(saves.resolve("slot" + i + ".png").toFile(), 160, 90, true);
        previews.load(first, 576, 540, false);
      }
      // The selected picture is also shown large.
      assertEquals(25, previews.readCount());
      assertTrue(previews.keptBytes() < SavePreviewImages.BUDGET_BYTES / 4, previews.keptBytes() + " bytes");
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
    return picture(name, argb, lastModified, 160, 90);
  }

  private File picture(String name, int argb, long lastModified, int width, int height) throws Exception {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    Graphics2D graphics = image.createGraphics();
    graphics.setColor(new java.awt.Color(argb, true));
    graphics.fillRect(0, 0, width, height);
    graphics.dispose();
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
