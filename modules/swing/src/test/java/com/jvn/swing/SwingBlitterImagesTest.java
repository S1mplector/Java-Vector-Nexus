package com.jvn.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.ClasspathAssetManager;
import com.jvn.core.assets.FilesystemAssetManager;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SwingBlitterImagesTest {
  @TempDir Path project;

  @BeforeEach
  void openProject() throws Exception {
    BufferedImage green = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
    for (int i = 0; i < 16; i++) green.setRGB(i % 4, i / 4, Color.GREEN.getRGB());
    Files.createDirectories(project.resolve("assets/sprites"));
    ImageIO.write(green, "png", project.resolve("assets/sprites/hero.png").toFile());
    AssetCatalog.setDefaultManager(new FilesystemAssetManager(project));
  }

  @AfterEach
  void closeProject() {
    AssetCatalog.setDefaultManager(new ClasspathAssetManager());
  }

  @Test
  void drawsImagesOfTheOpenProject() {
    BufferedImage screen = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
    SwingBlitter2D blitter = new SwingBlitter2D(screen.createGraphics());

    blitter.drawImage("assets/sprites/hero.png", 0, 0, 8, 8);
    blitter.dispose();

    assertEquals(Color.GREEN.getRGB(), screen.getRGB(4, 4));
  }
}
