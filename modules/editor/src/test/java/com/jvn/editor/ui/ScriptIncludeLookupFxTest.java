package com.jvn.editor.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jvn.core.assets.AssetCatalog;
import com.jvn.core.assets.FilesystemAssetManager;
import com.jvn.core.project.ProjectDependencyValidator;
import com.jvn.core.vn.VnScenarioLoader;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks that the editor finds an included script exactly when the game finds it. */
@ExtendWith(FxToolkitExtension.class)
class ScriptIncludeLookupFxTest {
  @TempDir Path project;

  @BeforeEach
  void writeSharedScripts() throws IOException {
    write("scripts/common/characters.vns", "@character hero \"Aria\"\n@include names.vns\n");
    write("scripts/common/names.vns", "@character guide \"Guide\"\n");
    write("scripts/story/local.vns", "@character local \"Local\"\n");
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "common/characters.vns",
      "/common/characters.vns",
      "../common/characters.vns",
      "scripts/common/characters.vns",
      "local.vns",
      "common/characters",
      "missing.vns"
  })
  void everyPartOfTheEditorAgreesWithTheGame(String include) throws Exception {
    String source = "@scenario story\n@include " + include + "\n@label start\nNarrator: Hi.\n[end]\n";
    Path script = write("scripts/story/prologue.vns", source);
    boolean game = gameLoads();

    Map<String, Boolean> expected = new LinkedHashMap<>();
    Map<String, Boolean> actual = new LinkedHashMap<>();
    actual.put("diagnostics", VnsScriptAnalyzer.analyze(source, project.toFile(), script.toFile()).diagnostics()
        .stream().noneMatch(problem -> "parse_error".equals(problem.kind())));
    actual.put("project check", ProjectDependencyValidator.inspect(project).findings()
        .stream().noneMatch(issue -> issue.message().startsWith("VNS parse failed")));
    actual.put("preview", previewRuns(script));
    actual.put("storyboard", storyboardRuns(source));
    actual.keySet().forEach(part -> expected.put(part, game));

    assertEquals(expected, actual, "The game " + (game ? "finds " : "does not find ") + include);
  }

  private boolean gameLoads() {
    try {
      new VnScenarioLoader(new AssetCatalog(new FilesystemAssetManager(project)), null, null)
          .load("story/prologue.vns");
      return true;
    } catch (IOException missing) {
      return false;
    }
  }

  private boolean previewRuns(Path script) throws Exception {
    AtomicReference<String> status = new AtomicReference<>("");
    FxToolkit.runFx(() -> {
      FileEditorTab tab = new FileEditorTab(script.toFile());
      try {
        tab.setProjectRoot(project.toFile());
        tab.setOnStatus(status::set);
        tab.runFromLabel(null);
      } finally {
        tab.dispose();
      }
      return null;
    });
    return status.get().startsWith("Run from label");
  }

  private boolean storyboardRuns(String source) throws Exception {
    return FxToolkit.runFx(() -> {
      VnPreviewView preview = new VnPreviewView();
      preview.setProjectRoot(project.toFile());
      try {
        preview.navigateToStoryboardLine(source, "story/prologue.vns", 4);
        return true;
      } catch (IOException missing) {
        return false;
      }
    });
  }

  private Path write(String path, String text) throws IOException {
    Path file = project.resolve(path);
    Files.createDirectories(file.getParent());
    return Files.writeString(file, text);
  }
}
