package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.concurrent.CompletableFuture;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(FxToolkitExtension.class)
class RuntimeAttributionOverlayFxTest {
  private static ImageView logo(RuntimeAttributionOverlay overlay) {
    return (ImageView) overlay.lookup(".image-view");
  }

  @Test
  void hiddenCreditLeavesSettingsNavigationAndFullCanvasAvailable() throws Exception {
    FxToolkit.runFx(() -> {
      int[] actions = {0, 0};
      var overlay = new RuntimeAttributionOverlay(() -> actions[0]++, () -> actions[1]++, null);
      var shortcut = (javafx.scene.control.Button) overlay.lookup("#jvn-runtime-settings");
      overlay.showSettingsCredit(true, true);
      assertFalse(overlay.lookup("#jvn-settings-credit").isVisible());
      assertEquals(0, overlay.reservedHeightProperty().get());
      assertTrue(shortcut.isVisible());
      assertEquals("Back", shortcut.getText());
      shortcut.fire();
      assertEquals(1, actions[1]);
      overlay.showSettingsCredit(false);
      shortcut.fire();
      assertEquals(1, actions[0]);
    });
  }

  @Test
  void theOverlayDoesNotWaitForItsLogo() throws Exception {
    var pending = new CompletableFuture<Image>();
    var overlay = FxToolkit.runFx(() -> {
      var created = new RuntimeAttributionOverlay(() -> {}, () -> {}, pending);
      created.showSettingsCredit(false);
      assertNull(logo(created).getImage());
      return created;
    });
    Image image = new WritableImage(4, 2);
    pending.complete(image);
    FxToolkit.runFx(() -> assertSame(image, logo(overlay).getImage()));
  }

  @Test
  void theCreditIsNeverShownWithoutItsLogo() throws Exception {
    var pending = new CompletableFuture<Image>();
    Image image = new WritableImage(4, 2);
    var overlay = FxToolkit.runFx(() -> {
      var created = new RuntimeAttributionOverlay(() -> {}, () -> {}, pending);
      created.showSettingsCredit(true);
      assertFalse(created.lookup("#jvn-settings-credit").isVisible());
      assertEquals(0, created.reservedHeightProperty().get());
      return created;
    });
    pending.complete(image);
    FxToolkit.runFx(() -> {
      assertSame(image, logo(overlay).getImage());
      assertTrue(overlay.lookup("#jvn-settings-credit").isVisible());
      assertEquals(RuntimeAttributionOverlay.FOOTER_HEIGHT, overlay.reservedHeightProperty().get());
    });
  }
}
