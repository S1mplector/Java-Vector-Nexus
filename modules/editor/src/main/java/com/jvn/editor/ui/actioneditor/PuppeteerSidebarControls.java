package com.jvn.editor.ui.actioneditor;

import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_BTN_DARK;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_SIDEBAR_CARD;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_SIDEBAR_CARD_TITLE;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_SIDEBAR_META_LABEL;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_SIDEBAR_VALUE_LABEL;
import static com.jvn.editor.ui.actioneditor.PuppeteerControls.STYLE_TEXT_FIELD;

import java.util.Locale;

import com.jvn.editor.ui.SidebarToolHelp;

import javafx.stage.Window;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Builds the cards, fields and buttons of Puppeteer's sidebar, and reads and fills its number fields.
 *
 * <p>{@link PuppeteerWindow} puts the sidebar together from these parts. They share the styles in
 * {@link PuppeteerControls}, so a card built here looks like all others. The methods keep no state; the window
 * holds on to the controls and decides what they do.
 *
 * <p>The sidebar shows values of the selected entity and is refreshed while the user may be typing.
 * {@link #setSidebarFieldValue} and {@link #clearSidebarFieldValue} therefore leave a field with the focus
 * alone, and only {@link #forceSidebarFieldValue} overwrites it. For use on the JavaFX thread.
 */
final class PuppeteerSidebarControls {
    private PuppeteerSidebarControls() {}

    /** Stacks the content in a pane that scrolls vertically. */
    static ScrollPane buildSidebarTabContent(Node... content) {
        VBox body = new VBox(10);
        body.setPadding(new Insets(8));
        body.setFillWidth(true);
        body.setMinWidth(0);
        if (content != null) {
            body.getChildren().addAll(content);
        }

        ScrollPane scrollPane = new ScrollPane(body);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setPannable(false);
        scrollPane.setMinWidth(0);
        scrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return scrollPane;
    }

    /** Creates an empty field with a hint. */
    static TextField buildSidebarNumberField(String prompt) {
        TextField field = new TextField();
        field.setPromptText(prompt);
        field.setStyle(STYLE_TEXT_FIELD);
        field.setMinWidth(0);
        field.setPrefWidth(90);
        javafx.scene.layout.GridPane.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    /** Creates a narrow field, for matrices. */
    static TextField buildSidebarCompactNumberField(String prompt) {
        TextField field = buildSidebarNumberField(prompt);
        field.setPrefWidth(48);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    /** Creates a small explanation that wraps. */
    static Label createSidebarHintLabel(String text) {
        Label label = new Label(text);
        label.setStyle(STYLE_SIDEBAR_META_LABEL + " -fx-font-weight: normal;");
        label.setWrapText(true);
        return label;
    }

    /** Creates a card with a title and a help button. {@code owner} is the window that the help opens over. */
    static VBox buildSidebarCard(Window owner, String title, String helpText, Node... content) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle(STYLE_SIDEBAR_CARD_TITLE);
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titleLabel, Priority.ALWAYS);
        HBox titleRow = new HBox(4, titleLabel, SidebarToolHelp.button(owner, title, helpText));
        titleRow.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(6);
        card.setStyle(STYLE_SIDEBAR_CARD);
        card.setMinWidth(0);
        card.getChildren().add(titleRow);
        if (content != null) {
            card.getChildren().addAll(content);
        }
        return card;
    }

    /** Keep related values aligned without consuming two lines per field. */
    static HBox buildSidebarInfoBlock(String title, Label valueLabel) {
        Label titleLabel = new Label(title);
        titleLabel.setStyle(STYLE_SIDEBAR_META_LABEL);
        titleLabel.setPrefWidth(82);
        titleLabel.setWrapText(true);
        valueLabel.setMinWidth(0);
        HBox.setHgrow(valueLabel, Priority.ALWAYS);
        HBox block = new HBox(6, titleLabel, valueLabel);
        block.setAlignment(Pos.BASELINE_LEFT);
        block.setMinWidth(0);
        return block;
    }

    /** Creates a label that shows a dash until it is filled. */
    static Label buildSidebarValueLabel() {
        Label label = new Label("-");
        label.setStyle(STYLE_SIDEBAR_VALUE_LABEL);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    /** Creates a button as wide as its column. Action and tooltip can be null. */
    static Button buildSidebarActionButton(String text, Runnable action, String tooltip) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER);
        button.setWrapText(true);
        button.setMinWidth(0);
        button.setPrefWidth(100);
        button.setStyle(STYLE_BTN_DARK);
        if (tooltip != null && !tooltip.isBlank()) {
            button.setTooltip(new Tooltip(tooltip));
        }
        button.setOnAction(event -> {
            if (action != null) {
                action.run();
            }
            event.consume();
        });
        return button;
    }

    /** Puts buttons side by side. Null ones are left out. */
    static HBox buildSidebarButtonRow(Button... buttons) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinWidth(0);
        if (buttons != null) {
            for (Button button : buttons) {
                if (button == null) continue;
                HBox.setHgrow(button, Priority.ALWAYS);
                row.getChildren().add(button);
            }
        }
        return row;
    }

    /** Returns the field's number, or the fallback if it is blank or not a number. */
    static double parseSidebarFieldValue(TextField field, double fallback) {
        if (field == null) return fallback;
        String text = field.getText();
        if (text == null || text.isBlank()) return fallback;
        try {
            double value = NumberFields.parse(text.trim());
            return Double.isFinite(value) ? value : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    /** Shows a number, unless the user is typing in the field. */
    static void setSidebarFieldValue(TextField field, double value) {
        if (field == null || field.isFocused()) return;
        field.setText(formatSidebarNumber(value));
    }

    /** Shows a number even if the user is typing in the field. */
    static void forceSidebarFieldValue(TextField field, double value) {
        if (field == null) return;
        field.setText(formatSidebarNumber(value));
    }

    /** Empties the field, unless the user is typing in it. */
    static void clearSidebarFieldValue(TextField field) {
        if (field == null || field.isFocused()) return;
        field.clear();
    }

    /** Writes a number with up to three decimals, without trailing zeros. */
    static String formatSidebarNumber(double value) {
        if (!Double.isFinite(value)) return "0";
        String text = String.format(Locale.ROOT, "%.3f", value);
        while (text.contains(".") && text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.endsWith(".")) {
            text = text.substring(0, text.length() - 1);
        }
        return "-0".equals(text) ? "0" : text;
    }

    /** Shows a card, or hides it so that it takes no space. */
    static void setSidebarCardVisible(VBox card, boolean visible) {
        if (card == null) return;
        card.setVisible(visible);
        card.setManaged(visible);
    }
}
