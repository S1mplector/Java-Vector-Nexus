package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.jvn.editor.ui.CompositionGuideOverlay.Guide;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.Map;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** How overlays follow the guide switches, which outlive them. Uses its own switches, not the saved ones. */
@ExtendWith(FxToolkitExtension.class)
class CompositionGuideOverlayFxTest {
  private final Map<Guide, BooleanProperty> guides = new EnumMap<>(Guide.class);

  CompositionGuideOverlayFxTest() {
    for (Guide guide : Guide.values()) guides.put(guide, new SimpleBooleanProperty(false));
  }

  @Test
  void aDiscardedOverlayCanBeCollected() throws Exception {
    var overlay = new WeakReference<>(FxToolkit.runFx(() -> new CompositionGuideOverlay(guides)));
    for (int i = 0; i < 50 && overlay.get() != null; i++) collectGarbage();
    assertNull(overlay.get(), "the guide switches still hold the overlay");
  }

  @Test
  void anOverlayInUseRedrawsWhenAGuideChangesEvenAfterGarbageCollection() throws Exception {
    var overlay = FxToolkit.runFx(() -> {
      var created = new CompositionGuideOverlay(guides);
      created.resize(100, 100);
      created.layout();
      return created;
    });
    Color empty = centerOf(overlay);
    var collectable = new WeakReference<>(new Object());
    for (int i = 0; i < 50 && collectable.get() != null; i++) collectGarbage();
    assertNull(collectable.get(), "no garbage collection happened");

    setCenterGuide(true);
    assertNotEquals(empty, centerOf(overlay));
    setCenterGuide(false);
    assertEquals(empty, centerOf(overlay));
  }

  private void setCenterGuide(boolean enabled) throws Exception {
    FxToolkit.runFx(() -> {
      guides.get(Guide.CENTER).set(enabled);
      return null;
    });
  }

  private static Color centerOf(CompositionGuideOverlay overlay) throws Exception {
    return FxToolkit.runFx(() -> overlay.snapshot(null, null).getPixelReader().getColor(50, 50));
  }

  private static void collectGarbage() throws Exception {
    System.gc();
    Thread.sleep(20);
    FxToolkit.runFx(() -> null);
  }
}
