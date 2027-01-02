package com.jvn.editor.ui;

import com.jvn.branding.EngineBranding;
import com.jvn.editor.ui.AssetAutoLabelService.AssetKind;
import com.jvn.editor.ui.AssetAutoLabelService.LabelStatus;
import com.jvn.fx.menu.MenuTheme;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Writes the files of the guided tutorial into a new project: lessons, pictures, sounds, scenes and menus. They
 * are copied from the editor's resources and replace files of the same name. {@link NewProjectWizard} creates
 * the project first.
 */
final class GuidedTutorial {
  static final String LESSON_MUSIC = "assets/tutorial/paper-boats-at-dusk.mp3";
  private static final List<String> CATEGORIES = List.of(
      "writing", "cast", "soundstage", "typography", "console", "testing", "author", "labs", "worlds", "reuse",
      "java-dock", "team", "preferences", "extensions", "internals", "shipping", "scene-builder", "motion", "production");
  private static final String CATEGORY_DIR = "assets/tutorial/categories/";
  private static final List<String> MENU_CUES = List.of("move", "confirm", "back", "adjust");

  private static final String ROOT = "/com/jvn/editor/templates/new-project/";
  private GuidedTutorial() {}

  static void installGameIcon(Path root) throws IOException, InterruptedException {
    copyResource(root, TutorialProject.ICON, "packaging/icon.svg");
    Path png = root.resolve("packaging/icon-source.png");
    copyResource(root, TutorialProject.PAINTING, "packaging/icon-source.png");
    GamePackageIconService.install(png.toFile(), root.toFile(), "linux");
    Files.createDirectories(root.resolve("config/release"));
    Files.writeString(root.resolve("config/release/jvn-release.properties"),
        "profile.default.icon=packaging/icon.png\n");
  }

