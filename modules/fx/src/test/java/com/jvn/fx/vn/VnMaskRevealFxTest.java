package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class VnMaskRevealFxTest {
  @Test
  void colorsAreScaledExactlyAsJavaFxDoesIt() throws Exception {
    FxToolkit.runFx(() -> {
      int[] straight = new int[256 * 256];
      int[] scaled = new int[straight.length];
      for (int alpha = 0; alpha < 256; alpha++) {
        for (int value = 0; value < 256; value++) {
          int color = value << 16 | (255 - value) << 8 | (value * 7 & 0xff);
          straight[alpha * 256 + value] = alpha << 24 | color;
          scaled[alpha * 256 + value] = VnMaskReveal.premultiplied(0xff000000 | color, alpha);
        }
      }
      WritableImage image = new WritableImage(256, 256);
      image.getPixelWriter().setPixels(0, 0, 256, 256, PixelFormat.getIntArgbInstance(), straight, 0, 256);
      int[] expected = new int[straight.length];
      image.getPixelReader().getPixels(0, 0, 256, 256, PixelFormat.getIntArgbPreInstance(), expected, 0, 256);

      assertArrayEquals(expected, scaled);
      return null;
    });
  }

  @Test
  void whitePartsOfTheMaskAppearFirst() throws Exception {
    FxToolkit.runFx(() -> {
      VnMaskReveal reveal = new VnMaskReveal(image(0xff102030, 0xff102030), image(0xffffffff, 0xff000000));

      assertPixels(reveal.frame(0), 0, 0);
      assertPixels(reveal.frame(0.5), 0xff102030, 0);
      assertPixels(reveal.frame(1), 0xff102030, 0xff102030);
      return null;
    });
  }

  private static void assertPixels(Image image, int left, int right) {
    assertEquals(left, image.getPixelReader().getArgb(0, 0));
    assertEquals(right, image.getPixelReader().getArgb(1, 0));
  }

  private static Image image(int left, int right) {
    WritableImage image = new WritableImage(2, 1);
    image.getPixelWriter().setArgb(0, 0, left);
    image.getPixelWriter().setArgb(1, 0, right);
    return image;
  }
}
