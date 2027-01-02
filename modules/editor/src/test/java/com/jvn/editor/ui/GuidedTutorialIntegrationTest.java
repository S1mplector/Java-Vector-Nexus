package com.jvn.editor.ui;

import com.jvn.branding.EngineBranding;
import com.jvn.core.assets.*;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.menu.HistoryMenuScene;
import com.jvn.core.menu.MainMenuScene;
import com.jvn.core.vn.*;
import com.jvn.core.vn.ui.FacetCodeExcerpt;
import com.jvn.core.vn.ui.VnFacetSpec;
import com.jvn.core.vn.ui.VnReactiveScreenLoader;
import com.jvn.core.vn.text.TextEffect;
import com.jvn.core.vn.text.TextParser;
import com.jvn.fx.image.FxImageEffectCache;
import com.jvn.fx.menu.MenuRenderer;
import com.jvn.fx.menu.MenuTheme;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import com.jvn.fx.vn.VnRenderer;
import com.jvn.fx.vn.VnTopicMapView;
import com.jvn.pikupiku.PikupikuPlugin;
import com.jvn.plugin.api.PluginEnvironment;
import com.jvn.plugin.runtime.PluginHost;
import com.jvn.scripting.jes.JesLoader;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.CheckBox;
import javafx.scene.control.RadioButton;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(FxToolkitExtension.class)
class GuidedTutorialIntegrationTest {
  @TempDir Path parent;
  private Path project;

