package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import com.jvn.fx.testkit.FxToolkit;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

class PuppeteerWindowIconTest {
  @Test
  void loadsDedicatedPuppeteerProcessIconAtFullResolution() throws Exception {
    URL png = PuppeteerWindow.class.getResource(PuppeteerWindow.WINDOW_ICON_RESOURCE);
    assertNotNull(png);
    BufferedImage raster = ImageIO.read(png);
    assertNotNull(raster);
    assertEquals(512, raster.getWidth());
    assertEquals(512, raster.getHeight());

    URL editorPng = PuppeteerWindow.class.getResource("/com/jvn/editor/images/jvn_editor_icon.png");
    assertNotNull(editorPng);
    assertFalse(Arrays.equals(readResource(png), readResource(editorPng)));
  }

  @Test
  void javaFxWindowLoaderAcceptsThePackagedIcon() {
    FxToolkit.ensureStarted();
    Assumptions.assumeTrue(FxToolkit.isAvailable(), "JavaFX toolkit is unavailable in this environment");
    javafx.scene.image.Image windowIcon = PuppeteerWindow.loadWindowIcon().orElseThrow();
    assertFalse(windowIcon.isError());
    assertEquals(512.0, windowIcon.getWidth());
    assertEquals(512.0, windowIcon.getHeight());
  }

  @Test
  void svgIncludesTheMarionettePaintingAndJvnWordmark() throws Exception {
    URL svg = PuppeteerWindow.class.getResource("/com/jvn/editor/images/jvn_puppeteer_icon.svg");
    assertNotNull(svg);
    String source = new String(readResource(svg), StandardCharsets.UTF_8);

    assertTrue(source.contains("JVN Puppeteer"));
    assertTrue(source.contains("marionette"));
    assertTrue(source.contains(">JVN</text>"));
    String embedded = "data:image/png;base64,";
    int start = source.indexOf(embedded);
    assertTrue(start >= 0);
    int end = source.indexOf('"', start);
    byte[] png = java.util.Base64.getDecoder().decode(source.substring(start + embedded.length(), end));
    var painting = ImageIO.read(new java.io.ByteArrayInputStream(png));
    assertTrue(painting.getWidth() >= 512 && painting.getWidth() == painting.getHeight());
    assertTrue(painting.getColorModel().hasAlpha());
    assertEquals(
        "/com/jvn/editor/images/jvn_puppeteer_icon.png",
        PuppeteerWindow.WINDOW_ICON_RESOURCE);
  }

  private static byte[] readResource(URL resource) throws IOException {
    try (InputStream input = resource.openStream()) {
      return input.readAllBytes();
    }
  }
}
