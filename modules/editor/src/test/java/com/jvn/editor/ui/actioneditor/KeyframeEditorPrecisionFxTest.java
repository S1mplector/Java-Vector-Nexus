package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.animation.Easing;
import com.jvn.core.animation.EasingSpec;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.List;
import java.util.Locale;
import javafx.event.ActionEvent;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class KeyframeEditorPrecisionFxTest {
  private static final double TIME = 333.3333;
  private static final double VALUE = 0.33333;

  @Test
  void leavingAFieldUnchangedKeepsTheExactNumbers() throws Exception {
    FxToolkit.runFx(() -> {
      Keyframe keyframe = new Keyframe(TIME, VALUE);
      KeyframeEditor editor = show(keyframe);
      field(editor, "ms").fireEvent(new ActionEvent());
      field(editor, "value").fireEvent(new ActionEvent());
      assertEquals(TIME, keyframe.getTimeMs());
      assertEquals(VALUE, keyframe.getValue());
      return null;
    });
  }

  @Test
  void changingInterpolationKeepsTheExactNumbers() throws Exception {
    FxToolkit.runFx(() -> {
      Keyframe keyframe = new Keyframe(TIME, VALUE);
      KeyframeEditor editor = show(keyframe);
      interpolation(editor).setValue(Easing.Interpolation.HOLD);
      assertEquals(Easing.Interpolation.HOLD, keyframe.getInterpolation());
      assertEquals(TIME, keyframe.getTimeMs());
      assertEquals(VALUE, keyframe.getValue());
      return null;
    });
  }

  @Test
  void typingAValueChangesOnlyThatNumber() throws Exception {
    FxToolkit.runFx(() -> {
      Keyframe keyframe = new Keyframe(TIME, VALUE);
      KeyframeEditor editor = show(keyframe);
      TextField value = field(editor, "value");
      value.setText("0.98765");
      value.fireEvent(new ActionEvent());
      value.fireEvent(new ActionEvent());
      assertEquals(0.98765, keyframe.getValue());
      assertEquals(TIME, keyframe.getTimeMs());
      return null;
    });
  }

  @Test
  void fieldsWorkOnSystemsWithADecimalComma() throws Exception {
    Locale before = Locale.getDefault();
    Locale.setDefault(Locale.GERMANY);
    try {
      FxToolkit.runFx(() -> {
        Keyframe keyframe = new Keyframe(TIME, VALUE);
        KeyframeEditor editor = show(keyframe);
        TextField value = field(editor, "value");
        assertEquals("0.33", value.getText());
        value.setText("1,5");
        value.fireEvent(new ActionEvent());
        assertEquals(1.5, keyframe.getValue());
        assertEquals("1.50", value.getText());
        return null;
      });
    } finally {
      Locale.setDefault(before);
    }
  }

  @Test
  void editingTimeOrInterpolationKeepsACustomCurve() throws Exception {
    FxToolkit.runFx(() -> {
      for (EasingSpec curve : new EasingSpec[] {
          EasingSpec.cubicBezier(0.1, 0.2, 0.3, 0.9),
          EasingSpec.curve(0.2, 0.15, 0.45, 1.2, 0.7, 1.1),
          EasingSpec.spring(123, 12, 2, 1)}) {
        Keyframe keyframe = new Keyframe(0, 1, curve, Easing.Interpolation.TWEEN);
        KeyframeEditor editor = show(keyframe);
        TextField time = field(editor, "ms");
        time.setText("250");
        time.fireEvent(new ActionEvent());
        assertEquals(250, keyframe.getTimeMs());
        assertEquals(curve, keyframe.getEasingSpec());
        interpolation(editor).setValue(Easing.Interpolation.HOLD);
        assertEquals(curve, keyframe.getEasingSpec());
      }
      return null;
    });
  }

  @Test
  void offsetsAndInterpolationKeepEachKeyframesOwnEasing() throws Exception {
    FxToolkit.runFx(() -> {
      EasingSpec curve = EasingSpec.cubicBezier(0.1, 0.2, 0.3, 0.9);
      EasingSpec linear = EasingSpec.of(Easing.Type.LINEAR);
      Keyframe first = new Keyframe(0, 1, curve, Easing.Interpolation.HOLD);
      Keyframe second = new Keyframe(100, 2, linear, Easing.Interpolation.TWEEN);
      KeyframeEditor editor = new KeyframeEditor();
      layout(editor);
      editor.setSelection(List.of(first, second), PropertyType.ALPHA);
      editor.lookupAll(".button").stream()
          .filter(node -> node instanceof Button button && "Apply Offsets".equals(button.getText()))
          .map(Button.class::cast).findFirst().orElseThrow().fire();
      assertEquals(Easing.Interpolation.HOLD, first.getInterpolation());
      interpolation(editor).setValue(Easing.Interpolation.STEP);
      assertEquals(Easing.Interpolation.STEP, first.getInterpolation());
      assertEquals(curve, first.getEasingSpec());
      assertEquals(linear, second.getEasingSpec());
      return null;
    });
  }

  @Test
  void pickingAnEasingAppliesItToTheSelection() throws Exception {
    FxToolkit.runFx(() -> {
      Keyframe first = new Keyframe(TIME, VALUE);
      Keyframe second = new Keyframe(500, 2);
      KeyframeEditor editor = show(first);
      pickEasing(editor, Easing.Type.EASE_OUT_QUINT);
      assertEquals(Easing.Type.EASE_OUT_QUINT, first.getEasing());
      assertEquals(TIME, first.getTimeMs());
      editor.setSelection(List.of(first, second), PropertyType.ALPHA);
      pickEasing(editor, Easing.Type.EASE_IN_OUT_SINE);
      assertEquals(Easing.Type.EASE_IN_OUT_SINE, first.getEasing());
      assertEquals(Easing.Type.EASE_IN_OUT_SINE, second.getEasing());
      return null;
    });
  }

  private static void pickEasing(KeyframeEditor editor, Easing.Type type) {
    var box = (PuppeteerEasingComboBox) editor.lookupAll(".combo-box").stream()
        .filter(PuppeteerEasingComboBox.class::isInstance).findFirst().orElseThrow();
    box.setValue(box.getItems().stream()
        .filter(entry -> entry.spec().getType() == type).findFirst().orElseThrow());
  }

  @Test
  void leavingCurveFieldsUnchangedKeepsTheExactCurve() throws Exception {
    FxToolkit.runFx(() -> {
      double[] curve = {0.12345, 0.23456, 0.34567, 0.98765};
      Keyframe keyframe = new Keyframe(0, 1,
          EasingSpec.cubicBezier(curve[0], curve[1], curve[2], curve[3]), Easing.Interpolation.TWEEN);
      KeyframeEditor editor = show(keyframe);
      for (var node : editor.lookupAll(".text-field")) {
        // The spring fields are hidden while a Bezier curve is selected.
        if (node instanceof TextField field && !insideSpringEditor(field)) field.fireEvent(new ActionEvent());
      }
      assertArrayEquals(curve, keyframe.getEasingSpec().getParameters());
      return null;
    });
  }

  @Test
  void leavingSpringFieldsUnchangedKeepsTheExactSpring() throws Exception {
    FxToolkit.runFx(() -> {
      SpringParameterEditor editor = new SpringParameterEditor();
      EasingSpec spring = EasingSpec.spring(123.4567, 12.3456, 1.23456, 0.12345);
      layout(editor);
      editor.setSpec(spring);
      for (var node : editor.lookupAll(".text-field")) {
        if (node instanceof TextField field) field.fireEvent(new ActionEvent());
      }
      assertArrayEquals(spring.getParameters(), editor.resolveSpec().getParameters());
      return null;
    });
  }

  private static boolean insideSpringEditor(javafx.scene.Node node) {
    for (var parent = node.getParent(); parent != null; parent = parent.getParent()) {
      if (parent instanceof SpringParameterEditor) return true;
    }
    return false;
  }

  private static KeyframeEditor show(Keyframe keyframe) {
    KeyframeEditor editor = new KeyframeEditor();
    layout(editor);
    editor.setKeyframe(keyframe, PropertyType.ALPHA);
    return editor;
  }

  private static void layout(Parent root) {
    new Scene(root, 420, 900);
    root.applyCss();
    root.layout();
  }

  private static TextField field(KeyframeEditor editor, String prompt) {
    return editor.lookupAll(".text-field").stream()
        .filter(node -> node instanceof TextField field && prompt.equals(field.getPromptText()))
        .map(TextField.class::cast).findFirst().orElseThrow();
  }

  @SuppressWarnings("unchecked")
  private static ComboBox<Easing.Interpolation> interpolation(KeyframeEditor editor) {
    return editor.lookupAll(".combo-box").stream()
        .filter(node -> node instanceof ComboBox<?> box && box.getValue() instanceof Easing.Interpolation)
        .map(node -> (ComboBox<Easing.Interpolation>) node).findFirst().orElseThrow();
  }
}