  /**
   * Copies the lessons and their artwork, crops the portrait for the topic map and
   * registers the assets.
   *
   * @param root folder of the project
   * @throws IOException if a resource is missing or a file can't be written
   */
  static void installContent(Path root) throws IOException {
    copy(root, "guided-tutorial/characters.vns", "scripts/definitions/characters.vns");
    copyCourse(root, "scripts/definitions/juniper_motion.vns");
    copy(root, "assets/tutorial/dusk.stagepreset", "scripts/definitions/dusk.stagepreset");
    copy(root, "guided-tutorial/collider.jes", "scripts/scenes/collider.jes");
    copy(root, "guided-tutorial/panel.jes", "scripts/scenes/panel.jes");
    copy(root, "guided-tutorial/widgets.jes", "scripts/scenes/widgets.jes");
    copy(root, "guided-tutorial/camera.jes", "scripts/scenes/camera.jes");
    for (String scene : List.of("tile_world", "physics_lab", "ai_lab", "inventory_lab", "input_lab", "return_lab", "trigger_lab", "parallel_lab",
        "postcard", "motion_plate", "lantern", "sparks")) {
      copy(root, "guided-tutorial/" + scene + ".jes", "scripts/scenes/" + scene + ".jes");
    }
    for (String file : List.of("tiles.png", "player.png", "npc.png", "floor.csv", "walls.csv", "checkpoint.csv",
        "lantern-strip.png", "card-base.png", "card-mark.png", "card-dot.png")) {
      copy(root, "guided-tutorial/lab-assets/" + file, "assets/tutorial/labs/" + file);
    }
    for (String file : List.of("white.png", "lakeside.png", "welcome.wav", "CaveatBrush-Regular.ttf", "CaveatBrush-OFL.txt",
        "juniper_welcome.png", "juniper_happy.png", "juniper_thoughtful.png", "juniper_surprised.png",
        "juniper_welcome_close.png", "juniper_happy_close.png", "juniper_thoughtful_close.png", "juniper_surprised_close.png")) {
      String path = "assets/tutorial/" + file;
      copy(root, path, path);
    }
    for (String cue : MENU_CUES) {
      String path = "assets/tutorial/ui-" + cue + ".wav";
      copy(root, path, path);
    }
    copyResource(root, "/" + MenuTheme.TUTORIAL_GUIDEBOOK, MenuTheme.TUTORIAL_GUIDEBOOK);
    for (String path : List.of(MenuTheme.AUTUMN_ART, MenuTheme.AUTUMN_MUSIC, LESSON_MUSIC,
        "assets/tutorial/GroveLight.ttf", "assets/tutorial/LeafNote.ttf")) {
      copy(root, path, path);
    }
    for (String id : List.of("new_game", "continue", "settings", "quit")) {
      String path = MenuTheme.tutorialAeroIcon(id);
      copyResource(root, "/" + path, path);
    }
    copyCourse(root, "config/ui/tutorial-topics.properties");
    for (String category : CATEGORIES) {
      String path = CATEGORY_DIR + category + ".png";
      copy(root, path, path);
    }
    copyResource(root, "/assets/tutorial/icons/NOTICE.txt", "assets/tutorial/icons/NOTICE.txt");
    for (String notice : List.of("Simjot-LICENSE.txt", "Simjot-Icon-LICENSE.md")) {
      String path = "assets/tutorial/icons/" + notice;
      copyResource(root, "/" + path, path);
    }
    Path portrait = root.resolve("assets/tutorial/juniper_welcome_close.png");
    var image = javax.imageio.ImageIO.read(portrait.toFile());
    int size = Math.min(image.getWidth(), image.getHeight());
    javax.imageio.ImageIO.write(image.getSubimage((image.getWidth() - size) / 2, 0, size, size),
        "png", root.resolve("assets/tutorial/juniper_portrait.png").toFile());
    copyResource(root, TutorialProject.PAINTING, "assets/icon.png");
    for (String path : List.of("config/facets/tutorial_card.facet", "config/phone/phone.properties"))
      copy(root, path, path);
    copyCourse(root, "config/facets/tutorial_code.facet");
    copyCourse(root, "config/facets/tutorial_workshop.facet");
    copyCourse(root, "scripts/story/tutorial_hub.vns");
    copyCourse(root, "scripts/tutorial/README.md");
    copy(root, "guided-tutorial/engine-reference.html", "assets/tutorial/engine-reference.html");
    copyCourse(root, "scripts/tutorial/workbench.txt");
    copyCourse(root, "scripts/tutorial/examples/GlassDockBar.java");
    for (var lesson : TutorialCatalog.LESSONS) copyCourse(root, lesson.path());
    registerAssets(root);
  }

