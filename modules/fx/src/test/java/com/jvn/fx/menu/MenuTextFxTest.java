package com.jvn.fx.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.ui.FxTextMetrics;
import java.util.List;
import javafx.scene.canvas.Canvas;
import javafx.scene.text.Font;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class MenuTextFxTest {
  private static final String SMILE = "\uD83D\uDE00";

  @Test
  void shortenedTextNeverEndsWithHalfAnEmoji() throws Exception {
    FxToolkit.runFx(() -> {
      MenuRenderer renderer = new MenuRenderer(new Canvas().getGraphicsContext2D());
      Font font = Font.font("SansSerif", 20);
      String text = SMILE.repeat(20);
      for (int width = 20; width < 300; width++) {
        String shortened = renderer.truncateToWidth(text, width, font);
        assertTrue(shortened.matches("(" + SMILE + ")*\\.\\.\\."), width + ": " + shortened);
      }
      assertEquals(text, renderer.truncateToWidth(text, 10_000, font));
      return null;
    });
  }

  @Test
  void aLongWordIsSplitBetweenWholeCharacters() throws Exception {
    FxToolkit.runFx(() -> {
      MenuRenderer renderer = new MenuRenderer(new Canvas().getGraphicsContext2D());
      Font font = Font.font("SansSerif", 20);
      double two = new FxTextMetrics().width(SMILE + SMILE, font) + 0.5;

      assertEquals(List.of(SMILE + SMILE, SMILE + SMILE, SMILE), renderer.breakLongWord(SMILE.repeat(5), two, font));
      assertEquals(List.of(SMILE, SMILE), renderer.breakLongWord(SMILE + SMILE, 1, font));
      assertEquals(List.of("a", "b"), renderer.breakLongWord("ab", 1, font));
      return null;
    });
  }
}
