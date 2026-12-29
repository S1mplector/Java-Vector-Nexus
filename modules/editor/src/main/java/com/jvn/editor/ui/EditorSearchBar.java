package com.jvn.editor.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.fxmisc.richtext.CodeArea;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Bar for finding and replacing text in a code editor. {@link EditorSearchPanel} opens and closes it.
 *
 * <p>The search ignores case and runs again with each letter that is typed. The current match is shown by
 * selecting it in the editor, so searching moves the caret; the others are only counted. Enter goes to the next
 * match and Shift+Enter to the previous one.
 *
 * <p>The positions of the matches are those of the last search. If the text is edited while the bar is open,
 * they are only updated by the next search or replacement. Replacing checks the current text first.
 */
public class EditorSearchBar extends VBox {
  private final TextField searchField = new TextField();
  private final TextField replaceField = new TextField();
  private final Label statusLabel = new Label("");
  private final Button prevButton = new Button("", CssIcon.arrowLeft("#d6dbe5"));
  private final Button nextButton = new Button("", CssIcon.arrowRight("#d6dbe5"));
  private final Button replaceButton = new Button("Replace");
  private final Button replaceAllButton = new Button("All");
  private final Button closeButton = new Button("", CssIcon.clearX("#d6dbe5"));
  private final HBox findRow = new HBox(8);
  private final HBox replaceRow = new HBox(8);

  private CodeArea codeArea;
  /** Start and end offset of each match of the last search, in the order of the text. They never overlap. */
  private List<int[]> matches = new ArrayList<>();
  /** Index of the selected match in {@link #matches}, or -1 if there is none. */
  private int currentMatchIndex = -1;
  private Runnable onClose;
  private boolean replaceVisible = false;

  public EditorSearchBar() {
    setSpacing(2);
    setPadding(new Insets(6, 10, 6, 10));
    getStyleClass().add("editor-search-bar");

    searchField.setPromptText("Find...");
    searchField.getStyleClass().add("editor-search-field");
    searchField.setTooltip(new Tooltip("Find text in the current editor"));
    searchField.setPrefWidth(200);
    HBox.setHgrow(searchField, Priority.NEVER);

    replaceField.setPromptText("Replace...");
    replaceField.getStyleClass().add("editor-search-field");
    replaceField.setTooltip(new Tooltip("Replacement text for the current match"));
    replaceField.setPrefWidth(200);
    HBox.setHgrow(replaceField, Priority.NEVER);

    searchField.textProperty().addListener((obs, oldVal, newVal) -> performSearch());
    searchField.setOnKeyPressed(e -> {
      if (e.getCode() == KeyCode.ENTER) {
        if (e.isShiftDown()) {
          findPrevious();
        } else {
          findNext();
        }
        e.consume();
      } else if (e.getCode() == KeyCode.ESCAPE) {
        if (onClose != null) onClose.run();
        e.consume();
      }
    });

    replaceField.setOnKeyPressed(e -> {
      if (e.getCode() == KeyCode.ENTER) {
        replaceCurrent();
        e.consume();
      } else if (e.getCode() == KeyCode.ESCAPE) {
        if (onClose != null) onClose.run();
        e.consume();
      }
    });

    prevButton.setOnAction(e -> findPrevious());
    nextButton.setOnAction(e -> findNext());
    replaceButton.setOnAction(e -> replaceCurrent());
    replaceAllButton.setOnAction(e -> replaceAll());
    closeButton.setOnAction(e -> {
      if (onClose != null) onClose.run();
    });

    statusLabel.getStyleClass().add("editor-search-status");
    statusLabel.setMinWidth(80);

    prevButton.getStyleClass().add("editor-search-button");
    nextButton.getStyleClass().add("editor-search-button");
    replaceButton.getStyleClass().add("editor-search-button");
    replaceAllButton.getStyleClass().add("editor-search-button");
    closeButton.getStyleClass().add("editor-search-button");
    prevButton.setTooltip(new Tooltip("Find previous match (Shift+Enter)"));
    nextButton.setTooltip(new Tooltip("Find next match (Enter)"));
    replaceButton.setTooltip(new Tooltip("Replace the current match"));
    replaceAllButton.setTooltip(new Tooltip("Replace all matches"));
    closeButton.setTooltip(new Tooltip("Close find bar (Esc)"));

    findRow.setAlignment(Pos.CENTER_LEFT);
    Label findLabel = new Label("Find:");
    findLabel.getStyleClass().add("editor-search-label");
    findRow.getChildren().addAll(
        findLabel,
        searchField,
        prevButton,
        nextButton,
        statusLabel,
        closeButton
    );

    replaceRow.setAlignment(Pos.CENTER_LEFT);
    Label replaceLabel = new Label("Replace:");
    replaceLabel.getStyleClass().add("editor-search-label");
    replaceRow.getChildren().addAll(
        replaceLabel,
        replaceField,
        replaceButton,
        replaceAllButton
    );
    replaceRow.setVisible(false);
    replaceRow.setManaged(false);

    getChildren().addAll(findRow, replaceRow);
  }

  /** Sets the editor to search. The search isn't repeated until its text changes. */
  public void setCodeArea(CodeArea codeArea) {
    this.codeArea = codeArea;
  }

