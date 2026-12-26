package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.editor.ui.AssetAutoLabelService.LabelStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TutorialAssetTest {
  @Test void onlyUserImportsNeedReview(@TempDir Path root) throws Exception {
    GuidedTutorial.installContent(root);
    var service = new AssetAutoLabelService();
    var initial = service.scan(root);
    var labeled = initial.assets().stream().filter(a -> a.status() == LabelStatus.LABELED)
        .map(a -> a.relativePath()).toList();
    // Four SVGs replace the eight ink/wash PNGs. The backdrop is drawn on the canvas.
    assertEquals(15, labeled.size());
    for (String id : List.of("new_game", "continue", "settings", "quit")) {
      assertTrue(labeled.contains(com.jvn.fx.menu.MenuTheme.tutorialAeroIcon(id)), id);
    }
    assertEquals(List.of(), initial.assets().stream().filter(a -> a.status() == LabelStatus.SUGGESTED).toList());
    String added = "assets/tutorial/labs/custom.png";
    Files.copy(root.resolve("assets/icon.png"), root.resolve(added));
    assertEquals(List.of(added), service.scan(root).assets().stream()
        .filter(a -> a.status() == LabelStatus.SUGGESTED && a.isNew()).map(a -> a.relativePath()).toList());
  }

  @Test void hubResolvesIncludedRoom(@TempDir Path root) throws Exception {
    GuidedTutorial.installContent(root);
    Path hub = root.resolve("scripts/story/tutorial_hub.vns");
    var result = VnsScriptAnalyzer.analyze(Files.readString(hub), root.toFile(), hub.toFile());
    assertEquals("assets/tutorial/white.png", result.backgrounds().get("room"));
    assertFalse(result.diagnostics().stream().anyMatch(d -> d.message().equals("Unknown background id: room")));
    var broken = VnsScriptAnalyzer.analyze("[bg missing]", root.toFile(), hub.toFile());
    assertTrue(broken.diagnostics().stream().anyMatch(d -> d.message().equals("Unknown background id: missing")));
  }
}
