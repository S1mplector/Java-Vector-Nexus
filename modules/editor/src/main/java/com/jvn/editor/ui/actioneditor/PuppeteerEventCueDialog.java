package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_TEXT_FIELD;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.makeToolbarLabel;

import com.jvn.core.text.TextValues;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/** The dialog that creates, edits and deletes the event cues on the timeline. */
final class PuppeteerEventCueDialog {
    /** Adds the sprite path and layers of a character's expression to a cue. Other cue types are left alone. */
    @FunctionalInterface
    interface ExpressionDetails {
        void addTo(String type, Map<String, String> payload, String target, String expression, String path);
    }

    private static final Set<String> EXPRESSION_TYPES = Set.of("expression", "show", "replace");

    private final ActionEditorDialogOverlay overlay;

    PuppeteerEventCueDialog(ActionEditorDialogOverlay overlay) {
        this.overlay = overlay;
    }

    /** Opens the dialog, optionally on an existing cue. {@code onChanged} runs after each save or delete. */
    void show(AnimationProject project,
              @Nullable EditorEventCue initialSelection,
              ExpressionDetails expressionDetails,
              Runnable onChanged) {
        List<String> presets = List.of(
            "expression",
            "show",
            "hide",
            "replace",
            "scene",
            "dialogue_marker",
            "script_call",
            "custom"
        );

        ListView<EditorEventCue> cueList = new ListView<>();
        cueList.setPrefHeight(180);
        cueList.setMinHeight(120);
        cueList.setStyle("-fx-background-color: #14171d; -fx-control-inner-background: #14171d;");
        cueList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(EditorEventCue item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                setText(item.getDisplayLabel());
            }
        });

        ComboBox<String> cbTypePreset = new ComboBox<>();
        cbTypePreset.getItems().setAll(presets);
        cbTypePreset.setValue("expression");
        cbTypePreset.setStyle(STYLE_TEXT_FIELD);
        cbTypePreset.setPrefWidth(160);

        TextField tfType = new TextField("expression");
        tfType.setPromptText("event type");
        tfType.setStyle(STYLE_TEXT_FIELD);

        TextField tfTime = new TextField(String.format(Locale.ROOT, "%.0f", project.getPlayheadMs()));
        tfTime.setPromptText("playhead ms");
        tfTime.setStyle(STYLE_TEXT_FIELD);

        TextField tfTarget = new TextField();
        tfTarget.setPromptText("entity / character id");
        tfTarget.setStyle(STYLE_TEXT_FIELD);

        TextField tfValue = new TextField();
        tfValue.setPromptText("expression / id / name");
        tfValue.setStyle(STYLE_TEXT_FIELD);

        TextField tfPath = new TextField();
        tfPath.setPromptText("optional image path");
        tfPath.setStyle(STYLE_TEXT_FIELD);

        TextField tfPosition = new TextField();
        tfPosition.setPromptText("optional slot like left / center / right");
        tfPosition.setStyle(STYLE_TEXT_FIELD);

        TextArea taExtra = new TextArea();
        taExtra.setPromptText("extra payload\nkey=value");
        taExtra.setPrefRowCount(5);
        taExtra.setWrapText(false);
        taExtra.setStyle("-fx-control-inner-background: #111111; -fx-text-fill: #ececec;");

        TextArea taDslPreview = new TextArea();
        taDslPreview.setEditable(false);
        taDslPreview.setFocusTraversable(false);
        taDslPreview.setPrefRowCount(6);
        taDslPreview.setWrapText(false);
        taDslPreview.setStyle("-fx-control-inner-background: #111111; -fx-text-fill: #ececec;");

        Label lblTypeHint = makeToolbarLabel("");
        Label lblValue = makeToolbarLabel("Value");
        Label lblPath = makeToolbarLabel("Path");
        Label lblPosition = makeToolbarLabel("Position");

        Runnable refreshList = () -> cueList.getItems().setAll(project.getEditorEventCues());
        Runnable refreshCuePreview = () -> {
            String preset = cbTypePreset.getValue() == null ? "expression" : cbTypePreset.getValue();
            String type = "custom".equals(preset) ? tfType.getText().trim() : preset;
            double timeMs = NumberFields.parseNonNegativeOr(tfTime.getText(), project.getPlayheadMs());
            Map<String, String> payload = buildPayload(
                type,
                tfTarget.getText(),
                tfValue.getText(),
                tfPath.getText(),
                tfPosition.getText(),
                parsePayloadLines(taExtra.getText()),
                cueList.getSelectionModel().getSelectedItem(),
                expressionDetails);
            taDslPreview.setText(new EditorEventCue(timeMs, type, payload).getDslPreview());
        };
        Runnable clearForm = () -> {
            cueList.getSelectionModel().clearSelection();
            cbTypePreset.setValue("expression");
            tfType.setText("expression");
            tfTime.setText(String.format(Locale.ROOT, "%.0f", project.getPlayheadMs()));
            tfTarget.clear();
            tfValue.clear();
            tfPath.clear();
            tfPosition.clear();
            taExtra.clear();
            refreshCuePreview.run();
        };
        Runnable refreshTypeUi = () -> {
            String preset = cbTypePreset.getValue() == null ? "expression" : cbTypePreset.getValue();
            boolean custom = "custom".equals(preset);
            tfType.setDisable(!custom);
            if (!custom) {
                tfType.setText(preset);
            }
            switch (preset) {
                case "expression" -> {
                    lblValue.setText("Expression");
                    lblPath.setText("Path Override (JES only)");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Swap a character or sprite to another expression at an exact frame.");
                }
                case "show" -> {
                    lblValue.setText("Expression");
                    lblPath.setText("Path Override (JES only)");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Reveal an existing entity or character, optionally swapping its image or slot.");
                }
                case "hide" -> {
                    lblValue.setText("Value");
                    lblPath.setText("Path");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Hide an entity or character instantly.");
                }
                case "replace" -> {
                    lblValue.setText("Expression");
                    lblPath.setText("Replacement Path (JES only)");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Replace the current sprite path or expression mid-sequence.");
                }
                case "scene" -> {
                    lblValue.setText("Scene / BG Id");
                    lblPath.setText("Background Path (JES only)");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Trigger a background or cutaway change without leaving the timeline.");
                }
                case "dialogue_marker" -> {
                    lblValue.setText("Marker Id");
                    lblPath.setText("Path");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Drop a script-facing dialogue marker at the playhead.");
                }
                case "script_call" -> {
                    lblValue.setText("Call Name");
                    lblPath.setText("Arg");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Trigger a named script call cue with optional payload lines.");
                }
                default -> {
                    lblValue.setText("Value");
                    lblPath.setText("Path");
                    lblPosition.setText("Position");
                    lblTypeHint.setText("Author a custom event type with any payload keys you need.");
                }
            }
        };

        Consumer<EditorEventCue> loadCue = cue -> {
            if (cue == null) {
                clearForm.run();
                refreshTypeUi.run();
                return;
            }
            String type = cue.getType() == null ? "" : cue.getType().trim();
            cbTypePreset.setValue(presets.contains(type) ? type : "custom");
            tfType.setText(type);
            tfTime.setText(String.format(Locale.ROOT, "%.0f", cue.getTimeMs()));
            tfTarget.setText(cue.getPayloadValue("target"));

            Map<String, String> remaining = new LinkedHashMap<>(cue.getPayloadView());
            remaining.remove("target");
            switch (type) {
                case "expression" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("value"), remaining.remove("expression")));
                    tfPath.setText(remaining.remove("path"));
                    tfPosition.setText(remaining.remove("position"));
                }
                case "show" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("expression"), remaining.remove("value")));
                    tfPath.setText(remaining.remove("path"));
                    tfPosition.setText(remaining.remove("position"));
                }
                case "hide" -> {
                    tfValue.clear();
                    tfPath.clear();
                    tfPosition.clear();
                }
                case "replace" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("expression"), remaining.remove("value")));
                    tfPath.setText(remaining.remove("path"));
                    tfPosition.clear();
                }
                case "scene" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("id"), remaining.remove("value")));
                    tfPath.setText(remaining.remove("path"));
                    tfPosition.clear();
                }
                case "dialogue_marker" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("id"), remaining.remove("value")));
                    tfPath.clear();
                    tfPosition.clear();
                }
                case "script_call" -> {
                    tfValue.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("name"), remaining.remove("value")));
                    tfPath.setText(TextValues.firstNonBlankOrEmpty(remaining.remove("arg"), remaining.remove("path")));
                    tfPosition.clear();
                }
                default -> {
                    tfValue.setText(remaining.remove("value"));
                    tfPath.setText(remaining.remove("path"));
                    tfPosition.setText(remaining.remove("position"));
                }
            }
            taExtra.setText(formatPayloadLines(remaining));
            refreshTypeUi.run();
            refreshCuePreview.run();
        };

        cueList.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, newValue) -> loadCue.accept(newValue));
        cbTypePreset.setOnAction(e -> {
            refreshTypeUi.run();
            refreshCuePreview.run();
        });
        tfType.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        tfTime.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        tfTarget.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        tfValue.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        tfPath.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        tfPosition.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());
        taExtra.textProperty().addListener((obs, oldValue, newValue) -> refreshCuePreview.run());

        refreshList.run();
        if (initialSelection != null) {
            cueList.getSelectionModel().select(initialSelection);
            loadCue.accept(initialSelection);
        } else {
            clearForm.run();
            refreshTypeUi.run();
        }

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.setPadding(new Insets(8, 8, 4, 8));
        form.add(makeToolbarLabel("Cue Type"), 0, 0);
        form.add(new HBox(8, cbTypePreset, tfType), 1, 0);
        form.add(makeToolbarLabel("Time"), 0, 1);
        form.add(tfTime, 1, 1);
        form.add(makeToolbarLabel("Target"), 0, 2);
        form.add(tfTarget, 1, 2);
        form.add(lblValue, 0, 3);
        form.add(tfValue, 1, 3);
        form.add(lblPath, 0, 4);
        form.add(tfPath, 1, 4);
        form.add(lblPosition, 0, 5);
        form.add(tfPosition, 1, 5);

        VBox body = new VBox(
            8,
            form,
            lblTypeHint,
            makeToolbarLabel("DSL Preview"),
            taDslPreview,
            makeToolbarLabel("Timeline Event Cues"),
            cueList,
            makeToolbarLabel("Extra Payload"),
            taExtra
        );
        body.setPadding(new Insets(0, 8, 8, 8));

        overlay.showDialog(
            "Timeline Event Cues",
            "Author discrete sprite swaps, show/hide beats, and scene changes with a live DSL preview.",
            body,
            ActionEditorDialogOverlay.ActionSpec.neutral("Close", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("New Cue", ActionEditorDialogOverlay.ButtonStyle.NEUTRAL, clearForm),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Save Cue", ActionEditorDialogOverlay.ButtonStyle.ACCENT, () -> {
                double timeMs;
                try {
                    timeMs = Math.max(0.0, NumberFields.parse(tfTime.getText().trim()));
                } catch (NumberFormatException ex) {
                    tfTime.requestFocus();
                    return;
                }

                String preset = cbTypePreset.getValue() == null ? "expression" : cbTypePreset.getValue();
                String type = "custom".equals(preset) ? tfType.getText().trim() : preset;
                if (type.isBlank()) {
                    tfType.requestFocus();
                    return;
                }

                String target = tfTarget.getText() == null ? "" : tfTarget.getText().trim();
                String value = tfValue.getText() == null ? "" : tfValue.getText().trim();
                String path = tfPath.getText() == null ? "" : tfPath.getText().trim();
                String position = tfPosition.getText() == null ? "" : tfPosition.getText().trim();
                Map<String, String> payload = buildPayload(
                    type,
                    target,
                    value,
                    path,
                    position,
                    parsePayloadLines(taExtra.getText()),
                    cueList.getSelectionModel().getSelectedItem(),
                    expressionDetails);

                EditorEventCue selected = cueList.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    project.removeEditorEventCue(selected);
                    selected.setTimeMs(timeMs);
                    selected.setType(type);
                    selected.getPayload().clear();
                    selected.getPayload().putAll(payload);
                    project.addEditorEventCue(selected);
                } else {
                    selected = new EditorEventCue(timeMs, type, payload);
                    project.addEditorEventCue(selected);
                }

                refreshList.run();
                cueList.getSelectionModel().select(selected);
                onChanged.run();
            }),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Delete Cue", ActionEditorDialogOverlay.ButtonStyle.DANGER, () -> {
                EditorEventCue selected = cueList.getSelectionModel().getSelectedItem();
                if (selected == null) return;
                project.removeEditorEventCue(selected);
                refreshList.run();
                clearForm.run();
                refreshTypeUi.run();
                onChanged.run();
            })
        );
    }

    static Map<String, String> buildPayload(String type,
                                            String target,
                                            String value,
                                            String path,
                                            String position,
                                            Map<String, String> extraPayload,
                                            @Nullable EditorEventCue original,
                                            ExpressionDetails expressionDetails) {
        Map<String, String> payload = extraPayload == null
            ? new LinkedHashMap<>()
            : new LinkedHashMap<>(extraPayload);
        String normalizedType = type == null ? "" : type.trim();
        String typeKey = normalizedType.toLowerCase(Locale.ROOT);
        String cleanTarget = target == null ? "" : target.trim();
        String cleanValue = value == null ? "" : value.trim();
        String cleanPath = path == null ? "" : path.trim();
        String cleanPosition = position == null ? "" : position.trim();

        if (!cleanTarget.isBlank()) payload.put("target", cleanTarget);

        switch (typeKey) {
            case "expression" -> {
                if (!cleanValue.isBlank()) payload.put("value", cleanValue);
                if (!cleanPath.isBlank()) payload.put("path", cleanPath);
                if (!cleanPosition.isBlank()) payload.put("position", cleanPosition);
            }
            case "show" -> {
                if (!cleanValue.isBlank()) payload.put("expression", cleanValue);
                if (!cleanPath.isBlank()) payload.put("path", cleanPath);
                if (!cleanPosition.isBlank()) payload.put("position", cleanPosition);
            }
            case "replace" -> {
                if (!cleanValue.isBlank()) payload.put("expression", cleanValue);
                if (!cleanPath.isBlank()) payload.put("path", cleanPath);
            }
            case "scene" -> {
                if (!cleanValue.isBlank()) payload.put("id", cleanValue);
                if (!cleanPath.isBlank()) payload.put("path", cleanPath);
            }
            case "dialogue_marker" -> {
                if (!cleanValue.isBlank()) payload.put("id", cleanValue);
            }
            case "script_call" -> {
                if (!cleanValue.isBlank()) payload.put("name", cleanValue);
                if (!cleanPath.isBlank()) payload.put("arg", cleanPath);
            }
            default -> {
                if (!cleanValue.isBlank()) payload.putIfAbsent("value", cleanValue);
                if (!cleanPath.isBlank()) payload.putIfAbsent("path", cleanPath);
                if (!cleanPosition.isBlank()) payload.putIfAbsent("position", cleanPosition);
            }
        }
        if (EXPRESSION_TYPES.contains(typeKey)) {
            dropOldSprites(original, payload, cleanTarget, cleanValue, expressionDetails);
        }
        expressionDetails.addTo(typeKey, payload, cleanTarget, cleanValue, payload.getOrDefault("path", ""));
        return payload;
    }

    /**
     * Removes the sprites saved for a cue's previous expression, so that they don't replace the new one.
     * Layers edited in this dialog and a path chosen by hand are kept.
     */
    private static void dropOldSprites(@Nullable EditorEventCue original,
                                       Map<String, String> payload,
                                       String target,
                                       String expression,
                                       ExpressionDetails expressionDetails) {
        if (original == null) return;
        String type = original.getType().trim().toLowerCase(Locale.ROOT);
        if (!EXPRESSION_TYPES.contains(type)) return;
        String oldTarget = original.getPayloadValue("target").trim();
        String oldExpression = TextValues.firstNonBlankTrimmed(
            original.getPayloadValue("expression".equals(type) ? "value" : "expression"),
            original.getPayloadValue("expression".equals(type) ? "expression" : "value"));
        if (oldTarget.equals(target) && oldExpression.equals(expression)) return;

        payload.remove("layers", original.getPayloadValue("layers"));
        Map<String, String> oldDetails = new LinkedHashMap<>();
        expressionDetails.addTo(type, oldDetails, oldTarget, oldExpression, "");
        payload.remove("path", oldDetails.get("path"));
    }

    static Map<String, String> parsePayloadLines(String raw) {
        Map<String, String> payload = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) return payload;
        for (String line : raw.split("\\r?\\n")) {
            if (line == null) continue;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0) continue;
            String key = trimmed.substring(0, eq).trim();
            String value = trimmed.substring(eq + 1).trim();
            if (key.isEmpty()) continue;
            payload.put(key, value);
        }
        return payload;
    }

    static String formatPayloadLines(Map<String, String> payload) {
        if (payload == null || payload.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : payload.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) continue;
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(entry.getKey()).append('=').append(entry.getValue() == null ? "" : entry.getValue());
        }
        return sb.toString();
    }
}
