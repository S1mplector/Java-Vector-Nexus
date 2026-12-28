package com.jvn.core.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.ClasspathAssetManager;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.audio.AudioFacade;
import com.jvn.core.config.ApplicationConfig;
import com.jvn.core.engine.Engine;
import com.jvn.core.menu.config.MenuActionSpec;
import com.jvn.core.menu.config.MenuActionType;
import com.jvn.core.menu.config.MenuItemSpec;
import com.jvn.core.menu.config.MenuProfile;
import com.jvn.core.menu.config.MenuScreenSpec;
import com.jvn.core.scene.Scene;
import com.jvn.core.vn.DefaultVnInterop;
import com.jvn.core.vn.DemoScenario;
import com.jvn.core.vn.VnScene;
import com.jvn.core.vn.VnSettings;
import com.jvn.core.vn.save.VnSaveManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Checks that every menu quits, starts stories and opens other menus by the same rules. */
class MenuNavigationTest {
  /** The menus under test, with the id of the screen that each shows. */
  enum Menu {
    TITLE("title"), LOAD("load"), SAVE("save"), SETTINGS("settings"), PAUSE("pause");

    final String id;

    Menu(String id) { this.id = id; }
  }

  @TempDir Path project;
  private final Engine engine = new Engine(ApplicationConfig.builder().build());
  private final RecordingAudio audio = new RecordingAudio();
  private final VnScene story = new VnScene(DemoScenario.createSimpleDemo());
  private final VnSettings settings = story.getState().getSettings();
  private VnSaveManager saves;

  @BeforeEach
  void setUp() throws Exception {
    Files.createDirectories(project.resolve("scripts/story"));
    Files.writeString(project.resolve("scripts/story/route.vns"), """
        @scenario route
        @label start
        Narrator: Opening line.
        """);
    AssetCatalog.setDefaultManager(new FilesystemAssetManager(project));
    saves = new VnSaveManager(project.resolve("saves").toString());
    settings.setBgmVolume(0.3f);
    story.setAudioFacade(audio);
    engine.start();
    engine.scenes().push(story);
  }

  @AfterEach
  void restoreAssets() { AssetCatalog.setDefaultManager(new ClasspathAssetManager()); }

  @ParameterizedTest
  @EnumSource(Menu.class)
  void quitAsksFirstWhenTheGameHasAConfirmationMenu(Menu menu) {
    activate(menu, new MenuActionSpec(MenuActionType.QUIT, null), "confirm_exit");

    MainMenuScene question = assertInstanceOf(MainMenuScene.class, engine.scenes().peek());
    assertEquals("confirm_exit", question.getMenuId());
    assertSame(settings, question.getSettingsModel());
    assertSame(audio, question.getAudioFacade());
    assertTrue(engine.isStarted());
  }

  @ParameterizedTest
  @EnumSource(Menu.class)
  void quitStopsTheGameWithoutAConfirmationMenu(Menu menu) {
    activate(menu, new MenuActionSpec(MenuActionType.QUIT, null));
    assertFalse(engine.isStarted());
  }

  @ParameterizedTest
  @EnumSource(Menu.class)
  void quitStopsTheGameWhenItsTargetIsTheMenuItself(Menu menu) {
    activate(menu, new MenuActionSpec(MenuActionType.QUIT, menu.id), "confirm_exit");
    assertFalse(engine.isStarted());
  }

  @ParameterizedTest
  @EnumSource(Menu.class)
  void aFailingHandlerLeavesTheActionToTheMenu(Menu menu) {
    engine.setMenuActionHandler(context -> { throw new IllegalStateException("broken game code"); });
    activate(menu, new MenuActionSpec(MenuActionType.QUIT, null, "mod_quit"));
    assertFalse(engine.isStarted());
  }

  @ParameterizedTest
  @EnumSource(Menu.class)
  void openingAnUnknownMenuDoesNothing(Menu menu) {
    Scene opened = activate(menu, new MenuActionSpec(MenuActionType.OPEN_MENU, "missing"));
    assertSame(opened, engine.scenes().peek());
  }

  @ParameterizedTest
  @EnumSource(value = Menu.class, names = "PAUSE", mode = EnumSource.Mode.EXCLUDE)
  void aNewStoryGetsSettingsAudioAndInterop(Menu menu) {
    DefaultVnInterop interop = new DefaultVnInterop();
    engine.setVnInteropFactory(ignored -> interop);
    engine.setSharedMenuBgmPath("shared.mp3");

    activate(menu, new MenuActionSpec(MenuActionType.RUN_SCRIPT, "story/route.vns"));

    VnScene started = assertInstanceOf(VnScene.class, engine.scenes().peek());
    assertEquals("story/route.vns", started.getState().getSourceScriptName());
    assertEquals("Opening line.", started.getState().getCurrentNode().getDialogue().getText());
    assertEquals(0.3f, started.getState().getSettings().getBgmVolume());
    assertSame(audio, started.getAudioFacade());
    assertSame(interop, started.getInterop());
    assertEquals(0.3f, audio.bgmVolume);
    assertEquals("shared.mp3", audio.track);
  }