  /**
   * Sets what runs when the user presses Escape in the bar or its close button. The bar doesn't close itself.
   * {@code null} for nothing.
   */
  public void setOnClose(Runnable onClose) {
    this.onClose = onClose;
  }

  /** Moves the focus to the search field and selects its text, so that typing replaces it. */
  public void focus() {
    searchField.requestFocus();
    searchField.selectAll();
  }

  /** Moves the focus to the replacement field and selects its text. The replace row must be visible. */
  public void focusReplace() {
    replaceField.requestFocus();
    replaceField.selectAll();
  }

  /** Shows or hides the row with the replacement field and its buttons. */
  public void showReplace(boolean show) {
    replaceVisible = show;
    replaceRow.setVisible(show);
    replaceRow.setManaged(show);
  }

  /** Returns whether the row with the replacement field is shown. */
  public boolean isReplaceVisible() {
    return replaceVisible;
  }

  /** Sets the text to search for and starts the search if it differs from the old one. */
  public void setSearchText(String text) {
    searchField.setText(text);
  }

  /**
   * Finds all matches and selects the first one at or after the caret, or the first of the text if there is
   * none.
   */
  private void performSearch() {
    matches.clear();
    currentMatchIndex = -1;

    if (codeArea == null) {
      updateStatus();
      return;
    }

    String query = searchField.getText();
    if (query == null || query.isEmpty()) {
      updateStatus();
      return;
    }

    String text = codeArea.getText();
    if (text == null || text.isEmpty()) {
      updateStatus();
      return;
    }

    matches = findMatches(text, query);

    if (!matches.isEmpty()) {
      int caretPos = codeArea.getCaretPosition();
      for (int i = 0; i < matches.size(); i++) {
        if (matches.get(i)[0] >= caretPos) {
          currentMatchIndex = i;
          break;
        }
      }
      if (currentMatchIndex < 0) currentMatchIndex = 0;
      highlightCurrentMatch();
    }

    updateStatus();
  }

  /** Selects the next match, and the first one after the last. */
  private void findNext() {
    if (matches.isEmpty()) return;
    currentMatchIndex = (currentMatchIndex + 1) % matches.size();
    highlightCurrentMatch();
    updateStatus();
  }

  /** Selects the previous match, and the last one before the first. */
  private void findPrevious() {
    if (matches.isEmpty()) return;
    currentMatchIndex = (currentMatchIndex - 1 + matches.size()) % matches.size();
    highlightCurrentMatch();
    updateStatus();
  }

  /** Selects the current match in the editor and scrolls to it. The focus stays in the bar. */
  private void highlightCurrentMatch() {
    if (codeArea == null || matches.isEmpty() || currentMatchIndex < 0) return;
    int[] match = matches.get(currentMatchIndex);
    codeArea.selectRange(match[0], match[1]);
    codeArea.requestFollowCaret();
  }

  /**
   * Replaces the selected match and searches again. If the text was edited since the last search and the match
   * is no longer there, nothing is replaced and only the search is repeated.
   */
  private void replaceCurrent() {
    if (codeArea == null || matches.isEmpty() || currentMatchIndex < 0) return;
    int[] match = matches.get(currentMatchIndex);
    if (findMatches(codeArea.getText(), searchField.getText()).stream().noneMatch(m -> Arrays.equals(m, match))) {
      performSearch();
      return;
    }
    String replacement = replaceField.getText();
    if (replacement == null) replacement = "";
    codeArea.replaceText(match[0], match[1], replacement);
    performSearch();
  }

  /** Replaces every match in the text as it is now, even if it was edited since the last search. */
  private void replaceAll() {
    if (codeArea == null) return;
    matches = findMatches(codeArea.getText(), searchField.getText());
    String replacement = replaceField.getText();
    if (replacement == null) replacement = "";
    // Replace from end to start to preserve offsets
    for (int i = matches.size() - 1; i >= 0; i--) {
      int[] match = matches.get(i);
      codeArea.replaceText(match[0], match[1], replacement);
    }
    performSearch();
  }

  /**
   * Shows the number of the current match and of all matches, or that there are none. Nothing is shown without
   * a search text.
   */
  private void updateStatus() {
    if (matches.isEmpty()) {
      String query = searchField.getText();
      if (query != null && !query.isEmpty()) {
        statusLabel.setText("No results");
      } else {
        statusLabel.setText("");
      }
    } else {
      statusLabel.setText((currentMatchIndex + 1) + " of " + matches.size());
    }
  }

  /**
   * Finds a text without regard to upper and lower case. Matches don't overlap, so each can be replaced: "aa" is
   * found once in "aaa".
   *
   * @param query text to find; {@code null} or empty finds nothing
   * @return start and end of each match, in order
   */
  static List<int[]> findMatches(String text, String query) {
    List<int[]> found = new ArrayList<>();
    if (text == null || query == null || query.isEmpty()) return found;
    // Searching in a lower case copy would give wrong positions, because some letters get longer.
    Matcher matcher = Pattern.compile(query, Pattern.LITERAL | Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
        .matcher(text);
    while (matcher.find()) found.add(new int[] {matcher.start(), matcher.end()});
    return found;
  }
}
