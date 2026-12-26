package com.jvn.fx.vn;

import com.jvn.core.vn.text.TextParser;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.ui.FxTextMetrics;
import javafx.scene.canvas.Canvas;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class DialogueWordWrapTest {
  @Test void wordsKeepTheirFinalLineDuringRevealEvenAcrossStyleSpans() throws Exception {
    FxToolkit.runFx(() -> {
      var styledText = new VnStyledText(new Canvas().getGraphicsContext2D(), new FxTextMetrics());
      var font = Font.font("Monospaced", 20);
      Text measure = new Text("12345678");
      measure.setFont(font);
      double width = measure.getLayoutBounds().getWidth() + 0.5;
      var spans = TextParser.parse("Find the {b}of{/b}fice.\nABCDEFGHIJK");
      var full = styledText.layout(spans, 100, width, font, Color.BLACK);
      assertEquals("Find the", text(full.get(0)));
      assertEquals("office.", text(full.get(1)));
      assertEquals("ABCDEFGH", text(full.get(2)));
      assertEquals("IJK", text(full.get(3)));
      var partial = styledText.layout(spans, 10, width, font, Color.BLACK);
      assertEquals("o", text(partial.get(1)));
    });
  }

  @Test void emojiAndRareKanjiAreWrappedRevealedAndAnimatedWhole() throws Exception {
    String smile = "\uD83D\uDE00";
    String kanji = "\uD842\uDFB7";
    String family = "\uD83D\uDC69\u200D\uD83D\uDC67";
    FxToolkit.runFx(() -> {
      var metrics = new FxTextMetrics();
      var styledText = new VnStyledText(new Canvas(200, 100).getGraphicsContext2D(), metrics);
      var font = Font.font("SansSerif", 20);

      // One character fits on each line.
      double width = metrics.width(smile, font) + 1;
      var narrow = styledText.layout(TextParser.parse(smile + smile + "\n" + kanji), 100, width, font, Color.BLACK);
      assertEquals(java.util.List.of(smile, smile, kanji), narrow.stream().map(DialogueWordWrapTest::text).toList());

      String raw = "a" + smile + "{wave}" + family + kanji + "{/wave}b";
      assertEquals(11, TextParser.plainLength(raw));
      var spans = TextParser.parse(raw);
      String[] visible = {"", "a", "a" + smile, "a" + smile, "a" + smile + family};
      for (int revealed = 0; revealed < visible.length; revealed++) {
        var lines = styledText.layout(spans, revealed, 1000, font, Color.BLACK);
        assertEquals(visible[revealed], lines.isEmpty() ? "" : text(lines.get(0)), "revealed " + revealed);
      }
      var full = styledText.layout(spans, 11, 1000, font, Color.BLACK);
      // An animated character is drawn on its own, so each must be a whole one.
      assertEquals(java.util.List.of("a", smile, family, kanji, "b"),
          full.get(0).glyphs().stream().map(VnStyledText.StyledGlyph::text).toList());
      assertEquals(java.util.List.of(0, 1, 3, 8, 10),
          full.get(0).glyphs().stream().map(VnStyledText.StyledGlyph::glyphIndex).toList());
      return null;
    });
  }

  @Test void bothKindsOfLineBreakEndALine() throws Exception {
    FxToolkit.runFx(() -> {
      var styledText = new VnStyledText(new Canvas().getGraphicsContext2D(), new FxTextMetrics());
      var lines = styledText.layout(TextParser.parse("one\r\ntwo\n\nfour"), 100, 1000, Font.font("SansSerif", 20), Color.BLACK);
      assertEquals(java.util.List.of("one", "two", "", "four"), lines.stream().map(DialogueWordWrapTest::text).toList());
      return null;
    });
  }

  private static String text(VnStyledText.StyledLine line) {
    StringBuilder value = new StringBuilder();
    line.glyphs().forEach(glyph -> value.append(glyph.text()));
    return value.toString();
  }
}
