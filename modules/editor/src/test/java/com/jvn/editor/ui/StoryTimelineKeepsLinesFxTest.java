package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class StoryTimelineKeepsLinesFxTest {
  @Test
  void savingAMapKeepsCommentsAndLinesThatCannotBeRead(@TempDir Path project) throws Exception {
    Path file = project.resolve("story.storymap");
    Files.writeString(file, """
        # Draft of the second act
        arc "A" script "a.vns" at 40.0,40.0
        lnik B -> A
        """);

    FxToolkit.runFx(() -> {
      StoryTimelineView view = new StoryTimelineView();
      view.setTimelineFile(file.toFile());
      view.save();
      return null;
    });

    assertEquals("""
        # Draft of the second act
        lnik B -> A
        arc "A" script "a.vns" at 40.0,40.0
        """, Files.readString(file));
  }
}
