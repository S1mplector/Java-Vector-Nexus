package com.jvn.editor.ui;

import static com.jvn.editor.ui.LayeredAssetNames.sanitizeId;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

/**
 * A list with a search field that opens in place of a combo box's own list, for boxes with many items. Create
 * one with {@link #installSearchableComboPopup}.
 *
 * <p>The combo box stays the owner of the items and the selection. The list copies the items when it opens;
 * {@link #refreshFromItems} takes over later changes. Everything runs on the JavaFX thread.
 */
final class SearchableComboPopup<T> {
  private final ComboBox<T> owner;
  private final SearchableComboAdapter<T> adapter;
  private final Popup popup = new Popup();
  private final VBox root = new VBox(6);
  private final TextField searchField = new TextField();
  private final ListView<T> listView = new ListView<>();
  /** Asked before the list opens, because clicks and keys can still arrive after the tool was closed. */
  private final BooleanSupplier disposed;
  private List<T> sourceItems = List.of();
  private BooleanSupplier beforeOpen = () -> true;

  /**
   * Builds the popup without showing it, and sets the keys of the search field and the list: Enter chooses,
   * Escape closes, and Down moves from the search field to the list.
   */
  private SearchableComboPopup(ComboBox<T> owner, SearchableComboAdapter<T> adapter, BooleanSupplier disposed) {
    this.owner = owner;
    this.disposed = disposed;
    this.adapter = adapter;
    popup.setAutoHide(true);
    popup.setHideOnEscape(true);
    popup.setAutoFix(true);

    root.setPadding(new Insets(6));
    root.setMinWidth(220);
    root.setStyle(
        "-fx-background-color: #161616;"
            + "-fx-border-color: #3a3a3a;"
            + "-fx-border-radius: 4;"
            + "-fx-background-radius: 4;");
    searchField.setPromptText("Search...");
    listView.setCellFactory(list -> createSearchableComboCell(adapter, false));
    listView.setPlaceholder(new Label("No matching items"));
    VBox.setVgrow(listView, Priority.ALWAYS);
    root.getChildren().setAll(searchField, listView);
    popup.getContent().setAll(root);

    searchField.textProperty().addListener((o, ov, nv) -> applyFilter());
    searchField.setOnKeyPressed(event -> {
      if (event.getCode() == KeyCode.DOWN) {
        if (!listView.getItems().isEmpty()) {
          listView.requestFocus();
          listView.getSelectionModel().select(Math.max(0, listView.getSelectionModel().getSelectedIndex()));
          listView.scrollTo(listView.getSelectionModel().getSelectedIndex());
        }
        event.consume();
      } else if (event.getCode() == KeyCode.ENTER) {
        commitSelection();
        event.consume();
      } else if (event.getCode() == KeyCode.ESCAPE) {
        hide();
        owner.requestFocus();
        event.consume();
      }
    });

    listView.setOnMouseClicked(event -> {
      if (event.getButton() != MouseButton.PRIMARY) return;
      commitSelection();
      event.consume();
    });
    listView.setOnKeyPressed(event -> {
      if (event.getCode() == KeyCode.ENTER) {
        commitSelection();
        event.consume();
      } else if (event.getCode() == KeyCode.ESCAPE) {
        hide();
        owner.requestFocus();
        event.consume();
      }
    });
  }

  /**
   * Changes the texts for a certain kind of item.
   *
   * @param searchPrompt hint in the empty search field
   * @param nothingFound text shown in place of the list when nothing matches
   */
  void setTexts(String searchPrompt, String nothingFound) {
    searchField.setPromptText(searchPrompt);
    listView.setPlaceholder(new Label(nothingFound));
  }

  /** Runs an action each time before the list opens, such as updating the items. The list stays closed if it returns false. */
  void setBeforeOpen(BooleanSupplier action) {
    beforeOpen = action;
  }

  /**
   * Opens the list, unless the box is disabled, its tool has been closed or the action from
   * {@link #setBeforeOpen} doesn't allow it.
   */
  void open() {
    if (disposed.getAsBoolean() || owner.isDisabled() || !beforeOpen.getAsBoolean()) return;
    show();
  }

  /** Closes the list if it is open, otherwise opens it. */
  private void toggle() {
    if (isShowing()) {
      hide();
    } else {
      open();
    }
  }

  /** Returns true while the list is open. */
  boolean isShowing() {
    return popup.isShowing();
  }

  /**
   * Opens the list below the combo box with an empty search and the current value selected. The list is at
   * least as wide as the box. Nothing opens while the box isn't part of a window.
   */
  private void show() {
    if (owner.isShowing()) {
      owner.hide();
    }
    sourceItems = new ArrayList<>(owner.getItems());
    searchField.clear();
    applyFilter();
    selectCurrentValue();

    Bounds bounds = owner.localToScreen(owner.getBoundsInLocal());
    if (bounds == null) return;
    double width = Math.max(280.0, bounds.getWidth());
    root.setPrefWidth(width);
    root.setMaxWidth(width);
    searchField.setPrefWidth(width - 12);
    listView.setPrefWidth(width - 12);
    listView.setPrefHeight(Math.min(360.0, Math.max(160.0, listView.getItems().size() * 28.0 + 8.0)));

    popup.show(owner, bounds.getMinX(), bounds.getMaxY());
    Platform.runLater(searchField::requestFocus);
  }

  /** Closes the list without changing the selection. */
  void hide() {
    popup.hide();
  }

  /** Takes over the combo box's current items while keeping the search text. Does nothing while the list is closed. */
  void refreshFromItems() {
    if (!isShowing()) return;
    sourceItems = new ArrayList<>(owner.getItems());
    applyFilter();
    selectCurrentValue();
  }

