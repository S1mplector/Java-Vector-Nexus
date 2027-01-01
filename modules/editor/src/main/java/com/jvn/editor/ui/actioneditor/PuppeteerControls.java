package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.PuppeteerAeroIcon;

import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/** The look of the buttons, labels and cards shared by the Puppeteer window and its dialogs. */
final class PuppeteerControls {
    private PuppeteerControls() {}

    /** Style of an ordinary button. */
    static final String STYLE_BTN_DARK =
        "-fx-background-color: #2a2a2a; -fx-text-fill: #e6e6e6; -fx-background-radius: 4; " +
        "-fx-border-color: #3a3a3a; -fx-border-radius: 4; -fx-padding: 4 10; -fx-font-size: 11px; -fx-cursor: hand;";
    /** Style of a dialog's or panel's main button. */
    static final String STYLE_BTN_ACCENT =
        "-fx-background-color: #4da3ff; -fx-text-fill: #0a0a0a; -fx-background-radius: 4; " +
        "-fx-border-color: #5bb3ff; -fx-border-radius: 4; -fx-padding: 4 10; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;";
    /** Style of a green button. */
    static final String STYLE_BTN_GREEN =
        "-fx-background-color: #58d68d; -fx-text-fill: #0a0a0a; -fx-background-radius: 4; " +
        "-fx-border-color: #68e69d; -fx-border-radius: 4; -fx-padding: 4 10; -fx-font-size: 11px; -fx-font-weight: bold; -fx-cursor: hand;";
    /** Style of text fields, also used for combo boxes. */
    static final String STYLE_TEXT_FIELD =
        "-fx-background-color: #1a1a1a; -fx-text-fill: #e6e6e6; -fx-border-color: #3a3a3a; " +
        "-fx-border-radius: 3; -fx-background-radius: 3; -fx-padding: 3 6; -fx-font-size: 11px;";
    /** Style of a card in the sidebar. */
    static final String STYLE_SIDEBAR_CARD =
        "-fx-background-color: #151515; -fx-border-color: #2f2f2f; -fx-border-radius: 8; "
            + "-fx-background-radius: 8; -fx-padding: 10 12;";
    /** Style of a card's title. */
    static final String STYLE_SIDEBAR_CARD_TITLE =
        "-fx-text-fill: #efefef; -fx-font-size: 12px; -fx-font-weight: bold;";
    /** Style of small gray text, such as the title above a value. */
    static final String STYLE_SIDEBAR_META_LABEL =
        "-fx-text-fill: #afaead; -fx-font-size: 11px; -fx-font-weight: normal;";
    /** Style of a value in the sidebar. */
    static final String STYLE_SIDEBAR_VALUE_LABEL =
        "-fx-text-fill: #f0f0f0; -fx-font-size: 12px;";

    /**
     * Creates a toolbar button of 36 by 32 pixels that shows only an icon. It can't be reached with the Tab
     * key.
     *
     * @param iconClass the icon to show
     * @param tooltip description that appears under the mouse and is read by screen readers
     */
    static Button makeToolbarIconButton(Region iconClass, String tooltip) {
        Button btn = new Button();
        btn.getStyleClass().add("puppeteer-toolbar-icon-button");
        btn.setText("");
        btn.setGraphic(iconClass);
        installToolbarTooltip(btn, tooltip);
        btn.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        btn.setGraphicTextGap(0);
        btn.setMnemonicParsing(false);
        btn.setMinSize(36, 32);
        btn.setPrefSize(36, 32);
        btn.setMaxSize(36, 32);
        btn.setFocusTraversable(false);
        return btn;
    }

    /** Returns a Puppeteer icon in the size used in toolbars. */
    static PuppeteerAeroIcon puppeteerAeroIcon(
        PuppeteerAeroIcon.Kind kind) {
        return PuppeteerAeroIcon.of(kind, 23);
    }

    /**
     * Creates a toolbar button like {@link #makeToolbarIconButton} with the style class for actions that finish
     * the work.
     */
    static Button makeToolbarSuccessIconButton(Region iconClass, String tooltip) {
        Button btn = makeToolbarIconButton(iconClass, tooltip);
        btn.getStyleClass().add("puppeteer-toolbar-icon-button-success");
        return btn;
    }

    /**
     * Creates a toolbar button that stays pressed. It has the same size and behavior as
     * {@link #makeToolbarIconButton}.
     */
    static ToggleButton makeToolbarIconToggle(Region iconClass, String tooltip) {
        ToggleButton toggle = new ToggleButton();
        toggle.getStyleClass().add("puppeteer-toolbar-icon-toggle");
        toggle.setText("");
        toggle.setGraphic(iconClass);
        installToolbarTooltip(toggle, tooltip);
        toggle.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        toggle.setGraphicTextGap(0);
        toggle.setMnemonicParsing(false);
        toggle.setMinSize(36, 32);
        toggle.setPrefSize(36, 32);
        toggle.setMaxSize(36, 32);
        toggle.setFocusTraversable(false);
        return toggle;
    }

    /**
     * Adds a tooltip that appears after 220 ms and stays for up to 8 seconds. Its text also becomes the
     * control's accessible text.
     */
    static void installToolbarTooltip(ButtonBase control, String tooltipText) {
        Tooltip tooltip = new Tooltip(tooltipText);
        tooltip.setShowDelay(Duration.millis(220));
        tooltip.setShowDuration(Duration.seconds(8));
        tooltip.setHideDelay(Duration.millis(80));
        control.setTooltip(tooltip);
        control.setAccessibleText(tooltipText);
        control.setAccessibleHelp(tooltipText);
    }

    /** Creates a small gray label for toolbars and dialogs. */
    static Label makeToolbarLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: #a0a0a0; -fx-font-size: 11px;");
        return lbl;
    }

    /**
     * Creates one choice of an audio channel.
     *
     * @param channel the channel, which is also the button's text
     */
    static RadioButton buildChannelButton(String channel, ToggleGroup group, boolean selected) {
        RadioButton button = new RadioButton(channel);
        button.setToggleGroup(group);
        button.setSelected(selected);
        button.setStyle("-fx-text-fill: #d7d7d7; -fx-font-size: 11px;");
        return button;
    }

    /** Creates an empty area of a fixed width to separate controls. */
    static Region spacer(double width) {
        Region r = new Region();
        r.setMinWidth(width);
        r.setPrefWidth(width);
        return r;
    }

    /** Creates a small bold heading. */
    static Label sectionLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #c0c0c0; -fx-font-size: 10px; -fx-font-weight: bold;");
        return label;
    }
}
