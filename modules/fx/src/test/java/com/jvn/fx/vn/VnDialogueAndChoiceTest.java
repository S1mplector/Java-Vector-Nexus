package com.jvn.fx.vn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.accessibility.AccessibilityThemeLoader;
import com.jvn.core.vn.Choice;
import com.jvn.core.vn.DialogueLine;
import com.jvn.core.vn.DialoguePresentationMode;
import com.jvn.core.vn.VnScenario;
import com.jvn.core.vn.VnScenarioBuilder;
import com.jvn.core.vn.VnState;
import com.jvn.core.vn.ui.VnUiActionButtonSpec;
import com.jvn.core.vn.ui.VnUiLayoutLoader;
import com.jvn.core.vn.ui.VnUiLayoutSpec;
import com.jvn.core.vn.ui.VnUiStyleSpec;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.ui.FxTextMetrics;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.UnaryOperator;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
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

  /** Colour of the first choice's border and background, drawn with the given style lines. */
  private static List<Color> firstChoice(int focused, int hovered, String theme, String... style) throws Exception {
    Properties properties = new Properties();
    for (String line : style) properties.setProperty(line.split("=")[0], line.split("=")[1]);
    List<Color> colors = new ArrayList<>();
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(640, 360);
      GraphicsContext gc = canvas.getGraphicsContext2D();
      FxTextMetrics metrics = new FxTextMetrics();
      VnChoiceRenderer menu = new VnChoiceRenderer(
          gc, metrics, new VnStyledText(gc, metrics), UnaryOperator.identity());
      menu.setStyle(VnUiLayoutSpec.defaults(), new VnUiAppearance(
          VnUiLayoutLoader.parseStyle(properties, VnUiStyleSpec.defaults()), MenuTheme.defaults(),
          AccessibilityThemeLoader.load(theme), 1.0, null, path -> null));
      double[] box = new double[4];
      menu.setRenderedBoundsListener((id, x, y, w, h, ox, oy, sw, sh) -> {
        box[0] = x; box[1] = y; box[2] = w; box[3] = h;
      });
      VnState state = new VnState();
      state.setFocusedChoiceIndex(focused);
      menu.render(List.of(Choice.builder().text(".").build(), Choice.builder().text(".").build()),
          state, 640, 360, hovered);
      var pixels = canvas.snapshot(null, null).getPixelReader();
      colors.add(pixels.getColor((int) (box[0] + box[2] / 2), (int) box[1]));
      colors.add(pixels.getColor((int) (box[0] + box[2] - 20), (int) (box[1] + box[3] / 2)));
    });
    return colors;
  }

  private static final String[] STATES = {
      "choiceBackgroundColor=#101010", "choiceHoverColor=#00AA00", "choiceSelectedColor=#AA0000",
      "choiceBorderColor=#202020", "choiceHoverBorderColor=#00FF00", "choiceSelectedBorderColor=#FF0000",
      "choiceBorderWidth=6"};

  @Test
  void keyboardSelectionUsesTheSelectedColorsAndMouseUsesHover() throws Exception {
    List<Color> normal = List.of(Color.web("#202020"), Color.web("#101010"));
    List<Color> hover = List.of(Color.web("#00FF00"), Color.web("#00AA00"));
    List<Color> selected = List.of(Color.web("#FF0000"), Color.web("#AA0000"));

    assertEquals(normal, firstChoice(-1, -1, "none", STATES));
    assertEquals(hover, firstChoice(-1, 0, "none", STATES));
    assertEquals(selected, firstChoice(0, -1, "none", STATES));
    assertEquals(selected, firstChoice(0, 1, "none", STATES));
    assertEquals(normal, firstChoice(1, 0, "none", STATES));
  }

  @Test
  void keyboardSelectionFollowsHoverWhenNoSelectedColorIsSet() throws Exception {
    String[] hoverOnly = {"choiceHoverColor=#00AA00", "choiceHoverBorderColor=#00FF00", "choiceBorderWidth=6"};

    assertEquals(firstChoice(-1, 0, "none", hoverOnly), firstChoice(0, -1, "none", hoverOnly));
    assertEquals(firstChoice(-1, 0, "none"), firstChoice(0, -1, "none"));
  }

  @Test
  void accessibilityThemesMakeKeyboardSelectionVisible() throws Exception {
    for (String theme : List.of("highcontrast", "opendyslexic")) {
      Color normal = firstChoice(-1, -1, theme, STATES).get(0);
      Color selected = firstChoice(0, -1, theme, STATES).get(0);
      assertTrue(Math.abs(normal.getBlue() - selected.getBlue()) + Math.abs(normal.getRed() - selected.getRed()) > 0.3,
          theme + ": " + normal + " and " + selected);
    }
  }

  @Test
  void selectedImageIsUsedForKeyboardSelection() {
    var properties = new Properties();
    properties.setProperty("choiceButtonHoverAsset", "hover.png");
    properties.setProperty("choiceButtonSelectedAsset", "selected.png");
    var images = new java.util.HashMap<String, Image>();
    VnUiAppearance ui = new VnUiAppearance(VnUiLayoutLoader.parseStyle(properties, VnUiStyleSpec.defaults()),
        MenuTheme.defaults(), AccessibilityThemeLoader.load("none"), 1.0, null,
        path -> path == null ? null : images.computeIfAbsent(path, ignored -> new WritableImage(1, 1)));

    assertSame(images.get("hover.png"), ui.choiceButtonHoverImage);
    assertSame(images.get("selected.png"), ui.choiceButtonSelectedImage);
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

  @Test
  void choicesThatCannotBePickedUseTheDisabledStyle() throws Exception {
    VnState state = new VnState();
    state.setVariable("a", 6);
    Choice plain = Choice.builder().text("Go").build();
    java.util.function.Function<String, Choice> when = condition -> Choice.builder().text("Go").condition(condition).build();

    assertTrue(state.isChoiceAvailable(plain));
    assertFalse(state.isChoiceAvailable(when.apply("has_map")));
    assertFalse(state.isChoiceAvailable(when.apply("a > 5 and b")));
    assertFalse(state.isChoiceAvailable(when.apply("a >")));
    assertTrue(state.isChoiceAvailable(when.apply("a > 5 and not b")));

    FxToolkit.runFx(() -> {
      assertFalse(sameChoicePixel(state, plain, when.apply("has_map")));
      assertTrue(sameChoicePixel(state, plain, when.apply("a > 5")));
    });
  }

  private static boolean sameChoicePixel(VnState state, Choice first, Choice second) {
    return choicePixel(state, first).equals(choicePixel(state, second));
  }

  private static Color choicePixel(VnState state, Choice choice) {
    Canvas canvas = new Canvas(320, 180);
    GraphicsContext gc = canvas.getGraphicsContext2D();
    FxTextMetrics metrics = new FxTextMetrics();
    VnChoiceRenderer menu = new VnChoiceRenderer(gc, metrics, new VnStyledText(gc, metrics), UnaryOperator.identity());
    menu.setStyle(VnUiLayoutSpec.defaults(), appearance("highcontrast", 1.0));
    double[] box = new double[4];
    menu.setRenderedBoundsListener((id, x, y, w, h, ox, oy, sw, sh) -> {
      box[0] = x; box[1] = y; box[2] = w; box[3] = h;
    });
    menu.render(List.of(choice), state, 320, 180, -1);
    return canvas.snapshot(null, null).getPixelReader()
        .getColor((int) (box[0] + box[2] - 10), (int) (box[1] + box[3] / 2));
  }

  private static VnDialogueRenderer dialogueRenderer(GraphicsContext gc) {
    FxTextMetrics metrics = new FxTextMetrics();
    VnDialogueRenderer dialogue = new VnDialogueRenderer(
        gc, metrics, new VnStyledText(gc, metrics), path -> null, UnaryOperator.identity());
    dialogue.setStyle(VnUiLayoutSpec.defaults(), appearance("none", 1.0));
    return dialogue;
  }

  @Test
  void hiddenDialogueButtonsCannotBeClicked() throws Exception {
    FxToolkit.runFx(() -> {
      VnDialogueRenderer dialogue = dialogueRenderer(new Canvas(320, 180).getGraphicsContext2D());
      dialogue.setButtons(List.of(new VnUiActionButtonSpec(
          "save", "Save", "quick_save", null, true, null, null, null, null, 0, 0, 1, 1, "viewport")));
      VnScenario scenario = new VnScenarioBuilder("buttons").dialogue("Ada", "Hello").build();
      VnState state = new VnState();
      state.setScenario(scenario);
      assertEquals(0, dialogue.hoveredButtonIndex(state, 320, 180, 160, 90));

      state.setVariable("ui.textBoxButtons", "off");
      assertEquals(-1, dialogue.hoveredButtonIndex(state, 320, 180, 160, 90));
    });
  }

  @Test
  void nvlDropsOldLinesThatWouldPushTheCurrentOneOutOfThePanel() throws Exception {
    FxToolkit.runFx(() -> {
      Canvas canvas = new Canvas(640, 360);
      VnDialogueRenderer dialogue = dialogueRenderer(canvas.getGraphicsContext2D());
      VnState state = new VnState();
      state.setDialoguePresentationMode(DialoguePresentationMode.NVL);
      state.setVariable("ui.dialogueFadeMs", 0);
      for (int i = 0; i < 5; i++) state.getHistory().addEntry("Ada", "A long line of the conversation. ".repeat(5));
      DialogueLine line = DialogueLine.builder().speakerName("Ada").text("{color=#00FF00}HHHHHH{/color}").build();
      state.getHistory().addEntry("Ada", line.getText());
      state.setTextRevealProgress(6);
      dialogue.beginFrame(state, line, false, 0, 1, 1);
      dialogue.render(line, state, null, 640, 360, -1);

      var pixels = canvas.snapshot(null, null).getPixelReader();
      boolean visible = false;
      for (int y = 0; y < 360; y++) {
        for (int x = 0; x < 640; x++) {
          Color color = pixels.getColor(x, y);
          visible |= color.getGreen() > 0.8 && color.getRed() < 0.3 && color.getBlue() < 0.3;
        }
      }
      assertTrue(visible, "the current line is not on screen");
    });
  }
}