  @Test void generatedCoursePlaysEachLessonAndCountsReplaysOnce() throws Exception {
    FxToolkit.runFx(() -> {
      Stage owner = new Stage();
      owner.setScene(new javafx.scene.Scene(new javafx.scene.layout.Pane()));
      owner.show();
      NewProjectWizard wizard = new NewProjectWizard(owner);
      try {
        wizard.show();
        RadioButton tutorial = wizard.getScene().getRoot().lookupAll(".radio-button").stream()
            .filter(RadioButton.class::isInstance).map(RadioButton.class::cast)
            .filter(choice -> choice.getText().equals("Tutorial")).findFirst().orElseThrow();
        tutorial.fire();
        assertTrue(((CheckBox) field(wizard, "chkTutorialPack")).isSelected());
        var credit = (CheckBox) field(wizard, "chkSettingsCredit");
        assertTrue(credit.isSelected());
        credit.fire();
        ((CheckBox) field(wizard, "chkGitInit")).setSelected(false);
        ((javafx.scene.control.TextField) field(wizard, "txtLocation")).setText(parent.toString());
        assertEquals("Tutorial", ((javafx.scene.control.TextField) field(wizard, "txtProjectName")).getText());
        var create = (javafx.scene.control.Button) field(wizard, "btnCreate");
        assertTrue(tutorial.isSelected());
        assertEquals("Create Tutorial", create.getText());
        assertFalse(create.isDisabled());
        create.fire();
        assertNotNull(wizard.getCreatedProjectDir());
        project = wizard.getCreatedProjectDir().toPath();
        assertEquals(parent.resolve("Tutorial"), project);
      } finally { wizard.close(); owner.close(); }
      return null;
    });
    assertFalse(Files.exists(project.resolve("assets/demo/backgrounds/game.png")));
    assertFalse(Files.exists(project.resolve("assets/tutorial/lofi-music-2.mp3")));
    assertFalse(Files.exists(project.resolve("assets/tutorial/window-room.jpg")));
    assertFalse(Files.exists(project.resolve(MenuTheme.TUTORIAL_TITLE_ART)));
    assertTrue(Files.size(project.resolve(MenuTheme.AUTUMN_MUSIC)) > 0);
    assertTrue(Files.size(project.resolve(GuidedTutorial.LESSON_MUSIC)) > 0);
    Properties themeFiles = new Properties();
    try (var reader = Files.newBufferedReader(project.resolve("config/menu/theme/menu.theme"))) {
      themeFiles.load(reader);
    }
    for (String cue : List.of("Move", "Confirm", "Back", "Adjust")) {
      assertEquals("assets/tutorial/ui-" + cue.toLowerCase(Locale.ROOT) + ".wav",
          themeFiles.getProperty("menu" + cue + "Sfx"));
    }
    assertNotNull(ImageIO.read(project.resolve(MenuTheme.AUTUMN_ART).toFile()));
    assertNotNull(ImageIO.read(project.resolve("assets/tutorial/lakeside.png").toFile()));
    for (String font : List.of("GroveLight.ttf", "LeafNote.ttf")) {
      assertTrue(Files.size(project.resolve("assets/tutorial").resolve(font)) > 0);
    }
    assertTrue(Files.size(project.resolve(MenuTheme.TUTORIAL_GUIDEBOOK)) > 0);
    var backdrop = ImageIO.read(project.resolve("assets/tutorial/white.png").toFile());
    for (int y = 0; y < backdrop.getHeight(); y++)
      for (int x = 0; x < backdrop.getWidth(); x++) assertEquals(0xffffffff, backdrop.getRGB(x, y));
    Properties layout = new Properties();
    try (var reader = Files.newBufferedReader(project.resolve("config/ui/dialogue.layout"))) { layout.load(reader); }
    assertEquals("#FFFFFF", layout.getProperty("nameTextColor"));
    assertEquals("#000000B8", layout.getProperty("textBoxColor"));
    for (String pose : List.of("welcome", "happy", "thoughtful", "surprised",
        "welcome_close", "happy_close", "thoughtful_close", "surprised_close")) {
      var bitmap = ImageIO.read(project.resolve("assets/tutorial/juniper_" + pose + ".png").toFile());
      assertEquals(pose.endsWith("_close") ? 1272 : 795, bitmap.getWidth(), pose);
      assertEquals(1590, bitmap.getHeight(), pose);
      assertTrue(bitmap.getColorModel().hasAlpha(), pose);
    }
    for (String jes : List.of("panel", "collider", "widgets", "camera", "tile_world", "physics_lab", "ai_lab", "inventory_lab", "input_lab", "return_lab", "trigger_lab", "parallel_lab",
        "postcard", "motion_plate", "lantern", "sparks")) {
      assertDoesNotThrow(() -> JesLoader.load(Files.readString(project.resolve("scripts/scenes/" + jes + ".jes"))));
    }
    AssetCatalog.setDefaultManager(new FilesystemAssetManager(project));
    try {
      verifySourcePanels();
      verifyJuniperDrawings(open(new VnScenarioLoader(), "story/tutorial_hub.vns", Map.of()));
      verifyMapCharactersStartInsideTheirTile(project);
      for (String id : List.of("new_game", "continue", "settings", "quit")) {
        var icon = project.resolve(MenuTheme.tutorialAeroIcon(id));
        assertTrue(Files.readString(icon).contains("<svg"), id);
      }
      VnScenarioLoader loader = new VnScenarioLoader();
      verifyLessonMusic(loader);
      String map = Files.readString(project.resolve("config/story/story.storymap"));
      var timeline = StoryTimelineView.parseTimelineDsl(map);
      var topics = new StoryTopics();
      topics.load(project.toFile());
      var choices = topics.index(timeline.links);
      assertTrue(choices.contains("Writing and branching"));
      topics.select("Writing and branching");
      assertTrue(topics.includes("TutorialHub"));
      assertTrue(topics.includes("T01_Dialogue"));
      assertFalse(topics.includes("T06_Audio"));
      var storyLayout = StoryGraphPane.computeAutoLayoutPositions(timeline.arcs, timeline.links);
      assertEquals(101, storyLayout.size());
      assertTrue(storyLayout.values().stream().mapToDouble(pos -> pos.y).max().orElseThrow() < 2500);
      for (var a : timeline.arcs) for (var b : timeline.arcs) {
        if (a == b) continue;
        var left = storyLayout.get(a.name);
        var right = storyLayout.get(b.name);
        assertTrue(Math.abs(left.y - right.y) >= StoryGraphPane.NODE_HEIGHT ||
            Math.abs(left.x - right.x) >= Math.max(StoryGraphPane.nodeWidthForArc(a), StoryGraphPane.nodeWidthForArc(b)));
      }
      var manifest = new Properties();
      try (var reader = Files.newBufferedReader(project.resolve("jvn.project"))) { manifest.load(reader); }
      assertEquals("tutorial_workspace", manifest.getProperty("scaffold.template"));
      assertEquals("true", manifest.getProperty("feature.tutorialPack"));
      assertEquals("false", manifest.getProperty("feature.settingsCredit"));
      assertEquals("scripts/story/tutorial_hub.vns", manifest.getProperty("entryVns"));
      for (String sample : List.of("prologue", "branch_demo", "epilogue")) {
        assertFalse(map.contains("scripts/story/" + sample + ".vns"));
        assertFalse(Files.exists(project.resolve("scripts/story/" + sample + ".vns")));
      }
      for (boolean still : List.of(false, true)) {
        Map<String, Object> progress = new HashMap<>();
        progress.put("tutorial_still", still);
        int complete = 0;
        for (var lesson : TutorialCatalog.LESSONS) {
          assertTrue(map.contains("arc " + lesson.arc() + " script \"" + lesson.path() + "\""), lesson.arc());
          VnScene scene = open(loader, lesson.path().substring("scripts/".length()), progress);
          assertNotNull(scene.getScenario().getStagePreset("dusk"), lesson.path());
          assertEquals("room", scene.getState().getCurrentBackgroundId(), lesson.path());
          if (scene.getState().getCharacterPosition("juniper") != null) {
            assertJuniperMotion(scene, !still && !lesson.path().endsWith("18_plugins_and_line_boil.vns"));
          }
          String question = scene.getState().getCurrentNode().getDialogue().getText();
          goToChoice(scene, "lesson_demo", lesson.path());
          if (!still && scene.getScenario().getLabelIndex("lesson_reasoning") != null) {
            pick(scene, "lesson_reasoning");
            assertEquals(VnNodeType.DIALOGUE, scene.getState().getCurrentNode().getType());
            assertNotEquals(question, scene.getState().getCurrentNode().getDialogue().getText());
            goToChoice(scene, "lesson_prediction", lesson.path());
            pick(scene, "lesson_prediction");
            assertEquals(question, scene.getState().getCurrentNode().getDialogue().getText());
            goToChoice(scene, "lesson_reasoning", lesson.path());
            pick(scene, "lesson_reasoning");
            goToChoice(scene, "lesson_demo", lesson.path());
          }
          pick(scene, "lesson_demo");
          if (!still && System.getenv("JVN_TUTORIAL_QA_DIR") != null) {
            scene.update(1000);
            capture(scene, "lesson-" + Path.of(lesson.path()).getFileName().toString().split("_", 2)[0]);
          }
          if (scene.getScenario().getLabelIndex("work") != null) {
            assertEquals("Try it", scene.getState().getCurrentNode().getDialogue().getSpeakerName(), lesson.path());
            assertEquals("tutorial_workshop", scene.getState().getVariable("ui.dialogueFacet"), lesson.path());
            goToChoice(scene, "compare", lesson.path());
            pick(scene, "compare");
          } else {
            goToChoice(scene, "check", lesson.path());
            assertTrue(scene.getState().getCurrentNode().getChoices().stream()
                .anyMatch(c -> "return_hub".equals(c.getTargetLabel())), "Review must be optional: " + lesson.path());
            pick(scene, "practice");
            if (!still && lesson.path().contains("07_variables") && System.getenv("JVN_TUTORIAL_QA_DIR") != null) {
              capture(scene, "practice-threshold");
              var screenshot = ImageIO.read(Path.of(System.getenv("JVN_TUTORIAL_QA_DIR"), "practice-threshold.png").toFile());
              // The code body contains graphite editor colors for commands, numbers and speakers.
              var pixels = new HashSet<Integer>();
              for (int y = 55; y < 445; y++) {
                for (int x = 475; x < 1220; x++) pixels.add(screenshot.getRGB(x, y) & 0xffffff);
              }
              assertTrue(pixels.containsAll(List.of(0xb5d3ec, 0xf5ab91, 0xffcc77)), "Syntax colors in the rendered lesson");
            }
            goToChoice(scene, "practice_hint", lesson.path());
            pick(scene, "practice_hint");
            goToChoice(scene, "practice_result", lesson.path());
            pick(scene, "practice_result");
            goToChoice(scene, "check", lesson.path());
            assertNull(scene.getState().getVariable("ui.dialogueFacet"), lesson.path());
            if (lesson.path().contains("07_variables")) {
              assertEquals(2, ((Number) scene.getState().getVariable("lab_score")).intValue());
            }
            if (lesson.path().contains("11_subroutines")) {
              assertEquals(11, ((Number) scene.getState().getVariable("lab_calls")).intValue());
            }
            pick(scene, "check");
            goToChoice(scene, "retry", lesson.path());
            pick(scene, "retry");
            goToChoice(scene, "correct", lesson.path());
            pick(scene, "correct");
          }
          goToChoice(scene, "return_hub", lesson.path());
          pick(scene, "return_hub");
          assertEquals(++complete, ((Number)scene.getState().getVariables().get("tutorial_count")).intValue(), lesson.path());
          scene.jumpToLabel("return_hub");
          assertEquals(complete, ((Number)scene.getState().getVariables().get("tutorial_count")).intValue(), lesson.path());
          progress = new HashMap<>(scene.getState().getVariables());
        }
      }
      var savedBoard = open(loader, "story/tutorial_hub.vns", Map.of("tutorial_count", 7));
      goToChoice(savedBoard, "options", "saved board");
      pick(savedBoard, "options");
      goToChoice(savedBoard, "still", "preferences");
      pick(savedBoard, "still");
      assertEquals(true, savedBoard.getState().getVariables().get("tutorial_still"));
      assertEquals(7, savedBoard.getState().getVariables().get("tutorial_count"));
      for (boolean still : List.of(false, true)) {
        var effects = open(loader, "tutorial/18_plugins_and_line_boil.vns", Map.of("tutorial_still", still));
        goToChoice(effects, "lesson_demo", "sprite effects");
        pick(effects, "lesson_demo");
        assertJuniperMotion(effects, false);
        effects.advance();
        assertJuniperMotion(effects, !still);
        effects.advance();
        assertJuniperMotion(effects, false);

        var dialogue = open(loader, "tutorial/01_dialogue_basics.vns", effects.getState().getVariables());
        assertJuniperMotion(dialogue, !still);
        goToChoice(dialogue, "lesson_demo", "demonstration");
        pick(dialogue, "lesson_demo");
        boolean foundHighlight = false;
        while (dialogue.getState().getCurrentNode().getType() == VnNodeType.DIALOGUE) {
          var line = dialogue.getState().getCurrentNode().getDialogue();
          for (var span : TextParser.parse(line.getText())) {
            if (!span.hasColor()) continue;
            assertEquals(still ? TextEffect.BOLD : TextEffect.WAVE, span.getEffect());
            if (System.getenv("JVN_TUTORIAL_QA_DIR") != null) {
              dialogue.update(800);
              capture(dialogue, still ? "highlight-still" : "highlight-wave");
            }
            foundHighlight = true;
          }
          dialogue.advance();
        }
        assertTrue(foundHighlight, "The highlighted example must be readable in both motion modes");
        var movement = open(loader, "tutorial/08_character_movement.vns", Map.of("tutorial_still", still));
        goToChoice(movement, "lesson_demo", "demonstration");
        pick(movement, "lesson_demo");
        movement.update(800);
        var state = movement.getState();
        var desk = state.getCharacterPosition("juniper");
        movement.advance();
        var mark = state.getCharacterPosition("juniper");
        assertEquals(still, desk.equals(mark));
        var visual = state.getCharacterVisual(mark);
        double start = visual.getSlideDistance(mark, CharacterPosition::getXFraction);
        if (!still) {
          capture(movement, "walk-start");
          if (System.getenv("JVN_TUTORIAL_QA_DIR") != null) {
            var playback = open(loader, "tutorial/08_character_movement.vns", Map.of());
            goToChoice(playback, "lesson_demo", "demonstration");
            pick(playback, "lesson_demo");
            playback.update(800);
            playback.advance();
            recordMovement(playback);
          }
        }
        for (int frame = 0; frame < 10; frame++) movement.update(37);
        double middle = visual.getSlideDistance(mark, CharacterPosition::getXFraction);
        if (!still) capture(movement, "walk-middle");
        for (int frame = 0; frame < 10; frame++) movement.update(37);
        assertEquals(0.0, visual.getSlideDistance(mark, CharacterPosition::getXFraction), 0.00001);
        if (still) assertEquals(start, middle, 0.00001);
        else {
          assertTrue(Math.abs(start) > Math.abs(middle) && Math.abs(middle) > 0.01);
          capture(movement, "walk-end");
        }
      }
      var reunion = open(loader, "tutorial/03_expressions_and_characters.vns", Map.of());
      goToChoice(reunion, "lesson_demo", "expressions");
      pick(reunion, "lesson_demo");
      var position = reunion.getState().getCharacterPosition("juniper");
      for (String pose : List.of("surprised_close", "happy_close")) {
        reunion.advance();
        reunion.update(700);
        assertJuniper(reunion, pose);
        assertEquals("You came back.", reunion.getState().getCurrentNode().getDialogue().getText());
        assertEquals(position, reunion.getState().getCharacterPosition("juniper"));
        capture(reunion, "reunion-" + pose);
      }
      var hub = open(loader, "story/tutorial_hub.vns", Map.of());
      assertEquals(VnNodeType.DIALOGUE, hub.getState().getCurrentNode().getType());
      var welcome = hub.getState().getCurrentNode().getDialogue();
      assertJuniper(hub, "happy_close");
      assertJuniperMotion(hub, true);
      assertTrue(welcome.getText().startsWith("Hi, I'm Juniper! Welcome to JVN."));
      hub.update(700);
      capture(hub, "juniper-greeting");
      hub.advance();
      hub.update(700);
      assertJuniper(hub, "welcome_close");
      assertEquals("tutorial_code", hub.getState().getVariable("ui.dialogueFacet"));
      assertEquals("welcome", hub.getState().getVariable("tutorial_excerpt"));
      capture(hub, "welcome-code");
      goToChoice(hub, "goodbye", "greeting");
      hub.update(700);
      assertNull(hub.getState().getVariable("ui.dialogueFacet"));
      assertNull(hub.getState().getCharacterPosition("juniper"));
      assertEquals("config/ui/tutorial-topics.properties", hub.getState().getVariable("ui.topicMap"));
      assertEquals(21, hub.getState().getCurrentNode().getChoices().size());
      verifyMapView(hub);
      var tree = new Properties();
      try (var reader = Files.newBufferedReader(project.resolve("config/ui/tutorial-topics.properties"))) {
        tree.load(reader);
      }
      assertEquals(19, tree.stringPropertyNames().stream().filter(key -> key.endsWith(".icon")).count());
      Set<String> categoryIcons = new HashSet<>();
      Set<String> visitedTopics = new HashSet<>();
      Set<String> visitedGroups = new HashSet<>();
      for (int page = 1; page <= 19; page++) {
        String parent = "topics_page_" + page;
        String icon = tree.getProperty(parent + ".icon");
        assertNotNull(icon, parent);
        assertTrue(categoryIcons.add(icon), icon);
        assertTrue(Files.isRegularFile(project.resolve(icon)), icon);
        var pageScene = open(loader, "story/tutorial_hub.vns", Map.of());
        goToChoice(pageScene, parent, "board");
        pick(pageScene, parent);
        var groups = tree.getProperty(parent + ".groups").split(",");
        assertEquals(2, groups.length);
        for (String group : groups) {
          assertTrue(visitedGroups.add(group));
          goToChoice(pageScene, group, parent);
          pick(pageScene, group);
          goToChoice(pageScene, parent, group);
          for (String leaf : tree.getProperty(group + ".sections", group).split(",")) {
            if (!leaf.equals(group)) pick(pageScene, leaf);
            var cards = tree.getProperty(leaf + ".lessons").split(",");
            assertEquals(cards.length + 2, pageScene.getState().getCurrentNode().getChoices().size());
            for (String target : cards) {
              assertTrue(visitedTopics.add(target));
              assertTrue(pageScene.getState().getCurrentNode().getChoices().stream()
                  .anyMatch(choice -> target.equals(choice.getTargetLabel())));
              var lesson = TutorialCatalog.LESSONS.stream().filter(l -> l.hubLabel().equals(target))
                  .findFirst().orElseThrow();
              assertTrue(Files.readString(project.resolve(lesson.path())).contains("[goto TutorialHub:" + leaf + "]"),
                  "Lesson should return to its group: " + lesson.path());
            }
            if (!leaf.equals(group)) pick(pageScene, group);
          }
          pick(pageScene, parent);
        }
      }
      assertEquals(38, visitedGroups.size());
      assertEquals(TutorialCatalog.LESSONS.size(), visitedTopics.size());
      FxToolkit.runFx(() -> {
        var legacyMenu = previousWizardMenu();
        var menu = new MainMenuScene(null, new VnSettings(), null, "story/tutorial_hub.vns", null);
        assertEquals("Tutorial", menu.getDisplayTitle());
        assertEquals("JVN v" + EngineBranding.version(), menu.getDisplaySubtitle());
        assertEquals("Use the arrow keys and Enter, or click a title action", menu.getDisplayHints());
        assertNull(MenuTheme.fromAssets().getSecondaryMenuPortrait());
        assertEquals("Start tutorial", menu.getDisplayItems()[0]);
        assertNull(menu.getMenuScreen().backgroundAsset());
        for (var item : menu.getMenuScreen().items()) {
          assertEquals(MenuTheme.tutorialAeroIcon(item.id()), item.iconPath());
        }
        menu.setSelected(0);
        var theme = MenuTheme.fromAssets();
        assertEquals(MenuTheme.AUTUMN_MUSIC, theme.getBgmPath());
        assertEquals(MenuTheme.AUTUMN_MUSIC, theme.getSharedBgmPath());
        assertEquals(1100, theme.getStoryEntryFadeMs());
        assertEquals(1600, theme.getBgmFadeInMs());
        assertEquals(0, theme.getBackgroundVisualizerOpacity());
        assertTrue(theme.isWoodlandTitle());
        assertEquals(MenuTheme.AUTUMN_ART, theme.getBackgroundImagePath());
        assertTrue(theme.getBackgroundBlurRadius() > 0);
        assertFalse(theme.isDockPresentation());
        assertTrue(theme.usesWhiteSubmenus());
        assertTrue(theme.usesAeroGlass());
        assertTrue(theme.getDockAccentColor().getBlue() > theme.getDockAccentColor().getRed());
        assertEquals("Serif", theme.getDockTitleFontFamily());
        assertFalse(theme.showsEngineVersionOnDock());
        var legacyTheme = previousTutorialTheme();
        for (int[] size : new int[][] {{960, 540}, {1280, 720}}) {
          var titleCanvas = new Canvas(size[0], size[1]);
          var titleRenderer = new MenuRenderer(titleCanvas.getGraphicsContext2D(), theme);
          titleRenderer.setProjectRoot(project.toFile());
          assertTrue(titleRenderer.hasTutorialDockSettings(menu));
          verifyWoodlandTitle(titleRenderer, menu, titleCanvas);
          save(titleCanvas, size[0] == 960 ? "title-wizard-size" : "title");
          legacyMenu.setSelected(0);
          titleRenderer.setTheme(legacyTheme);
          assertTrue(titleRenderer.hasTutorialDockSettings(legacyMenu));
          verifyTitleDock(titleRenderer, legacyMenu, size[0], size[1]);
          assertAeroTitle(titleCanvas);
        }
        Canvas canvas = new Canvas(1280, 720);
        var renderer = new MenuRenderer(canvas.getGraphicsContext2D(), theme);
        renderer.setProjectRoot(project.toFile());
        var saves = new com.jvn.core.vn.save.VnSaveManager(parent.resolve("menu-saves").toString());
        var pause = new com.jvn.core.menu.PauseMenuScene(null, hub, saves, "story/tutorial_hub.vns", null);
        assertEquals("resume", pause.getItem(0).id());
        renderer.renderPauseMenu(pause, 1280, 720);
        assertGlassSubmenu(canvas);
        save(canvas, "pause");
        renderer.renderSettings(new com.jvn.core.menu.SettingsScene(new VnSettings()), 1280, 720);
        assertGlassSubmenu(canvas);
        save(canvas, "settings");
        renderer.renderHistoryMenu(new HistoryMenuScene(null, null), 1280, 720);
        assertGlassSubmenu(canvas);
        var confirm = new MainMenuScene(null, new VnSettings(), null, "story/tutorial_hub.vns", null, "confirm_exit");
        assertFalse(renderer.hasTutorialDockSettings(confirm));
        renderer.renderMainMenu(confirm, 1280, 720);
        assertGlassSubmenu(canvas);
        com.jvn.core.localization.Localization.init("en", getClass().getClassLoader());
        assertEquals("No saved games yet.", com.jvn.core.localization.Localization.t("load.no_saves"));
        var loadMenu = new com.jvn.core.menu.LoadMenuScene(null, saves, "story/tutorial_hub.vns", new VnSettings(), null);
        renderer.renderLoadMenu(loadMenu, 1280, 720);
        assertGlassSubmenu(canvas);
        save(canvas, "empty-load");
        saves.save(hub.getState(), "Studio");
        String captures = System.getenv("JVN_TUTORIAL_QA_DIR");
        if (captures != null && !captures.isBlank()) {
          Files.copy(Path.of(captures, "board.png"), Path.of(saves.getSaveDirectory(), "Studio.png"));
        }
        var saveMenu = new com.jvn.core.menu.SaveMenuScene(null, saves, hub);
        saveMenu.onEnter();
        assertEquals("Save game", saveMenu.getDisplayTitle());
        renderer.renderSaveMenu(saveMenu, 1280, 720);
        assertGlassSubmenu(canvas);
        save(canvas, "save");
        loadMenu = new com.jvn.core.menu.LoadMenuScene(null, saves, "story/tutorial_hub.vns", new VnSettings(), null);
        assertEquals("Studio", loadMenu.getSelectedName());
        assertEquals("Load game", loadMenu.getDisplayTitle());
        renderer.renderLoadMenu(loadMenu, 1280, 720);
        assertGlassSubmenu(canvas);
        save(canvas, "load");
        return null;
      });
      String export = System.getenv("JVN_TUTORIAL_QA_DIR");
      if (export != null && !export.isBlank()) {
        Path output = Path.of(export);
        try (var zip = new java.util.zip.ZipOutputStream(Files.newOutputStream(output.resolve("Tutorial.zip")));
             var files = Files.walk(project)) {
          for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
            String name = project.getFileName() + "/" + project.relativize(file).toString().replace('\\', '/');
            zip.putNextEntry(new java.util.zip.ZipEntry(name));
            Files.copy(file, zip);
            zip.closeEntry();
          }
        }
        var sheet = new java.awt.image.BufferedImage(1280, 720, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics = sheet.createGraphics();
        try {
          graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
              java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
          var menus = List.of("pause", "settings", "save", "load");
          for (int i = 0; i < menus.size(); i++) {
            var screen = ImageIO.read(output.resolve(menus.get(i) + ".png").toFile());
            graphics.drawImage(screen, i % 2 * 640, i / 2 * 360, 640, 360, null);
          }
        } finally { graphics.dispose(); }
        ImageIO.write(sheet, "png", output.resolve("Tutorial-menus.png").toFile());
      }
    } finally {
      AssetCatalog.setDefaultManager(new ClasspathAssetManager());
      com.jvn.core.localization.Localization.init("en", getClass().getClassLoader());
    }
  }

