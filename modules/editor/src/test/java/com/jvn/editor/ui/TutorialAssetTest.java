package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.jvn.editor.ui.AssetAutoLabelService.LabelStatus;
import com.jvn.fx.menu.MenuTheme;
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
    assertEquals(44, labeled.size());
    assertEquals(19, labeled.stream().filter(path -> path.startsWith("assets/tutorial/categories/")).count());
    assertTrue(labeled.contains("assets/tutorial/juniper_portrait.png"));
    try (var artwork = TutorialProject.class.getResourceAsStream(TutorialProject.PAINTING)) {
      assertArrayEquals(artwork.readAllBytes(), Files.readAllBytes(root.resolve("assets/icon.png")));
    }
    assertTrue(labeled.contains(GuidedTutorial.LESSON_MUSIC));
    for (String cue : List.of("move", "confirm", "back", "adjust")) {
      String path = "assets/tutorial/ui-" + cue + ".wav";
      assertTrue(labeled.contains(path), path);
      try (var sound = javax.sound.sampled.AudioSystem.getAudioInputStream(root.resolve(path).toFile())) {
        assertTrue(sound.getFrameLength() > 0 && sound.getFrameLength() < sound.getFormat().getFrameRate(), path);
      }
    }
    assertTrue(labeled.containsAll(List.of(MenuTheme.TUTORIAL_GUIDEBOOK, MenuTheme.AUTUMN_ART,
        MenuTheme.AUTUMN_MUSIC, "assets/tutorial/GroveLight.ttf", "assets/tutorial/LeafNote.ttf")));
    for (String id : List.of("new_game", "continue", "settings", "quit")) {
      assertTrue(labeled.contains(MenuTheme.tutorialAeroIcon(id)), id);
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
