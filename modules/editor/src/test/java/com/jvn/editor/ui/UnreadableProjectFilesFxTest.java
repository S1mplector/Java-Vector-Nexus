package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.jvn.core.io.PropertiesFiles;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Editing must not destroy project files that could not be read. */
@ExtendWith(FxToolkitExtension.class)
class UnreadableProjectFilesFxTest {
  @TempDir Path project;

  @AfterEach
  void closeErrorDialogs() throws Exception {
    FxToolkit.runFx(() -> {
      List.copyOf(Window.getWindows()).forEach(Window::hide);
      return null;
    });
  }

  @Test
  void assigningALayoutLeavesAMalformedMenuUntouched() throws Exception {
    String text = "titleText=Title\nbackground=C:\\users\nitems=start,quit\n";
    Path menu = Files.writeString(project.resolve("main.menu"), text);
    assertThrows(IOException.class,
        () -> LayoutEditorLauncherView.setScreenProperty(menu, "layout", "compact"));
    assertEquals(text, Files.readString(menu));
  }

  @Test
  void assigningALayoutKeepsTheOtherProperties() throws Exception {
    Path menu = Files.writeString(project.resolve("main.menu"), "titleText=Title\nlayout=old\n");
    LayoutEditorLauncherView.setScreenProperty(menu, "layout", "compact");
    assertEquals("compact", PropertiesFiles.load(menu).getProperty("layout"));
    assertEquals("Title", PropertiesFiles.load(menu).getProperty("titleText"));
  }

  @Test
  void savingAfterAnUnreadableStoryMapKeepsACopy() throws Exception {
    byte[] original = {'a', 'r', 'c', ' ', (byte) 0xE9, '\n'};
    Path map = Files.write(project.resolve("story.timeline"), original);
    FxToolkit.runFx(() -> {
      StoryTimelineView view = new StoryTimelineView();
      view.setProjectMap(project.toFile(), map.toFile());
      view.save();
      return null;
    });
    assertArrayEquals(original, Files.readAllBytes(project.resolve("story.timeline.corrupt")));
  }
}