  private void verifyLessonMusic(VnScenarioLoader loader) throws Exception {
    List<VnMusic> changes = new ArrayList<>();
    var scene = new VnScene(loader.load("story/tutorial_hub.vns"));
    scene.setInterop(new DefaultVnInterop());
    scene.setAudioFacade(new AudioFacade() {
      @Override public void playBgm(String path, boolean loop) { fail("Expected a crossfade"); }
      @Override public void stopBgm() { fail("Keep the title music until the lesson theme enters"); }
      @Override public void playSfx(String path) { }
      @Override public void crossfadeBgm(String path, long ms, boolean loop, float volume) {
        assertEquals(2400, ms);
        changes.add(new VnMusic(path, loop, volume));
      }
    });
    scene.onEnter();
    assertEquals("lakeside", scene.getState().getCurrentBackgroundId());
    var lessonTheme = new VnMusic(GuidedTutorial.LESSON_MUSIC, true, 1f);
    assertEquals(List.of(lessonTheme), changes);
    assertEquals(lessonTheme, scene.getState().getMusic());
    assertEquals(VnNodeType.DIALOGUE, scene.getState().getCurrentNode().getType());
  }

  private MainMenuScene previousWizardMenu() throws Exception {
    Path path = project.resolve("config/menu/menus/main.menu");
    String fresh = Files.readString(path);
    var legacy = new StringBuilder(fresh
        .replaceAll("(?m)^(subtitleText|hintsText)=.*$", "$1=")
        .replaceAll("(?m)^item\\.[^.]+\\.icon=.*\\R", "")).append("\nbackgroundAsset=assets/tutorial/white.png\n");
    String[] ids = {"new_game", "continue", "settings", "extras", "quit"};
    for (int row = 0; row < ids.length; row++) {
      String key = "item." + ids[row] + ".bounds";
      legacy.append(key).append("X=0.2800\n");
      legacy.append(key).append("Width=0.4400\n");
      legacy.append(key).append("Height=0.0720\n");
      legacy.append(key).append(String.format(Locale.ROOT, "Y=%.4f%n", .34 + .082 * row));
    }
    try {
      Files.writeString(path, legacy);
      var menu = new MainMenuScene(null, new VnSettings(), null, "story/tutorial_hub.vns", null);
      assertEquals(.072, menu.getItem(0).boundsHeight());
      return menu;
    } finally {
      Files.writeString(path, fresh);
    }
  }