  // Room, Juniper poses and card layers have script declarations. Record the remaining
  // bundled files as metadata without generating any additional VNS commands.
  /**
   * Saves labels for the assets that no script declares, so that the asset list doesn't ask the user to review
   * them. Existing labels are kept.
   */
  private static void registerAssets(Path root) throws IOException {
    var registry = new AssetLabelRegistry();
    var saved = registry.load(root);
    var entries = new LinkedHashMap<>(saved.entries());
    String now = Instant.now().toString();
    class Labels {
      void add(String path, AssetKind kind, String label) {
        entries.putIfAbsent(path, new AssetLabelRegistry.Entry(
            kind, "", "tutorial_" + label, LabelStatus.LABELED, 1.0, "Bundled tutorial asset", now));
      }
    }
    var labels = new Labels();
    labels.add("assets/icon.png", AssetKind.PROJECT_ICON, "icon");
    labels.add("assets/tutorial/juniper_portrait.png", AssetKind.UI, "juniper_portrait");
    labels.add(MenuTheme.TUTORIAL_GUIDEBOOK, AssetKind.UI, "guidebook");
    labels.add(MenuTheme.AUTUMN_MUSIC, AssetKind.MUSIC, "title_music");
    for (String category : CATEGORIES) {
      labels.add(CATEGORY_DIR + category + ".png", AssetKind.UI, "category_" + category.replace('-', '_'));
    }
    labels.add(LESSON_MUSIC, AssetKind.MUSIC, "lesson_music");
    labels.add(MenuTheme.AUTUMN_ART, AssetKind.UI, "autumn_hill");
    labels.add("assets/tutorial/GroveLight.ttf", AssetKind.FONT, "grove_light");
    labels.add("assets/tutorial/LeafNote.ttf", AssetKind.FONT, "leaf_note");
    labels.add("assets/tutorial/welcome.wav", AssetKind.SOUND_EFFECT, "welcome");
    for (String cue : MENU_CUES) {
      labels.add("assets/tutorial/ui-" + cue + ".wav", AssetKind.SOUND_EFFECT, "ui_" + cue);
    }
    labels.add("assets/tutorial/CaveatBrush-Regular.ttf", AssetKind.FONT, "caveat_brush");
    for (String id : List.of("new_game", "continue", "settings", "quit")) {
      labels.add(MenuTheme.tutorialAeroIcon(id), AssetKind.UI, id + "_icon");
    }
    String labs = "assets/tutorial/labs/";
    for (String layer : List.of("floor", "walls", "checkpoint"))
      labels.add(labs + layer + ".csv", AssetKind.DATA, layer);
    for (String actor : List.of("player", "npc"))
      labels.add(labs + actor + ".png", AssetKind.CHARACTER_SPRITE, actor);
    labels.add(labs + "tiles.png", AssetKind.PROP, "tiles");
    labels.add(labs + "lantern-strip.png", AssetKind.PROP, "lantern_strip");
    registry.save(root, saved.withEntries(entries));
  }

  /** Copies a file that has the same path in the tutorial's resources as in the project. */
  private static void copyCourse(Path root, String target) throws IOException {
    copy(root, "guided-tutorial/" + target, target);
  }

  /** Copies the overview of the lessons as the project's {@code README.md}. */
  static void copyGuide(Path root) throws IOException {
    copy(root, "guided-tutorial/scripts/tutorial/README.md", "README.md");
  }