  /** Lists only the items that match the search text. */
  private void applyFilter() {
    List<T> filtered = new ArrayList<>();
    String query = searchField.getText();
    for (T item : sourceItems) {
      if (adapter.matches().test(item, query)) {
        filtered.add(item);
      }
    }
    listView.getItems().setAll(filtered);
    if (!filtered.isEmpty() && listView.getSelectionModel().isEmpty()) {
      listView.getSelectionModel().select(0);
    }
  }

  /** Selects the combo box's value in the list, or the first item if it isn't listed. */
  private void selectCurrentValue() {
    T current = owner.getValue();
    if (current == null) {
      if (!listView.getItems().isEmpty()) {
        listView.getSelectionModel().select(0);
        listView.scrollTo(0);
      }
      return;
    }
    int index = listView.getItems().indexOf(current);
    if (index >= 0) {
      listView.getSelectionModel().select(index);
      listView.scrollTo(index);
    } else if (!listView.getItems().isEmpty()) {
      listView.getSelectionModel().select(0);
      listView.scrollTo(0);
    }
  }

  /** Passes the selected item to the combo box, fires its action if the value changed, and closes the list. */
  private void commitSelection() {
    T selected = listView.getSelectionModel().getSelectedItem();
    if (selected == null) return;
    T previous = owner.getValue();
    owner.getSelectionModel().select(selected);
    if (!Objects.equals(previous, owner.getValue())) {
      owner.fireEvent(new ActionEvent());
    }
    hide();
    owner.requestFocus();
  }

  /**
   * Replaces a box's own list with a searchable one. The box gets cells with the texts of the adapter, and
   * mouse clicks and the keys Down, Up, Space, Enter and F4 open the new list.
   *
   * <p>This sets {@code onShowing} and {@code onHidden} of the box, so callers must not use them.
   *
   * @param box box to change; it stops being editable
   * @param adapter texts and matching of the items
   * @param disposed returns {@code true} once the tool was closed. From then on, nothing opens.
   * @return the list, or {@code null} if {@code box} or {@code adapter} is {@code null}
   */
  static <T> SearchableComboPopup<T> installSearchableComboPopup(
      ComboBox<T> box, SearchableComboAdapter<T> adapter, BooleanSupplier disposed) {
    if (box == null || adapter == null) return null;
    box.setEditable(false);
    box.setVisibleRowCount(14);
    box.setButtonCell(createSearchableComboCell(adapter, true));
    box.setCellFactory(list -> createSearchableComboCell(adapter, false));
    SearchableComboPopup<T> popup = new SearchableComboPopup<>(box, adapter, disposed);
    box.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
      if (disposed.getAsBoolean() || box.isDisabled() || event.getButton() != MouseButton.PRIMARY) return;
      event.consume();
      box.requestFocus();
      Platform.runLater(() -> {
        if (!disposed.getAsBoolean() && !box.isDisabled()) {
          popup.toggle();
        }
      });
    });
    box.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
      if (disposed.getAsBoolean() || box.isDisabled() || event.getButton() != MouseButton.PRIMARY) return;
      event.consume();
    });
    box.addEventFilter(MouseEvent.MOUSE_CLICKED, event -> {
      if (disposed.getAsBoolean() || box.isDisabled() || event.getButton() != MouseButton.PRIMARY) return;
      event.consume();
    });
    box.setOnShowing(event -> {
      event.consume();
      popup.hide();
    });
    box.setOnHidden(event -> popup.hide());
    box.showingProperty().addListener((obs, wasShowing, showing) -> {
      if (!showing || disposed.getAsBoolean()) return;
      Platform.runLater(() -> {
        if (box.isShowing()) {
          box.hide();
        }
      });
    });
    // A filter runs before the box's own keys, where Up and Down would change the selection.
    box.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
      if (disposed.getAsBoolean() || box.isDisabled()) return;
      if (event.getCode() == KeyCode.DOWN
          || event.getCode() == KeyCode.UP
          || event.getCode() == KeyCode.SPACE
          || event.getCode() == KeyCode.ENTER
          || event.getCode() == KeyCode.F4) {
        event.consume();
        popup.open();
      } else if (event.getCode() == KeyCode.ESCAPE) {
        popup.hide();
      }
    });
    return popup;
  }

  /** Creates a cell with the adapter's text for the closed box or for the open list. */
  private static <T> ListCell<T> createSearchableComboCell(SearchableComboAdapter<T> adapter, boolean buttonCell) {
    return new ListCell<>() {
      @Override
      protected void updateItem(T item, boolean empty) {
        super.updateItem(item, empty);
        if (empty || item == null) {
          setText(null);
          setTooltip(null);
          return;
        }
        String text = buttonCell ? adapter.buttonText().apply(item) : adapter.popupText().apply(item);
        String tooltip = adapter.tooltipText().apply(item);
        setText(text == null || text.isBlank() ? null : text);
        setTooltip(tooltip == null || tooltip.isBlank() ? null : new Tooltip(tooltip));
      }
    };
  }

  /**
   * Returns whether a text contains the search. If it doesn't as typed, both are compared again with
   * underscores in place of all separators, so {@code eyes open} finds {@code eyes/open} and {@code Eyes_Open}.
   * Case doesn't matter, and a blank search matches everything.
   */
  static boolean matchesSearchableText(String text, String query) {
    String value = text == null ? "" : text.trim();
    String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    if (normalizedQuery.isBlank()) return true;
    String lower = value.toLowerCase(Locale.ROOT);
    if (lower.contains(normalizedQuery)) return true;
    String sanitizedValue = sanitizeId(value.replace('/', ' '));
    String sanitizedQuery = sanitizeId(normalizedQuery);
    return !sanitizedQuery.isBlank() && sanitizedValue.contains(sanitizedQuery);
  }
}
