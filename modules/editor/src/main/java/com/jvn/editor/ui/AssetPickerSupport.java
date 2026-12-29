package com.jvn.editor.ui;

import java.io.File;
import java.util.List;
import java.util.function.Function;

import javafx.scene.control.TextField;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.stage.FileChooser;

/** Helpers for fields in which the user chooses an asset, shared by the visual editors. */
final class AssetPickerSupport {
  private AssetPickerSupport() {
  }

  /**
   * Sets the file types that a file dialog offers, starting with all common assets. A {@code null} dialog is
   * ignored.
   */
  static void addAssetFilters(FileChooser chooser) {
    if (chooser == null) return;
    chooser.getExtensionFilters().setAll(
        new FileChooser.ExtensionFilter(
            "Common Assets",
            "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.webp", "*.svg",
            "*.ogg", "*.mp3", "*.wav", "*.flac", "*.m4a",
            "*.mp4", "*.webm", "*.mov",
            "*.ttf", "*.otf",
            "*.json", "*.txt", "*.layout", "*.style", "*.menu", "*.vns"),
        new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif", "*.webp", "*.svg"),
        new FileChooser.ExtensionFilter("Audio", "*.ogg", "*.mp3", "*.wav", "*.flac", "*.m4a"),
        new FileChooser.ExtensionFilter("Video", "*.mp4", "*.webm", "*.mov"),
        new FileChooser.ExtensionFilter("Fonts", "*.ttf", "*.otf"),
        new FileChooser.ExtensionFilter("All Files", "*.*"));
  }

  /**
   * Lets the user drop a file on a text field. Only the first of several files is used.
   *
   * @param field the field; {@code null} is ignored
   * @param toRelativePath turns the file into the text for the field, for example by importing it. If it
   *     returns {@code null} or a blank text, the field stays unchanged.
   */
  static void installAssetDrop(TextField field, Function<File, String> toRelativePath) {
    if (field == null || toRelativePath == null) return;
    field.setPromptText("Drop an asset here or use browse/import");

    field.setOnDragOver(event -> {
      Dragboard db = event.getDragboard();
      if (db.hasFiles()) {
        event.acceptTransferModes(TransferMode.COPY);
      }
      event.consume();
    });
    field.setOnDragEntered(event -> {
      if (event.getDragboard().hasFiles() && !field.getStyleClass().contains("asset-drop-active")) {
        field.getStyleClass().add("asset-drop-active");
      }
      event.consume();
    });
    field.setOnDragExited(event -> {
      field.getStyleClass().remove("asset-drop-active");
      event.consume();
    });
    field.setOnDragDropped(event -> {
      boolean success = false;
      List<File> files = event.getDragboard().getFiles();
      if (files != null && !files.isEmpty()) {
        String mapped = toRelativePath.apply(files.get(0));
        if (mapped != null && !mapped.isBlank()) {
          field.setText(mapped);
          success = true;
        }
      }
      field.getStyleClass().remove("asset-drop-active");
      event.setDropCompleted(success);
      event.consume();
    });
  }

  /**
   * Shows a file in the file manager of the system.
   *
   * @return whether that worked
   */
  static boolean revealFile(File file) {
    return EditorPathExplorer.show(file);
  }
}