  private MenuTheme previousTutorialTheme() throws Exception {
    var properties = new Properties();
    try (var reader = Files.newBufferedReader(project.resolve("config/menu/theme/menu.theme"))) {
      properties.load(reader);
    }
    properties.setProperty("mainMenuPresentation", "dock");
    properties.setProperty("titleFontFamily", "assets/tutorial/CaveatBrush-Regular.ttf");
    properties.remove("tutorialBackdrop");
    properties.setProperty("backgroundImage", "assets/tutorial/white.png");
    properties.setProperty("secondaryMenuPresentation", "paper");
    properties.remove("backgroundImageOpacity");
    properties.remove("backgroundBlurRadius");
    properties.remove("dockTitleFontFamily");
    properties.remove("dockShowEngineVersion");
    properties.remove("aeroGlass");
    var theme = MenuTheme.defaults();
    theme.apply(properties);
    assertEquals(0, theme.getBackgroundBlurRadius());
    assertTrue(theme.usesWhiteSubmenus());
    assertTrue(theme.usesAeroGlass());
    assertEquals("Serif", theme.getDockTitleFontFamily());
    assertTrue(theme.showsEngineVersionOnDock());
    return theme;
  }

  private static void verifyWoodlandTitle(MenuRenderer renderer, MainMenuScene menu, Canvas canvas) {
    double width = canvas.getWidth(), height = canvas.getHeight();
    Map<String, Rectangle2D> bounds = new HashMap<>();
    renderer.setRenderedBoundsListener((id, x, y, w, h, ox, oy, spaceW, spaceH) ->
        bounds.put(id, new Rectangle2D(x, y, w, h)));
    menu.setSelected(0);
    assertTrue(renderer.usesTutorialMenu(menu));
    renderer.renderTutorialMenu(menu, width, height, System.nanoTime(), game -> fail("Unexpected gameplay"), title -> {});
    assertEquals(Set.of("@title", "new_game", "continue", "settings", "quit"), bounds.keySet());
    double bottom = bounds.get("@title").getMaxY();
    for (int i = 0; i < menu.getItemCount(); i++) {
      var row = bounds.get(menu.getItem(i).id());
      assertTrue(row.getMinX() > width / 2 && row.getMaxX() <= width);
      assertTrue(row.getMinY() + .01 >= bottom && row.getMaxY() <= height);
      assertEquals(i, renderer.getHoverIndexForMainMenu(menu, width, height,
          row.getMinX() + row.getWidth() / 2, row.getMinY() + row.getHeight() / 2));
      bottom = row.getMaxY();
    }
    assertEquals(-1, renderer.getHoverIndexForMainMenu(menu, width, height, width / 4, height / 2));
    var image = canvas.snapshot(null, null).getPixelReader();
    var leaves = image.getColor((int) (width * .3), (int) (height * .1));
    assertTrue(leaves.getRed() > leaves.getBlue(), "Autumn foliage");
    var first = bounds.get("new_game");
    int x = (int) (first.getMinX() + first.getWidth() * .28);
    int y = (int) (first.getMinY() + first.getHeight() * .8);
    var highlight = image.getColor(x, y);
    assertTrue(highlight.getBlue() > highlight.getRed(), "Blue selection");
    menu.moveSelection(1);
    assertEquals(1, menu.getSelected());
    renderer.renderMainMenu(menu, width, height);
    assertNotEquals(highlight, canvas.snapshot(null, null).getPixelReader().getColor(x, y));
    menu.setSelected(0);
    renderer.renderMainMenu(menu, width, height);
  }

