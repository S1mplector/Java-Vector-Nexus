package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javafx.scene.image.Image;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class VnImagesFxTest {
  @TempDir
  Path project;

  @Test
  void aMissingPictureIsFoundOnceItWasAddedAndTheCacheCleared() throws Exception {
    FxToolkit.runFx(() -> {
      VnImages images = new VnImages();
      images.setProjectRoot(project.toFile());
      assertNull(images.loadSpriteLayer("late.png"));
      assertNull(images.load("late.png"));
      assertNull(images.loadBackground("late.png"));

      addPicture();
      images.clear();
      Image decoded = images.loadSpriteLayer("late.png");
      assertEquals(12, decoded.getWidth());
      assertSame(decoded, images.load("late.png"));
      assertSame(decoded, images.loadBackground("late.png"));
      images.imageCache.clear();
      assertSame(decoded, images.loadBackground("late.png"));
      return null;
    });
  }

  @Test
  void aMissingPictureIsFoundWithoutClearingTheCache() throws Exception {
    VnImages images = FxToolkit.runFx(() -> {
      VnImages created = new VnImages();
      created.setProjectRoot(project.toFile());
      assertNull(created.loadSpriteLayer("late.png"));
      return created;
    });
    addPicture();

    Image found = null;
    long deadline = System.nanoTime() + 10_000_000_000L;
    while (found == null && System.nanoTime() < deadline) {
      Thread.sleep(50);
      found = FxToolkit.runFx(() -> images.loadSpriteLayer("late.png"));
    }
    assertNotNull(found);
  }

  private void addPicture() throws Exception {
    ImageIO.write(new BufferedImage(12, 8, BufferedImage.TYPE_INT_ARGB), "png", project.resolve("late.png").toFile());
  }
}