  @ParameterizedTest
  @EnumSource(value = Menu.class, names = "PAUSE", mode = EnumSource.Mode.EXCLUDE)
  void aStoryThatCannotBeLoadedShowsTheError(Menu menu) {
    activate(menu, new MenuActionSpec(MenuActionType.RUN_SCRIPT, "story/missing.vns"));

    VnScene started = assertInstanceOf(VnScene.class, engine.scenes().peek());
    assertNotNull(started.getActiveError());
    assertEquals("story/missing.vns", started.getState().getSourceScriptName());
  }

  @ParameterizedTest
  @EnumSource(value = Menu.class, names = "SETTINGS", mode = EnumSource.Mode.EXCLUDE)
  void settingsOpenWithTheSameMenusAndSettings(Menu menu) {
    activate(menu, new MenuActionSpec(MenuActionType.SETTINGS_MENU, null));

    SettingsScene opened = assertInstanceOf(SettingsScene.class, engine.scenes().peek());
    assertEquals("settings", opened.getMenuId());
    assertSame(settings, opened.model());
    assertSame(audio, opened.getAudioFacade());
  }

  @Test
  void submenusOfTheTitleScreenKeepItsMusic() {
    MainMenuScene title = (MainMenuScene) open(
        Menu.TITLE, profile(new MenuActionSpec(MenuActionType.OPEN_MENU, "extras"), "extras"));
    title.setTitleBgm("title.mp3", 0.4);
    title.activateSelected();

    MainMenuScene extras = assertInstanceOf(MainMenuScene.class, engine.scenes().peek());
    assertEquals("extras", extras.getMenuId());
    assertEquals("title.mp3", extras.getTitleBgmPath());
    assertEquals(0.4, extras.getTitleBgmVolume());
  }

  private Scene activate(Menu menu, MenuActionSpec action, String... extraScreens) {
    Scene scene = open(menu, profile(action, extraScreens));
    switch (scene) {
      case MainMenuScene title -> title.activateSelected();
      case LoadMenuScene load -> load.activateSelected();
      case SaveMenuScene save -> save.activateSelectedWithoutPrompt();
      case SettingsScene options -> options.toggleCurrent();
      case PauseMenuScene pause -> pause.activateSelected();
      default -> throw new AssertionError(scene);
    }
    return scene;
  }

  private Scene open(Menu menu, MenuProfile profile) {
    Scene scene = switch (menu) {
      case TITLE -> new MainMenuScene(engine, settings, saves, "story/route.vns", audio, menu.id, profile);
      case LOAD -> new LoadMenuScene(engine, saves, "story/route.vns", settings, audio, profile);
      case SAVE -> new SaveMenuScene(engine, saves, story, "story/route.vns", profile);
      case SETTINGS -> new SettingsScene(engine, saves, "story/route.vns", settings, audio, null, profile);
      case PAUSE -> new PauseMenuScene(engine, story, saves, "story/route.vns", audio, profile);
    };
    engine.scenes().push(scene);
    return scene;
  }

  /** Returns menus in which the first item of every screen runs the action. */
  private static MenuProfile profile(MenuActionSpec action, String... extraScreens) {
    Map<String, MenuScreenSpec> screens = new LinkedHashMap<>();
    screens.put("main", MenuProfile.defaultMainScreen());
    for (Menu menu : Menu.values()) {
      // The load and save menus look for these ids to find the action of a slot.
      String item = menu == Menu.LOAD ? "save_slot" : menu == Menu.SAVE ? "new_slot" : "item";
      screens.put(menu.id, screen(menu.id, item, action));
    }
    for (String id : extraScreens) screens.put(id, screen(id, "back", new MenuActionSpec(MenuActionType.BACK, null)));
    return new MenuProfile("main", screens,
        Map.of("default", MenuProfile.defaultLayout()), Map.of("default", MenuProfile.defaultStyle()));
  }

  private static MenuScreenSpec screen(String id, String itemId, MenuActionSpec action) {
    return new MenuScreenSpec(id, id, null, "default", "default", true, List.of(new MenuItemSpec(
        itemId, itemId, null, null, true, action, null, null, null, null, null, null, null)));
  }

  /** Remembers the music and its volume. */
  private static final class RecordingAudio implements AudioFacade {
    private String track;
    private float bgmVolume;

    @Override public void playBgm(String trackId, boolean loop) { track = trackId; }
    @Override public void stopBgm() { track = null; }
    @Override public void playSfx(String sfxId) {}
    @Override public void setBgmVolume(float volume) { bgmVolume = volume; }
  }
}