  private static void assertAeroTitle(Canvas canvas) {
    var pixels = canvas.snapshot(null, null).getPixelReader();
    int w = (int) canvas.getWidth(), h = (int) canvas.getHeight();
    var sky = pixels.getColor(w * 9 / 10, h / 12);
    assertTrue(sky.getBlue() > sky.getRed() + .15);
    assertNotEquals(sky, pixels.getColor(w / 2, h / 2));
    var bookmark = pixels.getColor((int) (w * .54), (int) (h * .18));
    assertTrue(bookmark.getRed() > bookmark.getBlue(), "Gold bookmark on the open book");
    var glass = pixels.getColor(w / 2, (int) (h * .79));
    assertTrue(glass.getBlue() > glass.getRed());
  }

  private static void assertGlassSubmenu(Canvas canvas) {
    int w = (int) canvas.getWidth(), h = (int) canvas.getHeight();
    var pixels = canvas.snapshot(null, null).getPixelReader();
    var glass = pixels.getColor(w * 97 / 100, h / 2);
    assertTrue(glass.getBlue() > glass.getRed(), "Submenu glass has a blue tint");
    assertNotEquals(glass, pixels.getColor(2, h / 2), "Panel surface is distinct from the margin");
  }

  private static void verifyTitleDock(MenuRenderer renderer, MainMenuScene menu, int width, int height) {
    Map<String, Rectangle2D> cards = new HashMap<>();
    renderer.setRenderedBoundsListener((id, x, y, w, h, ox, oy, spaceW, spaceH) ->
        cards.put(id, new Rectangle2D(x, y, w, h)));
    renderer.renderMainMenu(menu, width, height);
    assertEquals(Set.of("new_game", "continue", "settings", "quit"), cards.keySet());
    double previousRight = 0;
    for (int i = 0; i < menu.getItemCount(); i++) {
      var card = cards.get(menu.getItem(i).id());
      assertTrue(card.getMinX() > previousRight);
      assertTrue(card.getMinY() > height * 0.62);
      assertTrue(card.getHeight() >= 75);
      assertTrue(card.getMaxX() < width && card.getMaxY() < height);
      assertEquals(i, renderer.getHoverIndexForMainMenu(menu, width, height,
          card.getMinX() + card.getWidth() / 2, card.getMinY() + card.getHeight() / 2));
      previousRight = card.getMaxX();
    }
  }