  /**
   * Gives the dialogue box, texts and menus of the project the look of the tutorial. The folders and basic
   * files must already exist.
   *
   * @param root folder of the project
   * @param height height of the game in pixels. Sizes are made for 720 and scaled from there.
   * @param menus whether the project has menu files, which are then replaced or changed as well
   * @throws IOException if a file can't be read or written
   */
  static void installPresentation(Path root, int height, boolean menus) throws IOException {
    Path dialogue = root.resolve("config/ui/dialogue.layout");
    Files.writeString(dialogue, LayoutDslTemplates.minimalMonochromeDialogueLayoutTemplate()
        .replace("dialogueTextHorizontalPadding=22\n", "# region padding\ndialogueTextHorizontalPadding=22\n# endregion\n"));
    float scale = height / 720f;
    Files.writeString(dialogue, String.format(Locale.ROOT,
        "textBoxColor=#000000B8%ntextBoxOpacity=0.72%nnameBoxColor=#000000B8%nnameTextColor=#FFFFFF%n"
            + "textBoxY=0.74%ntextBoxHeight=0.22%ndialogueTextColor=#FFFFFF%ncharacterHeightFactor=0.90%n"
            + "choiceYStart=0.10%ndialogueTextRightPadding=54%nnameBoxWidth=%d%nnameBoxHeight=%d%nnameBoxYOffset=-%d%n"
            + "nameTextBaselineOffset=%d%ndialogueTextTopPadding=%d%ndialogueTextFontSize=%d%nnameTextFontSize=%d%nchoiceFontSize=%d%nchoiceHeight=%d%n",
        Math.round(160 * scale), Math.round(32 * scale), Math.round(32 * scale), Math.round(22 * scale),
        Math.round(24 * scale), Math.max(18, Math.round(24 * scale)), Math.max(14, Math.round(18 * scale)),
        Math.max(14, Math.round(20 * scale)), Math.max(26, Math.round(39 * scale))),
        java.nio.file.StandardOpenOption.APPEND);
    Files.writeString(root.resolve("config/locales/en.properties"), "\n# region greeting\ntutorial.greeting=This line comes from the English locale file.\n# endregion\n"
            + "load.no_saves=No saved games yet.\nload.no_preview=No thumbnail\n",
        java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    if (!menus) return;
    for (String menu : List.of("save", "load")) {
      String target = "config/menu/menus/" + menu + ".menu";
      if (Files.exists(root.resolve(target))) copy(root, "guided-tutorial/" + menu + ".menu", target);
    }
    copy(root, "guided-tutorial/menu.theme", "config/menu/theme/menu.theme");
    copy(root, "guided-tutorial/main.layout", "config/menu/layouts/default.layout");
    for (String layout : List.of("settings", "slots", "submenu")) {
      copy(root, "guided-tutorial/" + layout + ".layout", "config/menu/layouts/" + layout + ".layout");
    }
    copy(root, "guided-tutorial/pause.menu", "config/menu/menus/pause.menu");
    Path registry = root.resolve("config/menu/registry/menu.registry");
    Properties menuRegistry = new Properties();
    try (var reader = Files.newBufferedReader(registry)) { menuRegistry.load(reader); }
    menuRegistry.setProperty("menus", menuRegistry.getProperty("menus") + ",pause");
    try (var writer = Files.newBufferedWriter(registry)) { menuRegistry.store(writer, "Tutorial menus"); }
    for (String style : List.of("default", "submenu", "settings", "slot", "history")) {
      copy(root, "guided-tutorial/tutorial.style", "config/menu/styles/" + style + ".style");
    }
    Path screen = root.resolve("config/menu/menus/main.menu");
    Properties properties = new Properties();
    try (var reader = Files.newBufferedReader(screen)) { properties.load(reader); }
    // The title lays out its rows and pointer targets at the current viewport size.
    properties.stringPropertyNames().stream()
        .filter(key -> key.startsWith("item.") && (
            key.endsWith(".boundsX") || key.endsWith(".boundsY")
            || key.endsWith(".boundsWidth") || key.endsWith(".boundsHeight")))
        .forEach(properties::remove);
    var items = new java.util.ArrayList<>(List.of(properties.getProperty("items").split(",")));
    items.remove("extras");
    properties.setProperty("items", String.join(",", items));
    properties.setProperty("titleText", "Tutorial");
    // Record the version the course was created for, even if a newer runtime opens it.
    properties.setProperty("subtitleText", "JVN v" + EngineBranding.version());
    properties.setProperty("item.new_game.label", "Start tutorial");
    properties.setProperty("item.continue.label", "Load game");
    properties.remove("backgroundAsset");
    properties.setProperty("hintsText", "Use the arrow keys and Enter, or click a title action");
    try (var writer = Files.newBufferedWriter(screen, StandardCharsets.UTF_8)) {
      properties.store(writer, "Tutorial");
      writer.write("\n# Optional icons for mainMenuPresentation=dock in config/menu/theme/menu.theme.\n"
          + "# A square canvas leaves room for the icon above the label. The menu action is set separately.\n");
      for (String id : items) {
        String icon = MenuTheme.tutorialAeroIcon(id);
        if (icon != null) writer.write("item." + id + ".icon=" + icon + "\n");
      }
    }
  }

  /** Copies a file from the templates for new projects. */
  private static void copy(Path root, String resource, String target) throws IOException {
    copyResource(root, ROOT + resource, target);
  }

  /**
   * Copies a resource to a path in the project and creates its folder if necessary. An existing file is
   * replaced.
   *
   * @throws IOException if the resource is missing or the file can't be written
   */
  private static void copyResource(Path root, String resource, String target) throws IOException {
    Path destination = root.resolve(target);
    Files.createDirectories(destination.getParent());
    try (InputStream stream = GuidedTutorial.class.getResourceAsStream(resource)) {
      if (stream == null) throw new IOException("Missing JVN Tutorial resource " + resource);
      Files.copy(stream, destination, StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
