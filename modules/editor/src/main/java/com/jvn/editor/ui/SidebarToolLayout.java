package com.jvn.editor.ui;

import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Shared layout for editor tools, both in the dock and in a separate window. */
final class SidebarToolLayout {
  private SidebarToolLayout() {}

  /**
   * Creates the area at the top of a tool.
   *
   * @param heading row with title and help
   * @param controls further rows, such as a search field
   */
  static VBox header(HBox heading, Node... controls) {
    var header = new VBox(6, heading);
    header.getStyleClass().add("sidebar-tool-header");
    header.getChildren().addAll(controls);
    return header;
  }

  /** Creates the usual button for reading the contents again. */
  static Button refreshButton(String description, Runnable refresh) {
    var button = iconButton(AeroIcon.of(AeroIcon.Kind.REFRESH, 24), description, refresh);
    button.getStyleClass().addAll("aero-help-button", "aero-icon-button");
    return button;
  }

  /**
   * Creates a small square button that shows only an icon.
   *
   * @param description text for the tooltip and screen readers; may be blank
   * @param action what a click does, or {@code null} if it is set later
   */
  static Button iconButton(Region icon, String description, Runnable action) {
    var button = new Button("", icon);
    button.setContentDisplay(javafx.scene.control.ContentDisplay.GRAPHIC_ONLY);
    button.setMinSize(30, 30);
    button.setPrefSize(30, 30);
    button.setMaxSize(30, 30);
    if (description != null && !description.isBlank()) {
      button.setAccessibleText(description);
      button.setTooltip(new javafx.scene.control.Tooltip(description));
    }
    if (action != null) button.setOnAction(event -> action.run());
    return button;
  }

  /** Creates a wide button with an icon and text. */
  static Button actionButton(String text, Region icon, String tooltip, Runnable action) {
    var button = new Button(text, icon);
    button.setContentDisplay(javafx.scene.control.ContentDisplay.LEFT);
    button.setGraphicTextGap(6);
    button.setMinHeight(28);
    button.setMaxWidth(Double.MAX_VALUE);
    if (tooltip != null && !tooltip.isBlank()) {
      button.setTooltip(new javafx.scene.control.Tooltip(tooltip));
      button.setAccessibleText(tooltip);
    }
    if (action != null) button.setOnAction(event -> action.run());
    return button;
  }

  /** Creates the row with a title and the help button. */
  static HBox heading(Label title, Button help) {
    if (!title.getStyleClass().contains("sidebar-tool-title")) title.getStyleClass().add("sidebar-tool-title");
    title.setWrapText(true);
    title.setMinWidth(0);
    title.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(title, Priority.ALWAYS);
    var row = new HBox(6, title);
    row.setMinWidth(0);
    row.setAlignment(Pos.CENTER_LEFT);
    row.getStyleClass().add("sidebar-heading-row");
    row.getChildren().add(help);
    return row;
  }

  /**
   * Prepares a search field, and lets Ctrl+F or Cmd+F in the tool select it. The shortcut is left to others
   * while the field is hidden or disabled.
   *
   * @param tool the tool in which the shortcut works
   * @param field the search field
   * @param prompt text in the empty field
   */
  static void filter(Node tool, TextField field, String prompt) {
    filter(field, prompt);
    tool.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
      if (!event.isShortcutDown() || event.getCode() != KeyCode.F || event.isShiftDown() || event.isAltDown()) return;
      if (field.getScene() == null || field.isDisabled()) return;
      for (Node node = field; node != null; node = node.getParent()) if (!node.isVisible()) return;
      field.requestFocus();
      field.selectAll();
      event.consume();
    });
  }

  /**
   * Lets the user reach the results from the search field: Enter opens the selected or first one, and the down
   * arrow moves to the list.
   *
   * @param open opens the entry that is selected in the list
   */
  static void navigate(TextField field, javafx.scene.control.ListView<?> list, Runnable open) {
    field.setOnAction(e -> {
      if (list.getItems().isEmpty()) return;
      if (list.getSelectionModel().isEmpty()) list.getSelectionModel().selectFirst();
      open.run();
    });
    field.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
      if (e.getCode() != KeyCode.DOWN || list.getItems().isEmpty()) return;
      if (list.getSelectionModel().isEmpty()) list.getSelectionModel().selectFirst();
      list.requestFocus();
      list.scrollTo(list.getSelectionModel().getSelectedIndex());
      e.consume();
    });
  }

  /**
   * Puts buttons in a row that continues on the next line if there isn't enough room. No button gets narrower
   * than its text.
   */
  static Pane actions(javafx.scene.control.ButtonBase... buttons) {
    var pane = new javafx.scene.layout.FlowPane(5, 5, buttons);
    pane.setAlignment(Pos.CENTER_LEFT);
    pane.setMinWidth(0);
    pane.setPrefWrapLength(240);
    pane.getStyleClass().add("sidebar-actions");
    for (var button : buttons) {
      button.setFocusTraversable(true);
      button.setMinWidth(Region.USE_PREF_SIZE);
    }
    return pane;
  }

  /** Prepares a search field. Esc clears it. */
  static void filter(TextField field, String prompt) {
    field.setPromptText(prompt);
    field.setAccessibleText(prompt);
    field.getStyleClass().add("sidebar-tool-search-field");
    field.setOnKeyPressed(event -> {
      if (event.getCode() == KeyCode.ESCAPE && !field.getText().isEmpty()) {
        field.clear();
        event.consume();
      }
    });
  }

  /** A search field with another control beside it. In a narrow panel, the control moves below the field. */
  static final class FilterRow extends Pane {
    private static final double GAP = 6;
    private static final double MIN_FIELD_WIDTH = 136;
    private final TextField field;
    private final Region companion;

    FilterRow(TextField field, Region companion) {
      this.field = field;
      this.companion = companion;
      getChildren().addAll(field, companion);
      setMinWidth(0);
    }

    @Override public Orientation getContentBias() { return Orientation.HORIZONTAL; }

    @Override protected double computePrefWidth(double height) {
      return Math.max(MIN_FIELD_WIDTH, field.prefWidth(-1)) + GAP + companion.prefWidth(-1);
    }

    @Override protected double computePrefHeight(double width) {
      double fieldHeight = field.prefHeight(-1);
      double companionHeight = companion.prefHeight(-1);
      return stacked(width) ? fieldHeight + GAP + companionHeight : Math.max(fieldHeight, companionHeight);
    }

    @Override protected double computeMinHeight(double width) { return computePrefHeight(width); }

    /**
     * Returns whether the control is below the field at this width. A negative width means that it isn't known
     * yet.
     */
    private boolean stacked(double width) {
      return width >= 0 && width < MIN_FIELD_WIDTH + GAP + companion.prefWidth(-1);
    }

    @Override protected void layoutChildren() {
      double width = getWidth();
      double fieldHeight = snapSizeY(field.prefHeight(-1));
      double companionHeight = snapSizeY(companion.prefHeight(-1));
      if (stacked(width)) {
        field.resizeRelocate(0, 0, width, fieldHeight);
        companion.resizeRelocate(0, fieldHeight + GAP, width, companionHeight);
      } else {
        double companionWidth = snapSizeX(companion.prefWidth(-1));
        double fieldWidth = Math.max(0, width - GAP - companionWidth);
        field.resizeRelocate(0, snapPositionY((getHeight() - fieldHeight) / 2), fieldWidth, fieldHeight);
        companion.resizeRelocate(fieldWidth + GAP, snapPositionY((getHeight() - companionHeight) / 2),
            companionWidth, companionHeight);
      }
    }
  }
}