  private void verifyMapView(VnScene hub) throws Exception {
    var window = FxToolkit.runFx(() -> {
      var map = new VnTopicMapView(() -> {});
      var stage = new Stage();
      stage.setScene(new javafx.scene.Scene(map, 1280, 720));
      stage.show();
      map.sync(hub, project.toFile());
      return stage;
    });
    try {
      FxToolkit.runFx(() -> {
        var view = window.getScene().getRoot();
        view.applyCss();
        view.layout();
        assertEquals(19, view.lookupAll(".topic-map-branch").size());
        assertEquals(38, view.lookupAll(".topic-map-group").size());
        assertEquals(12, view.lookupAll(".topic-map-section").size());
        assertEquals(100, view.lookupAll(".topic-map-lesson").size());
        assertEquals(169, view.lookupAll(".topic-map-tinted").size());
        assertEquals(6, view.lookupAll(".topic-map-branch").stream()
            .map(javafx.scene.Node::getStyle).distinct().count());
        for (String level : List.of(".topic-map-branch", ".topic-map-group", ".topic-map-section", ".topic-map-lesson")) {
          for (var node : view.lookupAll(level)) {
            var card = (javafx.scene.control.Button) node;
            if (level.equals(".topic-map-branch")) assertNotNull(card.getGraphic(), card.getText());
            assertFalse(card.isTextTruncated(), card.getText());
          }
        }
        var focused = assertInstanceOf(javafx.scene.control.Button.class, window.getScene().getFocusOwner());
        assertEquals("Dialogue and timing", focused.getText());
        var directory = System.getenv("JVN_TUTORIAL_QA_DIR");
        if (directory != null) ImageIO.write(SwingFXUtils.fromFXImage(view.snapshot(null, null), null),
            "png", Path.of(directory, "board.png").toFile());
        var index = view.lookupAll(".button").stream().filter(n -> n instanceof javafx.scene.control.Button b
            && "All branches".equals(b.getText())).findFirst().orElseThrow();
        ((javafx.scene.control.Button) index).fire();
        view.applyCss();
        view.layout();
        var tiles = view.lookupAll(".topic-map-index");
        assertEquals(19, tiles.size());
        for (var node : tiles) {
          var tile = (javafx.scene.control.Button) node;
          assertInstanceOf(javafx.scene.image.ImageView.class, tile.getGraphic());
          assertFalse(tile.isTextTruncated(), tile.getText());
        }
        if (directory != null) ImageIO.write(SwingFXUtils.fromFXImage(view.snapshot(null, null), null),
            "png", Path.of(directory, "overview.png").toFile());
        var workshop = tiles.stream().map(javafx.scene.control.Button.class::cast)
            .filter(tile -> tile.getText().startsWith("Animation workshop")).findFirst().orElseThrow();
        workshop.fire();
        view.applyCss();
        view.layout();
        var branch = assertInstanceOf(javafx.scene.control.Button.class, window.getScene().getFocusOwner());
        assertEquals("Animation workshop", branch.getText());
        if (directory != null) ImageIO.write(SwingFXUtils.fromFXImage(view.snapshot(null, null), null),
            "png", Path.of(directory, "workshop.png").toFile());
        assertEquals(100, view.lookupAll(".topic-map-lesson").size());
        return null;
      });
    } finally {
      FxToolkit.runFx(window::close);
    }
  }

