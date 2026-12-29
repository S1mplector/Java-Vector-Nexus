package com.jvn.editor.ui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import javafx.scene.control.ComboBox;
import javafx.scene.control.TextArea;

/**
 * Choosing one of the shortforms. These are named lists of attributes that the user writes in a text area, one
 * {@code name = attributes} per line, to select several images at once.
 *
 * <p>The text area is the only place where shortforms are kept, so the tool that owns it also saves it. All
 * methods must be called on the JavaFX thread.
 */
final class ShortformPicker {
  private final TextArea definitions;
  private final ComboBox<String> box;
  private final Consumer<String> apply;
  private final Consumer<String> status;
  private final Map<String, String> shortforms = new LinkedHashMap<>();

  /**
   * Connects the controls. Call {@link #refresh()} to fill the box.
   *
   * @param definitions the text area with one {@code name = attributes} per line
   * @param box chooses a name
   * @param apply selects the images for a list of attributes
   * @param status shows a message to the user
   */
  ShortformPicker(TextArea definitions, ComboBox<String> box, Consumer<String> apply, Consumer<String> status) {
    this.definitions = definitions;
    this.box = box;
    this.apply = apply;
    this.status = status;
  }

  /** Reads the text area again. Keeps the chosen name if it still exists, otherwise chooses the first. */
  void refresh() {
    shortforms.clear();
    shortforms.putAll(LayeredAssetNames.parseAttributeShortforms(definitions.getText()));
    String keep = box.getValue();
    box.getItems().setAll(shortforms.keySet());
    if (keep != null && shortforms.containsKey(keep)) {
      box.getSelectionModel().select(keep);
    } else if (!shortforms.isEmpty()) {
      box.getSelectionModel().select(0);
    }
  }

  /**
   * Applies the attributes of the chosen shortform and tells the user about it. Without a choice, the user is
   * only asked to select one.
   */
  void applySelected() {
    String attributes = selectedAttributes();
    if (attributes == null) return;
    apply.accept(attributes);
    status.accept("Applied shortform: " + box.getValue());
  }

  /**
   * Copies the attributes of the chosen shortform to the clipboard and tells the user about it. Without a
   * choice, the user is only asked to select one.
   */
  void copySelected() {
    String attributes = selectedAttributes();
    if (attributes == null) return;
    EditorDialogs.copyToClipboard(attributes);
    status.accept("Copied shortform: " + box.getValue());
  }

  /** Returns the chosen shortform's attributes, or tells the user what is missing and returns null. */
  private String selectedAttributes() {
    String name = box.getValue();
    if (name == null || name.isBlank()) {
      status.accept("Select a shortform first.");
      return null;
    }
    String attributes = shortforms.get(name);
    if (attributes == null || attributes.isBlank()) {
      status.accept("Shortform is empty.");
      return null;
    }
    return attributes;
  }
}
