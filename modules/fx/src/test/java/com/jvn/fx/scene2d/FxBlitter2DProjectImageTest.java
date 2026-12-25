package com.jvn.fx.scene2d;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class FxBlitter2DProjectImageTest {
  private static final String IMAGE = "project-image-test/red.png";

  @TempDir Path project;

  @Test void projectImagesDrawDirectlyAndThroughNestedRenderTargets() throws Exception {
    File file = project.resolve(IMAGE).toFile();
    file.getParentFile().mkdirs();
    BufferedImage red = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) red.setRGB(x, y, 0xFFFF0000);
    ImageIO.write(red, "png", file);

    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(60, 20);
      FxBlitter2D blitter = new FxBlitter2D(canvas.getGraphicsContext2D());
      blitter.setProjectRoot(project.toFile());
      blitter.drawImage(IMAGE, 0, 0, 20, 20);

      var outer = blitter.createRenderTarget(20, 20, 1);
      var inner = outer.getBlitter().createRenderTarget(20, 20, 1);
      inner.getBlitter().drawImage(IMAGE, 0, 0, 20, 20);
      outer.getBlitter().drawRenderTarget(inner, 0, 0, 20, 20);
      blitter.drawRenderTarget(outer, 20, 0, 20, 20);

      var pixels = canvas.snapshot(new SnapshotParameters(), null).getPixelReader();
      assertEquals(Color.RED, pixels.getColor(10, 10));
      assertEquals(Color.RED, pixels.getColor(30, 10));
      assertEquals(Color.WHITE, pixels.getColor(50, 10));
    });
  }
}
