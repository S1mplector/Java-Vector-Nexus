package com.jvn.editor.ui;

import com.jvn.core.vn.VnScene;
import javafx.event.ActionEvent;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Changes one existing story variable without advancing the paused preview. */
final class VnsVariableEditor {
  private VnsVariableEditor() {}

  static boolean show(VnScene scene, Window owner) {
    if (scene == null || !scene.isPausedAtBreakpoint()) return false;
    var edits = VnsVariableEdit.capture(scene);
    var dialog = new Dialog<ButtonType>();
    if (owner != null) dialog.initOwner(owner);
    dialog.setTitle("Edit preview variable");
    var pane = dialog.getDialogPane();
    if (edits.isEmpty()) {
      dialog.setHeaderText("No editable story variables at this breakpoint");
      dialog.setContentText("Step past a variable assignment to edit a number, text or flag.");
      pane.getButtonTypes().add(ButtonType.CLOSE);
      dialog.showAndWait();
      return false;
    }
    dialog.setHeaderText("Changes affect this preview. The script stays unchanged.");
    pane.getButtonTypes().addAll(ButtonType.APPLY, ButtonType.CANCEL);
    var apply = pane.lookupButton(ButtonType.APPLY);
    var names = new ComboBox<String>();
    names.getItems().addAll(edits.keySet());
    names.setMaxWidth(Double.MAX_VALUE);
    var nameLabel = new Label("Story variable");
    nameLabel.setLabelFor(names);
    var valueLabel = new Label();
    var value = new TextArea();
    value.setPrefRowCount(2);
    value.setPrefColumnCount(34);
    value.setWrapText(true);
    valueLabel.setLabelFor(value);
    var feedback = new Label();
    feedback.setWrapText(true);
    pane.setContent(new VBox(6, nameLabel, names, valueLabel, value, feedback));

    value.textProperty().addListener((obs, old, text) -> {
      if (names.getValue() == null) {
        apply.setDisable(true);
        return;
      }
      var edit = edits.get(names.getValue());
      try {
        apply.setDisable(edit.original().equals(edit.parse(text)));
        feedback.setText("");
      } catch (IllegalArgumentException invalid) {
        apply.setDisable(true);
        feedback.setText(invalid.getMessage());
      }
    });
    names.valueProperty().addListener((obs, old, key) -> {
      if (key == null) {
        apply.setDisable(true);
        return;
      }
      var edit = edits.get(key);
      valueLabel.setText("Value (" + edit.original().getClass().getSimpleName() + ")");
      value.setText(edit.original().toString());
      feedback.setText("");
      apply.setDisable(true);
    });
    names.getSelectionModel().selectFirst();
    apply.addEventFilter(ActionEvent.ACTION, event -> {
      try {
        if (!edits.get(names.getValue()).apply(scene, value.getText())) event.consume();
      } catch (IllegalStateException | IllegalArgumentException invalid) {
        event.consume();
        feedback.setText(invalid.getMessage());
        apply.setDisable(true);
      }
    });
    return dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.APPLY;
  }
}
