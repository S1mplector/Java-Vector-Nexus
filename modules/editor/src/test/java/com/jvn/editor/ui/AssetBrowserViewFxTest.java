package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ListView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class AssetBrowserViewFxTest {
  // 1x1 transparent PNG, so JavaFX's Image decoder succeeds and releases its file handle.
  private static final byte[] ONE_PIXEL_PNG = Base64.getDecoder().decode(
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");

  @TempDir Path project;

  /**
   * Previews and thumbnails load on background threads, and Windows cannot delete a file while it is
   * being read. Waits for each image to be released; one that stays open still fails the cleanup.
   */
  @AfterEach
  void waitForImagesToBeReleased() throws Exception {
    List<Path> images;
    try (var files = Files.walk(project)) {
      images = files.filter(path -> path.toString().endsWith(".png")).toList();
    }
    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
    for (Path image : images) deleteWhenReleased(image, deadline);
  }

  private static void deleteWhenReleased(Path image, long deadline) throws IOException, InterruptedException {
    while (true) {
      try {
        Files.deleteIfExists(image);
        return;
      } catch (FileSystemException stillOpen) {
        if (System.nanoTime() > deadline) throw stillOpen;
        Thread.sleep(20);
      }
    }
  }

  @Test
  void selectingOnlyPreviewsAndUseAssetIsExplicit() throws Exception {
    Files.createDirectories(project.resolve("assets/characters"));
    Files.write(project.resolve("assets/characters/hero.png"), ONE_PIXEL_PNG);

    runFx(() -> {
      AssetBrowserView v = new AssetBrowserView();
      AtomicInteger uses = new AtomicInteger();
      v.setOnAssetSelected(path -> uses.incrementAndGet());
      v.setProjectRoot(project.toFile());
      new Scene(v, 800, 600).getStylesheets().add(AssetBrowserViewFxTest.class.getResource("/com/jvn/editor/editor.css").toExternalForm());
      v.applyCss();
      v.layout();

      @SuppressWarnings("unchecked")
      ListView<Object> assets = (ListView<Object>) v.lookup("#asset-browser-list-view");
      assets.getSelectionModel().select(0);
      assertEquals(0, uses.get(), "browsing must not insert an asset path");

      Button use = v.lookupAll(".button").stream()
          .filter(Button.class::isInstance)
          .map(Button.class::cast)
          .filter(button -> "Use Asset".equals(button.getText()))
          .findFirst()
          .orElseThrow();
      assertFalse(use.isDisabled());
      use.fire();
      assertEquals(1, uses.get());
      return null;
    });
  }

  @Test
  void autoLabelDashboardHeadlesslyInventoriesProjectAssets() throws Exception {
    Files.createDirectories(project.resolve("assets/backgrounds"));
    Files.write(project.resolve("assets/backgrounds/school.png"), ONE_PIXEL_PNG);

    AssetBrowserView view = runFx(() -> {
      AssetBrowserView created = new AssetBrowserView();
      created.setProjectRoot(project.toFile());
      created.showAutoLabelDashboard();
      new Scene(created, 1100, 800).getStylesheets().add(AssetBrowserViewFxTest.class.getResource("/com/jvn/editor/editor.css").toExternalForm());
      created.applyCss();
      created.layout();
      return created;
    });

    for (int i = 0; i < 80; i++) {
      int count = runFx(() -> {
        ListView<?> table = (ListView<?>) view.lookup("#asset-auto-label-table");
        assertNotNull(table, "Auto-label dashboard table should be attached to the scene");
        return table.getItems().size();
      });
      if (count == 1) return;
      Thread.sleep(50);
    }
    assertEquals(1, runFx(() ->
        ((ListView<?>) view.lookup("#asset-auto-label-table")).getItems().size()));
  }

  @Test
  void dashboardGeneratesReviewedVnsAndKeepsResultVisible() throws Exception {
    Files.createDirectories(project.resolve("assets/backgrounds"));
    Files.createDirectories(project.resolve("scripts"));
    Files.write(project.resolve("assets/backgrounds/school.png"), ONE_PIXEL_PNG);
    Files.writeString(project.resolve("jvn.project"), "entryVns=scripts/main.vns\n");
    Files.writeString(project.resolve("scripts/main.vns"), "@scenario school\n");
    AssetAutoLabelDashboardView view = runFx(() -> {
      var created = new AssetAutoLabelDashboardView();
      created.setProjectRoot(project.toFile());
      new Scene(created, 1100, 800).getStylesheets().add(AssetBrowserViewFxTest.class.getResource("/com/jvn/editor/editor.css").toExternalForm());
      created.applyCss();
      created.layout();
      return created;
    });
    boolean generated = false;
    for (int i = 0; i < 100; i++) {
      if (runFx(() -> !((ListView<?>) view.lookup("#asset-auto-label-table")).getItems().isEmpty())) {
        runFx(() -> {
          Button generate = view.lookupAll(".button").stream().filter(Button.class::isInstance)
              .map(Button.class::cast).filter(button -> "Generate VNS".equals(button.getText()))
              .findFirst().orElseThrow();
          assertFalse(generate.isDisabled());
          generate.fire();
          return null;
        });
        generated = true;
        break;
      }
      Thread.sleep(50);
    }
    org.junit.jupiter.api.Assertions.assertTrue(generated, "Dashboard scan should finish");
    org.junit.jupiter.api.Assertions.assertTrue(Files.readString(project.resolve(
        AssetAutoLabelService.AUTO_DECLARATIONS_PATH)).contains("@background school"));
    for (int i = 0; i < 100; i++) {
      if (runFx(() -> view.lookupAll(".label").stream()
          .filter(javafx.scene.control.Label.class::isInstance)
          .map(javafx.scene.control.Label.class::cast)
          .anyMatch(label -> label.getText().contains("Reviewed VNS declaration saved.")))) return;
      Thread.sleep(50);
    }
    org.junit.jupiter.api.Assertions.fail("Refresh must retain the generation result");
  }

  @Test
  void ownerSearchUsesTheVnsDeclarationEvenWhenTheFilenameOmitsTheCharacter() throws Exception {
    Files.createDirectories(project.resolve("assets/art"));
    Files.createDirectories(project.resolve("scripts"));
    Files.write(project.resolve("assets/art/face.png"), ONE_PIXEL_PNG);
    var background = new java.awt.image.BufferedImage(3, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
    javax.imageio.ImageIO.write(background, "png", project.resolve("assets/art/room.png").toFile());
    Files.writeString(project.resolve("scripts/cast.vns"), "@charimg ginger idle assets/art/face.png");
    AssetBrowserView view = runFx(() -> {
      var browser = new AssetBrowserView();
      browser.setProjectRoot(project.toFile());
      new Scene(browser, 800, 600).getStylesheets().add(AssetBrowserViewFxTest.class.getResource("/com/jvn/editor/editor.css").toExternalForm());
      browser.applyCss();
      browser.layout();
      ((javafx.scene.control.TextField) browser.lookup("#asset-browser-search")).setText("ginger");
      return browser;
    });
    for (int i = 0; i < 80; i++) {
      if (runFx(() -> {
        var list = (ListView<?>) view.lookup("#asset-browser-list-view");
        if (list.getItems().size() != 1) return false;
        list.getSelectionModel().select(0);
        return "assets/art/face.png".equals(view.getSelectedAssetPath());
      })) return;
      Thread.sleep(50);
    }
    org.junit.jupiter.api.Assertions.fail("Browse should find the same character ownership as Auto-label");
  }

  private static <T> T runFx(Callable<T> callable) throws Exception {
    return FxToolkit.runFx(callable);
  }
}
