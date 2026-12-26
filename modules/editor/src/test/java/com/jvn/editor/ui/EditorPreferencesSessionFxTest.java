package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class EditorPreferencesSessionFxTest {
  @TempDir Path folder;
  private Path file;
  private EditorPreferencesStore store;

  @BeforeEach
  void savePreferences() throws Exception {
    file = folder.resolve("editor-preferences.properties");
    store = new EditorPreferencesStore(file);
    EditorPreferences saved = EditorPreferences.defaults();
    saved.setCodeEditorFontSize(18);
    saved.setEditorTheme(EditorPreferences.LAUNCHER_THEME_LIGHT);
    saved.setPlacement(EditorSidebarPanel.PROJECT, EditorPanelPlacement.RIGHT);
    store.save(saved);
  }

  @Test
  void automaticSavesInSafeModeLeaveTheFileAlone() throws Exception {
    String before = Files.readString(file);
    EditorPreferencesSession session = new EditorPreferencesSession(store, true);
    EditorPreferences inUse = session.initial();
    assertEquals(EditorPreferences.DEFAULT_CODE_EDITOR_FONT_SIZE, inUse.getCodeEditorFontSize());

    session.saveAutomatically(inUse);

    assertEquals(before, Files.readString(file));
  }

  @Test
  void savingTheSettingsFormInSafeModeKeepsWhatTheUserHadSaved() throws Exception {
    EditorPreferencesSession session = new EditorPreferencesSession(store, true);
    EditorPreferences inUse = session.initial();
    inUse.setPlacement(EditorSidebarPanel.PROJECT, EditorPanelPlacement.LEFT);

    FxToolkit.runFx(() -> {
      EditorSettingsView view = new EditorSettingsView(store);
      view.loadIntoForm(session.forSettingsForm(inUse));
      view.save();
      return null;
    });

    EditorPreferences saved = store.load();
    assertEquals(18, saved.getCodeEditorFontSize());
    assertEquals(EditorPreferences.LAUNCHER_THEME_LIGHT, saved.getEditorTheme());
    assertEquals(EditorPanelPlacement.RIGHT, saved.getPlacement(EditorSidebarPanel.PROJECT));
  }

  @Test
  void outsideSafeModeChangesAreSavedAndShown() throws Exception {
    EditorPreferencesSession session = new EditorPreferencesSession(store, false);
    EditorPreferences inUse = session.initial();
    assertEquals(18, inUse.getCodeEditorFontSize());
    inUse.setEditorTheme(EditorPreferences.LAUNCHER_THEME_DARK);

    session.saveAutomatically(inUse);

    assertEquals(EditorPreferences.LAUNCHER_THEME_DARK, store.load().getEditorTheme());
    assertEquals(EditorPreferences.LAUNCHER_THEME_DARK, session.forSettingsForm(inUse).getEditorTheme());
  }
}
