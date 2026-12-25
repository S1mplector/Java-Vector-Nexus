package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.jvn.editor.runtime.RuntimeGradleOptions;
import com.jvn.editor.runtime.RuntimeGradleOptionsStore;
import com.jvn.editor.vcs.GitVcsService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingConsumer;
import org.junit.jupiter.api.io.TempDir;

/**
 * A second hard link to the old file keeps its contents only when a save replaces the file. A save
 * that writes over the file, and so could leave it half written, changes the link as well.
 */
class EditorSafeSaveTest {
  private static final String OLD = "# old contents\n";

  @TempDir Path root;

  @Test
  void editorPreferencesAreReplaced() throws Throwable {
    assertReplaced("editor.properties",
        file -> new EditorPreferencesStore(file).save(EditorPreferences.defaults()));
  }

  @Test
  void runtimeGradleOptionsAreReplaced() throws Throwable {
    assertReplaced("gradle.properties",
        file -> new RuntimeGradleOptionsStore(file).save(RuntimeGradleOptions.fastDefaults()));
  }

  @Test
  void releaseConfigIsReplaced() throws Throwable {
    assertReplaced("release.properties",
        file -> GameBuildPublisherView.updateReleaseConfigProperty(file.toFile(), "profile.release.icon", "a.png"));
    assertEquals(List.of("# old contents", "", "profile.release.icon=a.png"),
        Files.readAllLines(root.resolve("release.properties")));
  }

  @Test
  void gitIgnoreIsReplaced() throws Throwable {
    assertReplaced(".gitignore", file -> new GitVcsService().installDefaultTrackingFiles(root.toFile()));
  }

  @Test
  void timelineFoldsAreReplaced() throws Throwable {
    Files.createDirectories(root.resolve("config/editor"));
    assertReplaced("config/editor/timeline-folds.properties",
        file -> VnsFoldStateStore.load(root.toFile()).save());
  }

  private void assertReplaced(String name, ThrowingConsumer<Path> save) throws Throwable {
    Path file = Files.writeString(root.resolve(name), OLD);
    Path link = Files.createLink(root.resolve(name + ".link"), file);
    save.accept(file);
    assertNotEquals(OLD, Files.readString(file));
    assertEquals(OLD, Files.readString(link));
  }
}
