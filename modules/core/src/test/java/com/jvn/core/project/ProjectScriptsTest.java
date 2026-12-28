package com.jvn.core.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.vn.VnScenarioLoader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectScriptsTest {
  @TempDir Path folder;

  @ParameterizedTest
  @ValueSource(strings = {
      "everywhere.vns", "/everywhere.vns", "scripts/everywhere.vns", "in_scripts.vns", "in_root.vns",
      "story/../in_scripts.vns", "in_scripts", "missing.vns"
  })
  void opensTheSameFileAsTheGame(String include) throws Exception {
    Path project = folder.resolve("project");
    for (String file : new String[] {
        "game/scripts/everywhere.vns", "scripts/everywhere.vns", "everywhere.vns",
        "scripts/in_scripts.vns", "in_root.vns", "scripts/story/a.vns"}) {
      write(project.resolve(file), file);
    }
    VnScenarioLoader game =
        new VnScenarioLoader(new AssetCatalog(new FilesystemAssetManager(project)), null, null);

    String expected;
    try (InputStream in = game.open(include)) {
      expected = in == null ? null : text(in);
    }
    if (expected == null) {
      assertThrows(IOException.class, () -> ProjectScripts.openInclude(project.toFile(), include));
    } else {
      try (InputStream in = ProjectScripts.openInclude(project.toFile(), include)) {
        assertEquals(expected, text(in));
      }
    }
  }

  @Test
  void doesNotOpenFilesOutsideTheProject() throws Exception {
    Path project = Files.createDirectories(folder.resolve("project"));
    Path outside = write(folder.resolve("outside.vns"), "secret");
    for (String path : new String[] {"../outside.vns", "../../outside.vns", outside.toString(), "", null}) {
      assertThrows(IOException.class, () -> ProjectScripts.openInclude(project.toFile(), path), path);
    }
    assertThrows(IOException.class, () -> ProjectScripts.openInclude(null, "outside.vns"));
  }

  @Test
  void findsTheProjectAndNameOfAScript() {
    File project = folder.toFile();
    File script = folder.resolve("scripts/story/a.vns").toFile();
    File loose = folder.resolve("loose.vns").toFile();

    assertEquals(project, ProjectScripts.rootFor(null, script));
    assertEquals(project, ProjectScripts.rootFor(null, loose));
    assertEquals(loose, ProjectScripts.rootFor(loose, script), "The open project comes first");
    assertNull(ProjectScripts.rootFor(null, null));
    assertNull(ProjectScripts.inferRoot(loose));

    assertEquals("story/a.vns", ProjectScripts.nameOf(project, script));
    assertEquals("loose.vns", ProjectScripts.nameOf(project, loose));
    assertEquals("a.vns", ProjectScripts.nameOf(null, script));
    assertEquals("loose.vns", ProjectScripts.nameOf(folder.resolve("other").toFile(), loose));
  }

  private static Path write(Path file, String text) throws IOException {
    Files.createDirectories(file.getParent());
    return Files.writeString(file, text);
  }

  private static String text(InputStream in) throws IOException {
    return new String(in.readAllBytes(), StandardCharsets.UTF_8);
  }
}
