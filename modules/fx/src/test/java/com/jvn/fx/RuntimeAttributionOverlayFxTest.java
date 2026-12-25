package com.jvn.fx;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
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
    FxToolkit.runFx(() -> {
      var overlay = new RuntimeAttributionOverlay(() -> {}, () -> {}, pending);
      pending.completeOnTimeout(image, 200, TimeUnit.MILLISECONDS);
      overlay.showSettingsCredit(true);
      assertSame(image, logo(overlay).getImage());
      assertTrue(overlay.lookup("#jvn-settings-credit").isVisible());
    });
  }
}