  /** Skip past a full queue without ever asking for the first four poses again. */
  private void verifyJuniperDrawings(VnScene scene) throws Exception {
    var effect = CharacterImageEffect.from(scene.getState().getVariables(), "juniper");
    var previous = ImageEffects.registry();
    try (var host = PluginHost.builder(PluginEnvironment.RUNTIME).userDataDirectory(parent.resolve("plugins")).build()) {
      host.addBundled(new PikupikuPlugin());
      host.start();
      ImageEffects.install(host.registries().imageEffects());
      assertTrue(ImageEffects.registry().find(effect.id()).isPresent());
      List<Image> sprites = new ArrayList<>();
      for (String pose : List.of("welcome", "thoughtful", "surprised", "happy", "happy_close")) {
        String file = scene.getScenario().getCharacter("juniper").getExpressionPath(pose);
        sprites.add(new Image(project.resolve(file).toUri().toString()));
      }
      var cache = new FxImageEffectCache();
      try {
        FxToolkit.runFx(() -> {
          for (Image sprite : sprites) cache.frame(sprite, effect.id(), effect.parameters(), 0);
        });
        Image last = sprites.getLast();
        long limit = System.nanoTime() + 5_000_000_000L;
        Image first;
        do {
          first = FxToolkit.runFx(() -> cache.frame(last, effect.id(), effect.parameters(), 0));
          if (first != last) break;
          Thread.sleep(10);
        } while (System.nanoTime() < limit);
        assertNotSame(last, first, "A skipped pose must not block later expressions");
        Image second = FxToolkit.runFx(() -> cache.frame(last, effect.id(), effect.parameters(), 167));
        Image third = FxToolkit.runFx(() -> cache.frame(last, effect.id(), effect.parameters(), 334));
        Image drawing = first;
        FxToolkit.runFx(() -> {
          int[] source = FxImageEffectCache.copyPixels(last).pixels();
          int[] ink = FxImageEffectCache.copyPixels(drawing).pixels();
          assertEquals(source.length, ink.length);
          for (int i = 0; i < ink.length; i++) {
            if ((ink[i] >>> 24) != (source[i] >>> 24)) fail("Line boil moved Juniper's silhouette at " + i);
          }
          assertFalse(Arrays.equals(ink, FxImageEffectCache.copyPixels(second).pixels()));
          assertFalse(Arrays.equals(ink, FxImageEffectCache.copyPixels(third).pixels()));
        });
        assertNotSame(second, third);
        assertSame(first, FxToolkit.runFx(() -> cache.frame(last, effect.id(), effect.parameters(), 500)));
        assertSame(last, FxToolkit.runFx(() -> cache.frame(last, "", Map.of(), 500)));
      } finally {
        FxToolkit.runFx(cache::close);
      }
    } finally {
      ImageEffects.install(previous);
    }
  }

  private void verifySourcePanels() throws Exception {
    var assets = new AssetCatalog();
    for (String panel : List.of("tutorial_code", "tutorial_workshop")) {
      var result = VnReactiveScreenLoader.load(assets, panel);
      assertTrue(result.diagnostics().isEmpty());
      var node = result.screen().facet().nodes().getFirst();
      assertEquals(VnFacetSpec.Type.CODE, node.type());
      assertEquals("${tutorial_source}", node.source());
      assertEquals("${tutorial_excerpt}", node.region());
    }
    var languages = new HashSet<com.jvn.core.script.SyntaxRules>();
    var scripts = new ArrayList<>(TutorialCatalog.LESSONS.stream().map(TutorialCatalog.Lesson::path).toList());
    scripts.add("scripts/story/tutorial_hub.vns");
    for (String script : scripts) {
      String source = null;
      for (String line : Files.readAllLines(project.resolve(script))) {
        if (line.startsWith("[set tutorial_source ")) source = line.substring(21, line.length() - 1);
        if (!line.startsWith("[set tutorial_excerpt ")) continue;
        String region = line.substring(22, line.length() - 1);
        var excerpt = FacetCodeExcerpt.load(assets, source, region);
        assertFalse(excerpt.lines().isEmpty(), script + " " + region);
        var file = Files.readAllLines(project.resolve(source));
        assertEquals(file.subList(excerpt.firstLine() - 1, excerpt.firstLine() - 1 + excerpt.lines().size()),
            excerpt.lines(), script);
        languages.add(excerpt.syntax());
      }
    }
    assertEquals(Set.of(com.jvn.core.script.SyntaxRules.values()), languages);
    var binding = FacetCodeExcerpt.load(assets, "config/facets/tutorial_card.facet", "bar");
    assertTrue(binding.lines().contains("node.energy.value=${example_progress}"));
  }

  private static VnScene open(VnScenarioLoader loader, String path, Map<String, Object> variables) throws Exception {
    var scene = new VnScene(loader.load(path));
    scene.getState().setSourceScriptName(path);
    scene.setInterop(new DefaultVnInterop());
    scene.getState().getVariables().putAll(variables);
    scene.onEnter();
    return scene;
  }

