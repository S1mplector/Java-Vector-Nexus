package com.jvn.editor.ui.actioneditor;

import com.jvn.core.text.TextValues;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/** The dialog that changes a character's expression at a point on the timeline. */
final class PuppeteerExpressionKeyframeDialog {
    /** The characters and expressions known to the project. */
    interface ExpressionCatalog extends PuppeteerEventCueDialog.ExpressionDetails {
        List<String> targets();

        List<String> expressions(String target);

        String preferredExpression(String target);

        List<ExpressionLayerSpec> layers(String target, String expression);

        /** Returns the expression's image, or an empty string when there is none. */
        String path(String target, String expression);
    }

    private final ActionEditorDialogOverlay overlay;

    PuppeteerExpressionKeyframeDialog(ActionEditorDialogOverlay overlay) {
        this.overlay = overlay;
    }

    /** Asks for an expression and its time. {@code onAdded} receives the character and the expression. */
    void show(AnimationProject project,
              String initialTarget,
              @Nullable String presetExpression,
              ExpressionCatalog catalog,
              BiConsumer<String, String> onAdded) {
        ComboBox<String> cbTarget = new ComboBox<>();
        cbTarget.setEditable(true);
        styleCombo(cbTarget);
        cbTarget.getItems().setAll(catalog.targets());
        cbTarget.setValue(initialTarget);
        cbTarget.setPromptText("character / entity");

        ComboBox<String> cbExpression = new ComboBox<>();
        cbExpression.setEditable(true);
        styleCombo(cbExpression);
        cbExpression.getItems().setAll(catalog.expressions(initialTarget));
        String initialExpression = (presetExpression != null && !presetExpression.isBlank()
            && catalog.expressions(initialTarget).contains(presetExpression))
            ? presetExpression
            : catalog.preferredExpression(initialTarget);
        cbExpression.setValue(initialExpression);
        cbExpression.setPromptText("expression");

        TextField tfTime = new TextField(String.format(Locale.ROOT, "%.0f", project.getPlayheadMs()));
        tfTime.setPromptText("ms");
        tfTime.getStyleClass().add("expression-keyframe-text-field");

        TextField tfPath = new TextField();
        tfPath.setPromptText("optional path override");
        tfPath.getStyleClass().add("expression-keyframe-text-field");

        CheckBox cbEmbedResolved = new CheckBox("Embed resolved sprite path / layers");
        cbEmbedResolved.setSelected(true);
        cbEmbedResolved.getStyleClass().add("expression-keyframe-check");

        Label lblResolved = new Label();
        lblResolved.setWrapText(true);
        lblResolved.getStyleClass().add("expression-keyframe-resolved");

        TextArea taDslPreview = new TextArea();
        taDslPreview.setEditable(false);
        taDslPreview.setFocusTraversable(false);
        taDslPreview.setPrefRowCount(5);
        taDslPreview.setWrapText(true);
        taDslPreview.getStyleClass().add("expression-keyframe-preview");

        Runnable refreshResolved = () -> {
            String target = comboText(cbTarget);
            String expression = comboText(cbExpression);
            List<ExpressionLayerSpec> layers = catalog.layers(target, expression);
            String path = TextValues.firstNonBlankOrEmpty(tfPath.getText(), catalog.path(target, expression));
            if (!layers.isEmpty()) {
                setResolved(lblResolved, true);
                String layerNames = String.join(", ", layers.stream()
                    .map(ExpressionLayerSpec::layerId)
                    .filter(name -> name != null && !name.isBlank())
                    .toList());
                lblResolved.setText(layers.size() + " layered sprite entries resolved"
                    + (layerNames.isBlank() ? "" : ": " + layerNames));
            } else if (!path.isBlank()) {
                setResolved(lblResolved, true);
                lblResolved.setText("Sprite path resolved: " + path);
            } else {
                setResolved(lblResolved, false);
                lblResolved.setText("No mapping found; the expression name will still export for VN runtime playback.");
            }
            double previewTime = NumberFields.parseNonNegativeOr(tfTime.getText(), project.getPlayheadMs());
            Map<String, String> payload = buildPayload(
                target,
                expression,
                tfPath.getText(),
                cbEmbedResolved.isSelected() ? catalog : null);
            taDslPreview.setText(new EditorEventCue(previewTime, "expression", payload).getDslPreview());
        };

        cbTarget.valueProperty().addListener((obs, oldValue, newValue) -> {
            List<String> expressions = catalog.expressions(newValue);
            cbExpression.getItems().setAll(expressions);
            if (cbExpression.getValue() == null || cbExpression.getValue().isBlank()
                || !expressions.contains(cbExpression.getValue())) {
                cbExpression.setValue(catalog.preferredExpression(newValue));
            }
            refreshResolved.run();
        });
        cbExpression.valueProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        cbTarget.getEditor().textProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        cbExpression.getEditor().textProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        tfPath.textProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        tfTime.textProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        cbEmbedResolved.selectedProperty().addListener((obs, oldValue, newValue) -> refreshResolved.run());
        refreshResolved.run();

        VBox targetField = labeledField("Character target", cbTarget);
        VBox expressionField = labeledField("Expression preset", cbExpression);
        HBox selectorRow = new HBox(12, targetField, expressionField);
        HBox.setHgrow(targetField, Priority.ALWAYS);
        HBox.setHgrow(expressionField, Priority.ALWAYS);

        VBox timeField = labeledField("Timeline position (ms)", tfTime);
        timeField.setMinWidth(150);
        timeField.setPrefWidth(150);
        timeField.setMaxWidth(150);
        VBox pathField = labeledField("Sprite path override", tfPath);
        HBox detailsRow = new HBox(12, timeField, pathField);
        HBox.setHgrow(pathField, Priority.ALWAYS);

        VBox form = new VBox(12, selectorRow, detailsRow, cbEmbedResolved);
        form.getStyleClass().add("expression-keyframe-form");

        Label previewTitle = new Label("Timeline payload");
        previewTitle.getStyleClass().add("expression-keyframe-section-title");
        Label previewHint = new Label("Generated automatically");
        previewHint.getStyleClass().add("expression-keyframe-section-hint");
        Region previewSpacer = new Region();
        HBox.setHgrow(previewSpacer, Priority.ALWAYS);
        HBox previewHeader = new HBox(8, previewTitle, previewSpacer, previewHint);
        previewHeader.setAlignment(Pos.CENTER_LEFT);

        VBox previewCard = new VBox(8, previewHeader, taDslPreview);
        previewCard.getStyleClass().add("expression-keyframe-preview-card");
        VBox.setVgrow(taDslPreview, Priority.ALWAYS);

        VBox body = new VBox(12, form, lblResolved, previewCard);
        body.getStyleClass().add("expression-keyframe-dialog");

        overlay.showCompactDialog(
            "Expression Keyframe",
            "Choose a character preset and place the expression change on the timeline.",
            body,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay),
            ActionEditorDialogOverlay.ActionSpec.stayOpen("Add Keyframe", ActionEditorDialogOverlay.ButtonStyle.ACCENT, () -> {
                double timeMs;
                try {
                    timeMs = Math.max(0.0, NumberFields.parse(tfTime.getText().trim()));
                } catch (NumberFormatException ex) {
                    tfTime.requestFocus();
                    return;
                }
                String target = comboText(cbTarget);
                String expression = comboText(cbExpression);
                if (target.isBlank()) {
                    cbTarget.requestFocus();
                    return;
                }
                if (expression.isBlank()) {
                    cbExpression.requestFocus();
                    return;
                }
                String directPath = tfPath.getText() == null ? "" : tfPath.getText().trim();
                Map<String, String> payload = buildPayload(
                    target,
                    expression,
                    directPath,
                    cbEmbedResolved.isSelected() ? catalog : null);
                project.addEditorEventCue(new EditorEventCue(timeMs, "expression", payload));
                onAdded.accept(target, expression);
                overlay.hideOverlay();
            })
        );
    }

    private static Map<String, String> buildPayload(String target,
                                                   String expression,
                                                   String directPath,
                                                   PuppeteerEventCueDialog.@Nullable ExpressionDetails expressionDetails) {
        Map<String, String> payload = new LinkedHashMap<>();
        if (target != null && !target.isBlank()) {
            payload.put("target", target.trim());
        }
        if (expression != null && !expression.isBlank()) {
            payload.put("value", expression.trim());
        }
        if (directPath != null && !directPath.isBlank()) {
            payload.put("path", directPath.trim());
        }
        if (expressionDetails != null) {
            expressionDetails.addTo("expression", payload, target, expression, directPath);
        }
        return payload;
    }

    private static void styleCombo(ComboBox<String> combo) {
        combo.getStyleClass().add("expression-keyframe-combo");
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.setVisibleRowCount(8);
        combo.setCellFactory(list -> {
            if (!list.getStyleClass().contains("expression-keyframe-popup-list")) {
                list.getStyleClass().add("expression-keyframe-popup-list");
            }
            return new ListCell<>() {
                {
                    getStyleClass().add("expression-keyframe-popup-cell");
                }

                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : item);
                }
            };
        });
    }

    private static void setResolved(Label label, boolean resolved) {
        label.getStyleClass().removeAll(
            "expression-keyframe-resolved-success",
            "expression-keyframe-resolved-warning");
        label.getStyleClass().add(resolved
            ? "expression-keyframe-resolved-success"
            : "expression-keyframe-resolved-warning");
    }

    private static VBox labeledField(String labelText, Region control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("expression-keyframe-label");
        control.setMaxWidth(Double.MAX_VALUE);
        VBox field = new VBox(6, label, control);
        field.getStyleClass().add("expression-keyframe-field");
        return field;
    }

    private static String comboText(ComboBox<String> combo) {
        if (combo == null) return "";
        String editorText = combo.isEditable() && combo.getEditor() != null
            ? combo.getEditor().getText()
            : null;
        if (editorText != null && !editorText.isBlank()) return editorText.trim();
        String value = combo.getValue();
        return value == null ? "" : value.trim();
    }
}
