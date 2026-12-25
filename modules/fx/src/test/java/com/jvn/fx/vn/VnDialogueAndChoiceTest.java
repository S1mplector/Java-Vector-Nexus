package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.accessibility.AccessibilityThemeLoader;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.ui.FxTextMetrics;
import java.util.List;
import java.util.function.UnaryOperator;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class VnDialogueAndChoiceTest {
  private static VnUiAppearance appearance(String theme, double fontScale) {
    return new VnUiAppearance(VnUiStyleSpec.defaults(), MenuTheme.defaults(),
        AccessibilityThemeLoader.load(theme), fontScale, null, path -> null);
  }

  @Test
  void accessibilitySettingsOverrideTheProjectStyle() {
    VnUiAppearance normal = appearance("none", 1.0);
    VnUiAppearance adjusted = appearance("highcontrast", 1.5);

    assertEquals(Color.web("#FFFFFF"), adjusted.dialogueTextFillColor);
    assertEquals(Color.web("#000000"), adjusted.choiceBgColor);
    assertFalse(adjusted.glass);
    assertEquals(normal.dialogueFont.getSize() * 1.5, adjusted.dialogueFont.getSize(), 1e-9);
  }

  @Test
  void lastLineStaysAvailableWhileDialogueFadesOut() throws Exception {
    FxToolkit.runFx(() -> {
      GraphicsContext gc = new Canvas(320, 180).getGraphicsContext2D();
      FxTextMetrics metrics = new FxTextMetrics();
      VnDialogueRenderer dialogue = new VnDialogueRenderer(
          gc, metrics, new VnStyledText(gc, metrics), path -> null, UnaryOperator.identity());
      DialogueLine line = DialogueLine.builder().speakerName("Ada").text("Hello").build();
      VnState state = new VnState();

      state.setVariable("ui.dialogueFadeMs", 0);
      dialogue.beginFrame(state, line, false, 0, 1, 1);
      assertSame(line, dialogue.fadingLine());

      state.setVariable("ui.dialogueFadeMs", 10_000);
      dialogue.beginFrame(state, null, false, 0, 1, 1);
      assertSame(line, dialogue.fadingLine());

      state.setVariable("ui.dialogueFadeMs", 0);
      dialogue.beginFrame(state, null, false, 0, 1, 1);
      assertNull(dialogue.fadingLine());
    });
  }

  @Test
  void choicesReportTheOneUnderTheMouse() throws Exception {
    FxToolkit.runFx(() -> {
      GraphicsContext gc = new Canvas(640, 360).getGraphicsContext2D();
      FxTextMetrics metrics = new FxTextMetrics();
      VnChoiceRenderer menu = new VnChoiceRenderer(
          gc, metrics, new VnStyledText(gc, metrics), UnaryOperator.identity());
      menu.setStyle(VnUiLayoutSpec.defaults(), appearance("none", 1.0));
      double[] box = new double[4];
      menu.setRenderedBoundsListener((id, x, y, w, h, ox, oy, sw, sh) -> {
        box[0] = x; box[1] = y; box[2] = w; box[3] = h;
      });
      List<Choice> choices = List.of(
          Choice.builder().text("Stay").build(), Choice.builder().text("Go").build());

      menu.render(choices, new VnState(), 640, 360, -1);

      assertTrue(box[2] > 0);
      assertEquals(0, menu.hoveredIndex(choices, 640, 360, box[0] + box[2] / 2, box[1] + box[3] / 2));
      assertEquals(-1, menu.hoveredIndex(choices, 640, 360, box[0] + box[2] / 2, box[1] - 5));
    });
  }
}
