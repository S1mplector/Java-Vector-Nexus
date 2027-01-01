package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.ProjectViewportSpec.Dimensions;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import com.jvn.editor.ui.RefreshIcon;
import com.jvn.scripting.jes.runtime.JesScene2D;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Compares the script cast before touching the timeline. Renames are always chosen by the author. */
final class PuppeteerSceneRefresh {
    private PuppeteerSceneRefresh() {}

    static String describe(SceneSnapshot snapshot, boolean editing, String origin) {
        if (snapshot == null) return origin;
        int previous = snapshot.inlineTimelineHistory.size() + snapshot.references().size();
        if (editing && previous > 0) previous--;
        String cast = String.join(", ", snapshot.characters.stream().map(c ->
            c.characterId + " (" + c.expression + ", " + c.position + ")").toList());
        String label = snapshot.currentLabel == null ? "" : " · " + snapshot.currentLabel;
        String context = origin + label + " · line " + (snapshot.atLine + 1);
        if (!origin.equals("Running preview")) {
            context += editing ? " · before this animation" : " · after this line";
            context += " · " + previous + " prior animation" + (previous == 1 ? "" : "s");
        }
        return context + "\nBackground " + value(snapshot.backgroundId) + " · Lighting "
            + value(snapshot.activeStagePresetId) + "\nCast " + value(cast)
            + (snapshot.issues().isEmpty() ? "" : "\n" + snapshot.issues().getFirst().message());
    }

    private static String value(String text) { return text == null || text.isBlank() ? "none" : text; }

    static void review(ActionEditorDialogOverlay dialog, AnimationProject project,
                       JesScene2D oldScene, JesScene2D next, String description,
                       Dimensions oldSize, Dimensions newSize, BiConsumer<Map<String, String>, Boolean> apply) {
        var added = new TreeSet<>(next.names());
        var removed = new TreeSet<String>();
        if (oldScene != null) {
            added.removeAll(oldScene.names());
            removed.addAll(oldScene.names());
            removed.removeAll(next.names());
        }
        var available = next.names().stream().filter(n -> project.getTrack(n) == null && project.getGroup(n) == null)
            .sorted().toList();
        var body = new VBox(8);
        var scale = new CheckBox("Scale positions, camera moves and world anchors");
        if (!oldSize.equals(newSize)) {
            body.getChildren().addAll(label("Project resolution changed from " + size(oldSize) + " to " + size(newSize)
                + ". Leave unchecked to keep coordinates."), scale);
        }
        if (!added.isEmpty()) body.getChildren().add(label("Added   " + String.join(", ", added)));
        if (!removed.isEmpty()) body.getChildren().add(label("Missing   " + String.join(", ", removed)));
        var choices = new LinkedHashMap<String, ComboBox<String>>();
        for (String name : removed) {
            if (project.getTrack(name) == null || available.isEmpty()) continue;
            var target = new ComboBox<String>();
            target.getItems().add("Keep original track");
            target.getItems().addAll(available);
            target.getSelectionModel().selectFirst();
            target.setMaxWidth(Double.MAX_VALUE);
            choices.put(name, target);
            body.getChildren().addAll(label("Remap " + name), target);
        }
        if (body.getChildren().isEmpty()) {
            apply.accept(Map.of(), false);
            return;
        }
        var confirm = new javafx.scene.control.Button("Refresh Scene", RefreshIcon.compact());
        var error = label("");
        body.getChildren().addAll(error, confirm);
        confirm.setOnAction(e -> {
            var mapping = new LinkedHashMap<String, String>();
            for (var entry : choices.entrySet()) {
                var choice = entry.getValue();
                if (choice.getSelectionModel().getSelectedIndex() <= 0) continue;
                if (mapping.containsValue(choice.getValue())) {
                    error.setText("Choose a different destination for each track.");
                    return;
                }
                mapping.put(entry.getKey(), choice.getValue());
            }
            dialog.hideOverlay();
            apply.accept(mapping, scale.isSelected());
        });
        dialog.showDialog("Review scene changes", description, body,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", dialog::hideOverlay).defaultFocus(true));
    }

    static String size(Dimensions size) { return size.width() + " × " + size.height(); }

    private static Label label(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: #d8eefc;");
        return label;
    }
}
