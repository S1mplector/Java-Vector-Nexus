package com.jvn.editor.ui.actioneditor;

import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Asks for a name on top of a Puppeteer window. Enter and the confirm button accept it; Escape, the cancel
 * button and a click outside the card cancel it.
 *
 * <p>Like {@link ActionEditorDialogOverlay}, one overlay is reused for all prompts of a window, and
 * {@link #showPrompt} returns at once. The answer is only given to its callback. Blank text can't be confirmed.
 */
final class ActionEditorTextPromptOverlay extends StackPane {
    private final Label titleLabel = new Label("Prompt");
    private final Label messageLabel = new Label();
    private final TextField inputField = new TextField();
    private final Label hintLabel = new Label("Enter a name to continue.");
    private final Button cancelButton = new Button("Cancel");
    private final Button confirmButton = new Button("Confirm");
    private final VBox card = new VBox(10);

    private Consumer<String> onConfirm = value -> {};

    /** Creates a hidden prompt. Add it as the last child of the pane it should cover. */
    ActionEditorTextPromptOverlay() {
        setManaged(false);
        setVisible(false);
        setPickOnBounds(true);
        setMouseTransparent(false);
        setAlignment(Pos.CENTER);
        setStyle("-fx-background-color: rgba(6, 8, 12, 0.64);");

        titleLabel.setStyle("-fx-text-fill: #f0f0f0; -fx-font-size: 14px; -fx-font-weight: bold;");
        messageLabel.setWrapText(true);
        messageLabel.setStyle("-fx-text-fill: #b0b0b0; -fx-font-size: 11px;");

        inputField.setStyle(
            "-fx-background-color: #121212; -fx-text-fill: #e6e6e6; -fx-border-color: #3a3a3a; "
                + "-fx-border-radius: 4; -fx-background-radius: 4; -fx-padding: 6 8; -fx-font-size: 11px;");
        inputField.textProperty().addListener((obs, oldValue, newValue) -> refreshState());
        inputField.setOnAction(event -> {
            confirm();
            event.consume();
        });

        hintLabel.setWrapText(true);
        hintLabel.setStyle("-fx-text-fill: #7b7b7b; -fx-font-size: 10px;");

        cancelButton.setStyle(
            "-fx-background-color: #232323; -fx-text-fill: #d7d7d7; -fx-background-radius: 4; "
                + "-fx-border-color: #444444; -fx-border-radius: 4; -fx-padding: 5 12; -fx-font-size: 11px; -fx-cursor: hand;");
        cancelButton.setOnAction(event -> {
            hideOverlay();
            event.consume();
        });

        confirmButton.setStyle(
            "-fx-background-color: #3a3a3a; -fx-text-fill: #f2f2f2; -fx-background-radius: 4; "
                + "-fx-border-color: #575757; -fx-border-radius: 4; -fx-padding: 5 12; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;");
        confirmButton.setOnAction(event -> {
            confirm();
            event.consume();
        });

        HBox actions = new HBox(8, cancelButton, confirmButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        card.setMaxWidth(320);
        card.setFillWidth(true);
        card.setPadding(new Insets(12));
        card.setStyle(
            "-fx-background-color: #171717;"
                + "-fx-background-radius: 8;"
                + "-fx-border-color: #383838;"
                + "-fx-border-radius: 8;");
        VBox.setVgrow(inputField, Priority.NEVER);
        card.getChildren().setAll(titleLabel, messageLabel, inputField, hintLabel, actions);

        getChildren().setAll(card);

        setOnMouseClicked(event -> {
            if (event.getTarget() == this) {
                hideOverlay();
                event.consume();
            }
        });
        addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                hideOverlay();
                event.consume();
            }
        });

        refreshState();
    }

    /**
     * Shows the prompt and replaces the one that is showing. The text can only be confirmed if it isn't blank.
     *
     * @param title heading; blank or {@code null} for "Prompt"
     * @param message text above the field; blank or {@code null} for none
     * @param promptText hint shown while the field is empty
     * @param initialValue text to start with, which is selected; {@code null} for none
     * @param confirmLabel text of the confirm button; blank or {@code null} for "Confirm"
     * @param onConfirm receives the trimmed text after the prompt has closed, so it may open another prompt or
     *     dialog; it isn't called when the prompt is canceled
     */
    void showPrompt(
        String title,
        String message,
        String promptText,
        String initialValue,
        String confirmLabel,
        Consumer<String> onConfirm
    ) {
        titleLabel.setText(isBlank(title) ? "Prompt" : title.trim());
        messageLabel.setText(isBlank(message) ? "" : message.trim());
        messageLabel.setManaged(!messageLabel.getText().isBlank());
        messageLabel.setVisible(!messageLabel.getText().isBlank());
        inputField.setPromptText(isBlank(promptText) ? "" : promptText.trim());
        inputField.setText(initialValue == null ? "" : initialValue);
        confirmButton.setText(isBlank(confirmLabel) ? "Confirm" : confirmLabel.trim());
        this.onConfirm = onConfirm != null ? onConfirm : value -> {};
        refreshState();
        setVisible(true);
        setManaged(true);
        toFront();
        Platform.runLater(() -> {
            inputField.requestFocus();
            inputField.selectAll();
        });
    }

    /** Closes the prompt without confirming it and forgets the callback. */
    void hideOverlay() {
        inputField.clear();
        onConfirm = value -> {};
        setVisible(false);
        setManaged(false);
    }

    /** Returns whether the prompt is showing. */
    boolean isShowingOverlay() {
        return isVisible();
    }

    /**
     * Closes the prompt and hands over the trimmed text. If the text is blank, the prompt stays open and shows
     * the hint again. The callback is read before closing, because closing resets it.
     */
    private void confirm() {
        String value = normalize(inputField.getText());
        if (value.isBlank()) {
            refreshState();
            return;
        }
        Consumer<String> callback = onConfirm;
        hideOverlay();
        callback.accept(value);
    }

    /** Enables the confirm button and changes the hint, depending on whether the text could be confirmed now. */
    private void refreshState() {
        boolean valid = !normalize(inputField.getText()).isBlank();
        confirmButton.setDisable(!valid);
        hintLabel.setText(valid ? "Press Enter to confirm." : "Enter a non-empty name.");
    }

    /** Returns the trimmed text, never {@code null}. */
    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    /** Returns whether a text is {@code null} or has only whitespace. */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
