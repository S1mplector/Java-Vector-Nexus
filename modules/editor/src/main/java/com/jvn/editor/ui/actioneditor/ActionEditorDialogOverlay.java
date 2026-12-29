package com.jvn.editor.ui.actioneditor;

import java.util.ArrayList;
import java.util.List;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A dialog drawn on top of a Puppeteer window instead of in a window of its own. It darkens the window and
 * shows a card with a title, a message, any content and a row of buttons. Escape and a click outside the card
 * close it without running an action.
 *
 * <p>One overlay is created per window and reused: each call of {@link #showDialog} or
 * {@link #showCompactDialog} replaces what is showing. Dialogs aren't stacked and nothing waits for an answer,
 * so everything that depends on the user's choice belongs in the actions of the buttons. All methods must be
 * called on the JavaFX application thread.
 */
public final class ActionEditorDialogOverlay extends StackPane {
    /** The look of a button, which shows how important or risky its action is. */
    enum ButtonStyle {
        NEUTRAL,
        ACCENT,
        DANGER
    }

    /**
     * A button of the dialog and what it does. Instances don't change; methods such as {@link #defaultFocus}
     * return changed copies, so that they can be chained to the factory methods.
     */
    public static final class ActionSpec {
        private final String label;
        private final ButtonStyle style;
        private final boolean closeOnAction;
        private final boolean defaultFocus;
        private final Runnable action;

        /**
         * Creates a button from all its settings.
         *
         * @param label text on the button; blank or {@code null} for "OK"
         * @param style look of the button; {@code null} for {@link ButtonStyle#NEUTRAL}
         * @param closeOnAction whether the dialog closes before the action runs
         * @param defaultFocus whether the button has the focus when the dialog opens
         * @param action what the button does; {@code null} for nothing
         */
        private ActionSpec(
            String label,
            ButtonStyle style,
            boolean closeOnAction,
            boolean defaultFocus,
            Runnable action
        ) {
            this.label = label == null || label.isBlank() ? "OK" : label.trim();
            this.style = style == null ? ButtonStyle.NEUTRAL : style;
            this.closeOnAction = closeOnAction;
            this.defaultFocus = defaultFocus;
            this.action = action != null ? action : () -> {};
        }

        /** Returns a plain button that closes the dialog before it runs its action. */
        public static ActionSpec neutral(String label, Runnable action) {
            return new ActionSpec(label, ButtonStyle.NEUTRAL, true, false, action);
        }

        /**
         * Returns a highlighted button that has the focus at first and closes the dialog before it runs its
         * action.
         */
        static ActionSpec accent(String label, Runnable action) {
            return new ActionSpec(label, ButtonStyle.ACCENT, true, true, action);
        }

        /**
         * Returns a button in a warning color that closes the dialog before it runs its action. It doesn't get
         * the focus unless it is the first button and no other asks for it.
         */
        public static ActionSpec danger(String label, Runnable action) {
            return new ActionSpec(label, ButtonStyle.DANGER, true, false, action);
        }

        /** Returns a button that leaves the dialog open, for actions such as checking or copying what is shown. */
        static ActionSpec stayOpen(String label, ButtonStyle style, Runnable action) {
            return new ActionSpec(label, style, false, false, action);
        }

        /** Returns a copy that closes the dialog, or leaves it open, before it runs its action. */
        ActionSpec closeOnAction(boolean value) {
            return new ActionSpec(label, style, value, defaultFocus, action);
        }

        /**
         * Returns a copy that has or doesn't have the focus when the dialog opens. If several buttons of a
         * dialog ask for the focus, the last one gets it.
         */
        public ActionSpec defaultFocus(boolean value) {
            return new ActionSpec(label, style, closeOnAction, value, action);
        }
    }

    private static final String STYLE_CARD =
        "-fx-background-color: #171717;"
            + "-fx-background-radius: 10;"
            + "-fx-border-color: #383838;"
            + "-fx-border-radius: 10;";
    private static final String STYLE_BUTTON_NEUTRAL =
        "-fx-background-color: #232323; -fx-text-fill: #d7d7d7; -fx-background-radius: 4; "
            + "-fx-border-color: #444444; -fx-border-radius: 4; -fx-padding: 5 12; -fx-font-size: 11px; -fx-cursor: hand;";
    private static final String STYLE_BUTTON_ACCENT =
        "-fx-background-color: #3a3a3a; -fx-text-fill: #f2f2f2; -fx-background-radius: 4; "
            + "-fx-border-color: #575757; -fx-border-radius: 4; -fx-padding: 5 12; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;";
    private static final String STYLE_BUTTON_DANGER =
        "-fx-background-color: #6d2f3a; -fx-text-fill: #ffe3e7; -fx-background-radius: 4; "
            + "-fx-border-radius: 4; -fx-padding: 5 12; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;";

    private final Label titleLabel = new Label("Dialog");
    private final Label messageLabel = new Label();
    private final VBox bodyBox = new VBox(10);
    private final HBox actionsBox = new HBox(8);
    private final VBox card = new VBox(12);
    private final ScrollPane bodyScroll = new ScrollPane();

    private final List<Button> actionButtons = new ArrayList<>();

    /** Creates a hidden overlay. Add it as the last child of the pane it should cover. */
    ActionEditorDialogOverlay() {
        setManaged(false);
        setVisible(false);
        setPickOnBounds(true);
        setMouseTransparent(false);
        setAlignment(Pos.CENTER);
        setStyle("-fx-background-color: rgba(6, 8, 12, 0.64);");

        titleLabel.setStyle("-fx-text-fill: #f0f0f0; -fx-font-size: 14px; -fx-font-weight: bold;");
        messageLabel.setWrapText(true);
        messageLabel.setStyle("-fx-text-fill: #b0b0b0; -fx-font-size: 11px;");

        bodyBox.setFillWidth(true);

        bodyScroll.setFitToWidth(true);
        bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        bodyScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        bodyScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        bodyScroll.setContent(bodyBox);
        VBox.setVgrow(bodyScroll, Priority.ALWAYS);

        actionsBox.setAlignment(Pos.CENTER_RIGHT);

        card.setMaxWidth(560);
        card.setMaxHeight(620);
        card.setFillWidth(true);
        card.setPadding(new Insets(14));
        card.setStyle(STYLE_CARD);
        card.getChildren().setAll(titleLabel, messageLabel, bodyScroll, actionsBox);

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
    }

    /**
     * Shows a dialog and replaces the one that is showing. The card grows with its content up to 560 by 620
     * pixels; larger content can be scrolled vertically.
     *
     * @param title heading; blank or {@code null} for "Dialog"
     * @param message text above the content; blank or {@code null} for none
     * @param content main part of the dialog, or {@code null}
     * @param actions buttons from left to right; without any, there is one that closes the dialog
     */
    public void showDialog(String title, String message, Node content, ActionSpec... actions) {
        configureCardSize(false);
        showDialogContent(title, message, content, actions);
    }

    /** Shows a dialog like {@link #showDialog}, but with a card of 580 by 560 pixels whatever its content is. */
    public void showCompactDialog(String title, String message, Node content, ActionSpec... actions) {
        configureCardSize(true);
        showDialogContent(title, message, content, actions);
    }

    /**
     * Fills the card and makes the overlay visible in front of its siblings. The focus is requested later on
     * the JavaFX application thread, because a button can't take it before it has been laid out. It goes to the
     * last button that asks for it, otherwise to the first one.
     */
    private void showDialogContent(String title, String message, Node content, ActionSpec... actions) {
        titleLabel.setText(title == null || title.isBlank() ? "Dialog" : title.trim());
        String normalizedMessage = message == null ? "" : message.trim();
        messageLabel.setText(normalizedMessage);
        messageLabel.setManaged(!normalizedMessage.isBlank());
        messageLabel.setVisible(!normalizedMessage.isBlank());

        bodyBox.getChildren().clear();
        if (content != null) {
            bodyBox.getChildren().add(content);
        }
        bodyScroll.setVisible(content != null);
        bodyScroll.setManaged(content != null);

        actionsBox.getChildren().clear();
        actionButtons.clear();

        ActionSpec[] effective = (actions == null || actions.length == 0)
            ? new ActionSpec[]{ActionSpec.accent("Close", this::hideOverlay)}
            : actions;

        Button focusTarget = null;
        for (ActionSpec spec : effective) {
            Button button = new Button(spec.label);
            button.setStyle(styleFor(spec.style));
            button.setOnAction(event -> {
                if (spec.closeOnAction) {
                    hideOverlay();
                }
                spec.action.run();
                event.consume();
            });
            actionButtons.add(button);
            actionsBox.getChildren().add(button);
            if (focusTarget == null || spec.defaultFocus) {
                focusTarget = button;
            }
        }

        setVisible(true);
        setManaged(true);
        toFront();

        Button initialFocus = focusTarget;
        Platform.runLater(() -> {
            if (initialFocus != null) {
                initialFocus.requestFocus();
            } else {
                card.requestFocus();
            }
        });
    }

    /** Sets the size of the card. A compact card has a fixed size, and the usual one only a largest size. */
    private void configureCardSize(boolean compact) {
        card.setPrefWidth(compact ? 580 : Region.USE_COMPUTED_SIZE);
        card.setMaxWidth(compact ? 580 : 560);
        card.setPrefHeight(compact ? 560 : Region.USE_COMPUTED_SIZE);
        card.setMaxHeight(compact ? 560 : 620);
    }

    /**
     * Closes the dialog and removes its content and buttons. No action runs. Calling it while nothing is
     * showing does no harm.
     */
    public void hideOverlay() {
        setVisible(false);
        setManaged(false);
        bodyBox.getChildren().clear();
        actionsBox.getChildren().clear();
        actionButtons.clear();
    }

    /** Returns whether a dialog is showing. */
    boolean isShowingOverlay() {
        return isVisible();
    }

    /** Returns the CSS of a button style. */
    private static String styleFor(ButtonStyle style) {
        return switch (style) {
            case ACCENT -> STYLE_BUTTON_ACCENT;
            case DANGER -> STYLE_BUTTON_DANGER;
            case NEUTRAL -> STYLE_BUTTON_NEUTRAL;
        };
    }
}