  private static void assertJuniperMotion(VnScene scene, boolean enabled) {
    var effect = CharacterImageEffect.from(scene.getState().getVariables(), "juniper");
    assertEquals(enabled ? "pikupiku.lineboil" : "", effect.id(), scene.getScenario().getId());
    if (enabled) {
      assertEquals(3.0, effect.parameters().get("frames"));
      assertEquals(6.0, effect.parameters().get("fps"));
    }
  }

  private static void assertJuniper(VnScene scene, String expression) {
    var state = scene.getState();
    assertEquals("Juniper", state.getCurrentNode().getDialogue().getSpeakerName());
    assertNotNull(state.getCharacterPosition("juniper"));
    assertEquals(1, state.getVisibleCharacters().size());
    assertEquals(expression, state.getVisibleCharacters().values().iterator().next().getExpression());
    assertEquals("assets/tutorial/juniper_" + expression + ".png",
        scene.getScenario().getCharacter("juniper").getExpressionPath(expression));
  }

  private static void goToChoice(VnScene scene, String target, String description) {
    for (int tick = 0; tick < 60; tick++) {
      var node = scene.getState().getCurrentNode();
      assertNotNull(node, description + " ended before " + target);
      if (node.getType() == VnNodeType.CHOICE) {
        if (node.getChoices().stream().anyMatch(c -> target.equals(c.getTargetLabel()))) return;
        pick(scene, node.getChoices().stream().anyMatch(c -> "branch_a".equals(c.getTargetLabel())) ? "branch_a" : "check");
      } else if (node.getType() == VnNodeType.DIALOGUE) {
        scene.advance();
      } else {
        scene.update(1000);
      }
    }
    fail(description + " did not reach " + target);
  }

  private static void pick(VnScene scene, String target) {
    var choices = scene.getState().getCurrentNode().getChoices();
    for (int i = 0; i < choices.size(); i++) {
      if (target.equals(choices.get(i).getTargetLabel())) { scene.selectChoice(i); return; }
    }
    fail("No choice leads to " + target);
  }

  private void recordMovement(VnScene scene) throws Exception {
    var canvas = FxToolkit.runFx(() -> new Canvas(960, 540));
    var renderer = FxToolkit.runFx(() -> {
      var view = new VnRenderer(canvas.getGraphicsContext2D());
      view.setProjectRoot(project.toFile());
      view.render(scene.getState(), scene.getScenario(), 960, 540);
      return view;
    });
    try {
      Thread.sleep(300);
      FxToolkit.runFx(() -> {
        for (int f = 0; f < 60; f++) {
          if (f == 32) scene.advance();
          scene.update(40);
          scene.getState().setTextRevealProgress(Integer.MAX_VALUE);
          renderer.updateAnimation(40);
          renderer.render(scene.getState(), scene.getScenario(), 960, 540);
          save(canvas, String.format(Locale.ROOT, "motion-%02d", f));
        }
        return null;
      });
    } finally { FxToolkit.runFx(renderer::dispose); }
  }

  private void capture(VnScene scene, String name) throws Exception {
    var canvas = FxToolkit.runFx(() -> new Canvas(1280, 720));
    var renderer = FxToolkit.runFx(() -> {
      var view = new VnRenderer(canvas.getGraphicsContext2D());
      view.setProjectRoot(project.toFile());
      scene.getState().setTextRevealProgress(Integer.MAX_VALUE);
      view.render(scene.getState(), scene.getScenario(), 1280, 720);
      return view;
    });
    try {
      // JavaFX decodes backgrounds asynchronously and fades dialogue on wall-clock time.
      long limit = System.nanoTime() + 4_000_000_000L;
      long readyAfter = System.nanoTime() + 260_000_000L;
      boolean ready;
      do {
        Thread.sleep(30);
        ready = FxToolkit.runFx(() -> {
          renderer.render(scene.getState(), scene.getScenario(), 1280, 720);
          int pixel = canvas.snapshot(null, null).getPixelReader().getArgb(1100, 30);
          return (pixel & 0xFFFFFF) > 0x101010;
        });
      } while ((!ready || System.nanoTime() < readyAfter) && System.nanoTime() < limit);
      assertTrue(ready, "Background failed to render at " + name);
      FxToolkit.runFx(() -> { save(canvas, name); return null; });
    } finally { FxToolkit.runFx(renderer::dispose); }
  }

  private static void save(Canvas canvas, String name) throws Exception {
    String destination = System.getenv("JVN_TUTORIAL_QA_DIR");
    if (destination == null || destination.isBlank()) return;
    Path root = Files.createDirectories(Path.of(destination));
    ImageIO.write(SwingFXUtils.fromFXImage(canvas.snapshot(null, null), null), "png", root.resolve(name + ".png").toFile());
  }
  private static Object field(Object target, String name) throws Exception {
    Field field = target.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(target);
  }

  /** Characters drawn outside the tile they occupy look like they walk into walls. */
  private static void verifyMapCharactersStartInsideTheirTile(Path project) throws Exception {
    for (String jes : List.of("tile_world", "trigger_lab", "ai_lab")) {
      var scene = JesLoader.load(Files.readString(project.resolve("scripts/scenes/" + jes + ".jes")));
      for (String name : jes.equals("ai_lab") ? List.of("hero", "follower") : List.of("hero")) {
        var character = (com.jvn.core.scene2d.CharacterEntity2D) scene.find(name);
        assertFalse(scene.isWorldBlocked(character.getX(), character.getY()), jes + ":" + name);
        double[] offset = new double[2];
        var recorder = (com.jvn.core.scene2d.Blitter2D) java.lang.reflect.Proxy.newProxyInstance(
            GuidedTutorialIntegrationTest.class.getClassLoader(),
            new Class<?>[] {com.jvn.core.scene2d.Blitter2D.class}, (proxy, method, args) -> {
              if (method.getName().equals("drawImageRegion")) {
                offset[0] = (double) args[5];
                offset[1] = (double) args[6];
              }
              return null;
            });
        character.render(recorder);
        double left = character.getX() + offset[0];
        double top = character.getY() + offset[1];
        assertEquals(8, left % 48, 0.001, jes + ":" + name);
        assertEquals(8, top % 48, 0.001, jes + ":" + name);
      }
    }
  }
}
