package com.jvn.editor.ui;

import com.jvn.branding.SvgRasterizer;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;

/** The bundled course has its own release history, independent of recent projects and file timestamps. */
final class TutorialProject {
  static final String VERSION = "0.13.0";
  static final LocalDate PUBLISHED = LocalDate.of(2027, 1, 2);
  static final String ID = "jvn-guided-tutorial-" + VERSION.replace('.', '-');
  static final String ICON = "/com/jvn/editor/templates/new-project/guided-tutorial/tutorial.svg";

  private TutorialProject() {}

  static Path location() {
    return Path.of(System.getProperty("user.home"), "JVN Projects", "Tutorial-" + VERSION);
  }

  static Button button(Consumer<File> open) {
    String date = PUBLISHED.format(DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH));
    Button button = new Button("Tutorial   v" + VERSION + "\nPublished " + date);
    button.setId("pinned-tutorial");
    button.setMaxWidth(Double.MAX_VALUE);
    button.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
    button.setGraphicTextGap(9);
    button.setTooltip(new Tooltip("Open Juniper’s editable Tutorial in " + location()));
    try (var svg = TutorialProject.class.getResourceAsStream(ICON)) {
      if (svg != null) {
        var image = new ImageView(SwingFXUtils.toFXImage(SvgRasterizer.render(svg, 96), null));
        image.setFitWidth(34);
        image.setFitHeight(34);
        button.setGraphic(image);
      }
    } catch (IOException ex) {
      java.util.logging.Logger.getLogger(TutorialProject.class.getName()).warning(ex.toString());
    }
    button.setOnAction(event -> {
      File project;
      try {
        project = prepare(location()).toFile();
      } catch (Exception ex) {
        EditorDialogs.error(button.getScene().getWindow(), "Could not open the Tutorial", ex.getMessage());
        return;
      }
      open.accept(project);
    });
    return button;
  }

  // Only publish the directory once all lessons and assets are in place.
  static Path prepare(Path target) throws Exception {
    if (Files.exists(target)) {
      Properties manifest = new Properties();
      Path file = target.resolve("jvn.project");
      if (Files.isRegularFile(file)) {
        try (var input = Files.newInputStream(file)) { manifest.load(input); }
      }
      if (!ID.equals(manifest.getProperty("id"))) {
        throw new IOException("Another folder already uses " + target + ". Move it or create a separate Tutorial with New Project.");
      }
      return target;
    }
    Files.createDirectories(target.getParent());
    Path staging = Files.createTempDirectory(target.getParent(), ".tutorial-");
    try {
      NewProjectWizard.writeTutorial(staging.toFile());
      return Files.move(staging, target);
    } catch (Exception failure) {
      try {
        NewProjectWizard.deleteDirectoryRecursively(staging);
      } catch (Exception cleanup) {
        failure.addSuppressed(cleanup);
      }
      throw failure;
    }
  }
}
