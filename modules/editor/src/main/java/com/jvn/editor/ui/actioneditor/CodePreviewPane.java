package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.CodeDockerIcon;
import com.jvn.editor.ui.JesCodeEditor;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Shows the code exported from the current animation and lets the user edit it, preview the edit and then apply
 * or discard it.
 *
 * <p>The pane only shows code and reports clicks; {@link PuppeteerWindow} exports the code, imports edits and
 * answers the callbacks. An edit goes through these steps:
 * <ul>
 * <li>Typing marks the code as edited by hand. From then on {@link #setCode} is ignored, so that changes in the
 * timeline don't overwrite the user's text.</li>
 * <li>The preview button asks the window to import the code. If that works, the window calls
 * {@link #setPreviewStaged}, which enables the buttons to commit or discard.</li>
 * <li>The window then calls {@link #markPreviewCommitted} or {@link #markPreviewDiscarded}.</li>
 * </ul>
 *
 * <p>The regenerate button drops an edit and asks for fresh code. The line below the heading always says which
 * state the code is in.
 */
public class CodePreviewPane extends VBox {
    private final JesCodeEditor jesEditor;
    private final Button btnCopy;
    private final Button btnRegenerate;
    private final Label lblStatus;
    private final Button btnPreviewApply;
    private final Button btnCommitPreview;
    private final Button btnDiscardPreview;
    private final ToggleButton btnToggleWarnings;
    private final Label lblDiagnostics;
    /** Whether there are diagnostics to show. The button that hides them is only visible then. */
    private boolean hasMessages = false;
    private Runnable onCopy;
    private Runnable onManualEdit;
    private Runnable onRegenerate;
    private Runnable onPreviewToModel;
    private Runnable onCommitPreview;
    private Runnable onDiscardPreview;
    /** Whether the user has changed the code since it was generated. */
    private boolean manuallyEdited = false;
    /** Whether a change of the text comes from {@link #setCode} and not from the user. */
    private boolean suppressManualEditTracking = false;
    private boolean previewStaged = false;

    public CodePreviewPane() {
        setSpacing(10);
        setPadding(new Insets(12, 14, 12, 14));
        setStyle("-fx-background-color: #1a1a1a;");
        setMinWidth(0);
        setPrefWidth(340);

        Label header = new Label("Timeline Code");
        header.setStyle("-fx-font-weight: bold; -fx-text-fill: #e6e6e6; -fx-font-size: 12px;");
        header.setMinWidth(0);

        lblStatus = new Label("Auto-generated");
        lblStatus.setStyle("-fx-text-fill: #555; -fx-font-size: 9px;");
        lblStatus.setMinWidth(0);

        jesEditor = new JesCodeEditor();
        jesEditor.setLintMode(JesCodeEditor.LintMode.TIMELINE_BLOCK);
        jesEditor.setLintVisible(false);
        jesEditor.setMinWidth(0);
        jesEditor.setOnTextChanged(text -> {
            if (!suppressManualEditTracking) {
                markManuallyEdited();
                if (onManualEdit != null) onManualEdit.run();
            }
        });
        VBox.setVgrow(jesEditor, Priority.ALWAYS);

        btnCopy = makeIconButton(CodeDockerIcon.of(CodeDockerIcon.Kind.COPY_CODE), "Copy the code to clipboard");
        btnCopy.setTooltip(new Tooltip("Copy the code to clipboard"));
        btnCopy.setOnAction(e -> {
            if (onCopy != null) onCopy.run();
        });

        btnRegenerate = makeIconButton(CodeDockerIcon.of(CodeDockerIcon.Kind.REGENERATE), "Discard manual edits and regenerate from the timeline");
        btnRegenerate.setTooltip(new Tooltip("Discard manual edits and regenerate from the timeline"));
        btnRegenerate.setOnAction(e -> {
            if (onRegenerate != null) onRegenerate.run();
        });

        btnPreviewApply = makeIconButton(CodeDockerIcon.of(CodeDockerIcon.Kind.STAGE_PREVIEW), "Parse code and stage it in preview mode");
        btnPreviewApply.getStyleClass().add("puppeteer-toolbar-icon-button-success");
        btnPreviewApply.setTooltip(new Tooltip("Parse code and stage it in preview mode"));
        btnPreviewApply.setOnAction(e -> {
            if (onPreviewToModel != null) onPreviewToModel.run();
        });

        btnCommitPreview = makeIconButton(CodeDockerIcon.of(CodeDockerIcon.Kind.COMMIT), "Commit staged preview changes to the model");
        btnCommitPreview.setTooltip(new Tooltip("Commit staged preview changes to the model"));
        btnCommitPreview.setDisable(true);
        btnCommitPreview.setOnAction(e -> {
            if (onCommitPreview != null) onCommitPreview.run();
        });

        btnDiscardPreview = makeIconButton(CodeDockerIcon.of(CodeDockerIcon.Kind.ROLLBACK), "Discard staged preview and restore previous model");
        btnDiscardPreview.setTooltip(new Tooltip("Discard staged preview and restore previous model"));
        btnDiscardPreview.setDisable(true);
        btnDiscardPreview.setOnAction(e -> {
            if (onDiscardPreview != null) onDiscardPreview.run();
        });

        btnToggleWarnings = makeIconToggleButton(CodeDockerIcon.of(CodeDockerIcon.Kind.DIAGNOSTICS), "Toggle warnings/diagnostics visibility");
        btnToggleWarnings.setSelected(true);
        btnToggleWarnings.setVisible(false);
        btnToggleWarnings.setManaged(false);
        btnToggleWarnings.setOnAction(e -> syncDiagnosticsVisibility());

        HBox buttonRow = new HBox(10, btnCopy, btnRegenerate, btnToggleWarnings, btnPreviewApply, btnCommitPreview, btnDiscardPreview);
        buttonRow.setAlignment(Pos.CENTER_RIGHT);
        buttonRow.setMinWidth(0);

        lblDiagnostics = new Label("");
        lblDiagnostics.setWrapText(true);
        lblDiagnostics.setMinWidth(0);
        lblDiagnostics.setMaxWidth(Double.MAX_VALUE);
        lblDiagnostics.setStyle("-fx-text-fill: #888; -fx-font-size: 10px; -fx-padding: 4 0 0 0;");
        lblDiagnostics.setVisible(false);
        lblDiagnostics.setManaged(false);

        getChildren().addAll(header, lblStatus, jesEditor, buttonRow, lblDiagnostics);
    }

    /** Creates a button that shows only an icon. The tooltip is also its text for screen readers. */
    private static Button makeIconButton(javafx.scene.layout.Region icon, String tooltip) {
        Button button = new Button();
        button.getStyleClass().add("puppeteer-toolbar-icon-button");
        button.getStyleClass().add("code-docker-command-button");
        button.setText("");
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltip));
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setGraphicTextGap(0);
        button.setMinSize(34, 30);
        button.setPrefSize(34, 30);
        button.setMaxSize(34, 30);
        button.setFocusTraversable(false);
        button.setAccessibleText(tooltip);
        return button;
    }

    private static ToggleButton makeIconToggleButton(javafx.scene.layout.Region icon, String tooltip) {
        ToggleButton button = new ToggleButton();
        button.getStyleClass().add("puppeteer-toolbar-icon-button");
        button.getStyleClass().add("code-docker-command-button");
        button.setText("");
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltip));
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setGraphicTextGap(0);
        button.setMinSize(34, 30);
        button.setPrefSize(34, 30);
        button.setMaxSize(34, 30);
        button.setFocusTraversable(false);
        button.setAccessibleText(tooltip);
        return button;
    }

    /** Shows the diagnostics if there are any and the user hasn't hidden them. */
    private void syncDiagnosticsVisibility() {
        boolean show = hasMessages && btnToggleWarnings.isSelected();
        lblDiagnostics.setVisible(show);
        lblDiagnostics.setManaged(show);
    }

    /**
     * Shows newly exported code. Code that the user has edited by hand is kept instead.
     *
     * @param code timeline code; {@code null} shows an empty editor
     */
    public void setCode(String code) {
        if (manuallyEdited) return;
        try {
            suppressManualEditTracking = true;
            jesEditor.setTextNoEvent(code != null ? code : "");
        } finally {
            suppressManualEditTracking = false;
        }
    }

    /** Returns the code as it is in the editor, including changes that haven't been applied. */
    public String getCode() {
        return jesEditor.getText();
    }

    /** Called on each hand edit, including changes after a preview was staged. */
    void setOnManualEdit(Runnable callback) {
        onManualEdit = callback;
    }

    /** Only release the author's text after the regeneration confirmation succeeds. */
    void acceptRegeneration() {
        manuallyEdited = false;
        lblStatus.setText("Auto-generated");
        lblStatus.setStyle("-fx-text-fill: #555; -fx-font-size: 9px;");
    }

    /** Sets what the copy button does. {@code null} makes it do nothing. */
    public void setOnCopy(Runnable callback) {
        this.onCopy = callback;
    }

    /**
     * Sets what happens when the user asks for freshly exported code. Manual edits stay protected
     * until the confirmation callback calls {@link #acceptRegeneration()}.
     */
    public void setOnRegenerate(Runnable callback) {
        this.onRegenerate = callback;
    }

    /**
     * Sets what the preview button does. The callback is expected to import {@link #getCode()} and to call
     * {@link #setPreviewStaged} if that works.
     */
    public void setOnApplyToModel(Runnable callback) {
        this.onPreviewToModel = callback;
    }

    /** Sets what happens when the user keeps the previewed changes. */
    public void setOnCommitPreview(Runnable callback) {
        this.onCommitPreview = callback;
    }

    /** Sets what happens when the user goes back to the animation from before the preview. */
    public void setOnDiscardPreview(Runnable callback) {
        this.onDiscardPreview = callback;
    }

    /** Tells the code editor which project it belongs to, so that it can find the project's files. */
    public void setProjectRoot(java.io.File root) {
        jesEditor.setProjectRoot(root);
    }

    /**
     * Marks the code as edited by hand, which protects it from {@link #setCode}, and says so in the status
     * line. Nothing changes if it is marked already.
     */
    public void markManuallyEdited() {
        if (!manuallyEdited) {
            manuallyEdited = true;
            lblStatus.setText("Manually edited \u2014 click Regenerate to sync");
            lblStatus.setStyle("-fx-text-fill: #f0b673; -fx-font-size: 9px;");
        }
    }

    /** Returns whether the user has changed the code since it was generated. */
    public boolean isManuallyEdited() {
        return manuallyEdited;
    }

    /**
     * Sets whether edited code is being previewed. This enables the buttons to commit and discard the preview
     * and updates the status line.
     */
    public void setPreviewStaged(boolean staged) {
        previewStaged = staged;
        btnCommitPreview.setDisable(!staged);
        btnDiscardPreview.setDisable(!staged);
        if (staged) {
            lblStatus.setText("Preview staged — Commit or Discard");
            lblStatus.setStyle("-fx-text-fill: #4da3ff; -fx-font-size: 9px;");
        } else if (manuallyEdited) {
            lblStatus.setText("Manually edited — click Regenerate to sync");
            lblStatus.setStyle("-fx-text-fill: #f0b673; -fx-font-size: 9px;");
        } else {
            lblStatus.setText("Auto-generated");
            lblStatus.setStyle("-fx-text-fill: #555; -fx-font-size: 9px;");
        }
    }

    /** Returns whether edited code is being previewed. */
    public boolean isPreviewStaged() {
        return previewStaged;
    }

    /**
     * Shows that the previewed code is now part of the animation. The code no longer counts as edited, so it
     * follows the timeline again.
     */
    public void markPreviewCommitted() {
        manuallyEdited = false;
        previewStaged = false;
        btnCommitPreview.setDisable(true);
        btnDiscardPreview.setDisable(true);
        lblStatus.setText("Preview committed to model");
        lblStatus.setStyle("-fx-text-fill: #58d68d; -fx-font-size: 9px;");
    }

    /**
     * Shows that the preview was given up. The code still counts as edited if it was before, so the user's text
     * stays.
     */
    public void markPreviewDiscarded() {
        previewStaged = false;
        btnCommitPreview.setDisable(true);
        btnDiscardPreview.setDisable(true);
        lblStatus.setText("Preview discarded");
        lblStatus.setStyle("-fx-text-fill: #a0a0a0; -fx-font-size: 9px;");
    }

    /**
     * Shows warnings and errors about the code below it, one per line with the entity, the line number and a
     * suggested fix if they are known. The text is red if there is an error and otherwise orange.
     *
     * @param messages messages to show; {@code null} or an empty list hides the area together with its button
     */
    public void setDiagnostics(java.util.List<TimelineDiagnostic.Message> messages) {
        if (messages == null || messages.isEmpty()) {
            hasMessages = false;
            btnToggleWarnings.setVisible(false);
            btnToggleWarnings.setManaged(false);
            lblDiagnostics.setText("");
            lblDiagnostics.setVisible(false);
            lblDiagnostics.setManaged(false);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (TimelineDiagnostic.Message m : messages) {
            String icon = switch (m.severity()) {
                case ERROR -> "\u274c";
                case WARNING -> "\u26a0";
                case INFO -> "\u2139";
            };
            sb.append(icon).append(" [").append(m.entityOrTrack()).append("] ");
            if (m.hasLine()) sb.append("L").append(m.line()).append(": ");
            sb.append(m.description());
            if (m.quickFix() != null) sb.append("  \u2192 ").append(m.quickFix());
            sb.append("\n");
        }
        boolean hasError = messages.stream().anyMatch(m -> m.severity() == TimelineDiagnostic.Severity.ERROR);
        lblDiagnostics.setStyle(hasError
            ? "-fx-text-fill: #e74c3c; -fx-font-size: 10px; -fx-padding: 4 0 0 0;"
            : "-fx-text-fill: #f0b673; -fx-font-size: 10px; -fx-padding: 4 0 0 0;");
        lblDiagnostics.setText(sb.toString().strip());
        hasMessages = true;
        btnToggleWarnings.setVisible(true);
        btnToggleWarnings.setManaged(true);
        syncDiagnosticsVisibility();
    }
}
