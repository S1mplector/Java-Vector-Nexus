package com.jvn.runtime;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.ClasspathAssetManager;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.vn.VnQuickSaveManager;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.save.VnSaveManager;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JesVnBridgeSaveTest {
  @Test
  void quickSaveIsScopedToItsBridgedScript(@TempDir Path root) throws Exception {
    var scripts = Files.createDirectories(root.resolve("scripts"));
    Files.writeString(scripts.resolve("first.vns"), "narrator: A\nnarrator: AA\n[end]\n");
    Files.writeString(scripts.resolve("second.vns"), "narrator: B\n[end]\n");
    AssetCatalog.setDefaultManager(new FilesystemAssetManager(root));
    try (var engine = new Engine(ApplicationConfig.builder().build())) {
      engine.start();
      var jes = new JesScene2D();
      new JesVnBridge(engine).attach(jes);
      engine.scenes().push(jes);
      var saves = new VnQuickSaveManager(new VnSaveManager(root.resolve("saves").toString()));
      jes.invokeCall("startVns", Map.of("script", "first.vns"));
      var first = assertInstanceOf(VnScene.class, engine.scenes().peek());
      first.setQuickSaveManager(saves);
      first.advance();
      assertTrue(first.quickSave());
      assertTrue(first.autoSave());
      engine.scenes().pop();
      jes.invokeCall("startVns", Map.of("script", "second.vns"));
      var second = assertInstanceOf(VnScene.class, engine.scenes().peek());
      second.setQuickSaveManager(saves);
      assertFalse(second.quickLoad());
      assertFalse(second.autoLoadLatest());
      assertEquals(0, second.getState().getCurrentNodeIndex());
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
    }
  }
}
