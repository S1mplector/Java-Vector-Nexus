package com.jvn.editor.ui;

import javafx.application.Platform;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Popup;
import org.fxmisc.richtext.CodeArea;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Shows completions for a code editor in a popup while the user types, or when they press Ctrl+Space. A
 * {@link Provider} supplies the suggestions for its language; this class handles the popup, its keys and the
 * insertion.
 *
 * <p>Enter, Tab or a double click inserts the selected suggestion, Escape closes the popup, and the arrow and
 * page keys change the selection. The popup also closes when the caret moves or the editor loses the focus. The
 * focus always stays in the editor, so the user can simply go on typing.
 *
 * <p>Everything runs on the JavaFX thread. The provider is asked after each letter and must be fast.
 */
public class CodeAutoCompleter {
  /** A completion. */
  public static class Suggestion {
    public final String insert;
    public final String label;
    /** Creates a suggestion that is shown as the text it inserts. */
    public Suggestion(String insert) { this(insert, insert); }
    /** Creates a suggestion with a label of its own. */
    public Suggestion(String insert, String label) { this.insert = insert; this.label = label; }
    @Override public String toString() { return label; }
  }

  /** What a provider needs to know about the place where completions are wanted. */
  public static class Context {
    /** The whole text of the editor. */
    public final String text;
    /** Offset of the caret. */
    public final int caret;
    /** The text before the caret that a suggestion replaces, see {@link CodeAutoCompleter#currentPrefix}. */
    public final String prefix; 
    /** Folder of the open project, or {@code null}. */
    public final File projectRoot;
    /** Creates the context for one request. */
    public Context(String text, int caret, String prefix, File projectRoot) {
      this.text = text; this.caret = caret; this.prefix = prefix; this.projectRoot = projectRoot;
    }
  }

  /** Supplies the suggestions for a position in the text. */
  public interface Provider { List<Suggestion> suggest(Context ctx); }

  private final CodeArea area;
  private final Provider provider;
  private final Popup popup = new Popup();
  private final ListView<Suggestion> list = new ListView<>();
  private File projectRoot;
  /** Increased whenever a waiting request for suggestions becomes out of date. */
  private int refreshVersion;

  /**
   * Adds completion to a code area. It can't be removed again, so each code area gets only one.
   *
   * @param area the editor
   * @param provider supplies the suggestions
   */
  public CodeAutoCompleter(CodeArea area, Provider provider) {
    this.area = area; this.provider = provider;
    list.setPrefWidth(320);
    list.setFixedCellSize(26);
    list.getStyleClass().add("code-completion-list");
    list.setFocusTraversable(false);
    list.setCellFactory(v -> new ListCell<>() {
      @Override protected void updateItem(Suggestion it, boolean empty) {
        super.updateItem(it, empty);
        setText(empty || it == null ? null : it.label);
      }
    });
    popup.getContent().add(list);
    popup.setAutoHide(true);

    area.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
    area.addEventFilter(KeyEvent.KEY_TYPED, e -> {
      if (!e.isControlDown() && !e.isAltDown() && !e.isMetaDown()
          && e.getCharacter().length() == 1 && triggersCompletion(e.getCharacter().charAt(0))) {
        queueRefresh();
      }
    });
    area.focusedProperty().addListener((obs, old, focused) -> {
      if (!focused) dismiss();
    });
    area.caretBoundsProperty().addListener((obs, old, bounds) -> {
      if (!popup.isShowing()) return;
      if (bounds.isEmpty()) { dismiss(); return; }
      popup.setX(bounds.get().getMinX());
      popup.setY(bounds.get().getMaxY());
    });
    area.caretPositionProperty().addListener((obs, old, caret) -> popup.hide());
    area.addEventFilter(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> dismiss());
    list.setOnMouseClicked(e -> { if (e.getClickCount() == 2) commitSelected(); });
  }

  /** Sets the project folder passed to the provider, or {@code null}. */
  public void setProjectRoot(File root) { this.projectRoot = root; }

  /**
   * Handles the keys of the open popup before the editor sees them, and Ctrl+Space. Keys that change the text
   * or move the caret are passed on; deleting asks for new suggestions, and all others close the popup.
   */
  private void handleKeyPressed(KeyEvent e) {
    if (e.getCode() == KeyCode.SPACE && (e.isControlDown() || e.isMetaDown())) {
      refreshVersion++;
      showInternal();
      e.consume();
      return;
    }
    if (popup.isShowing()) {
      switch (e.getCode()) {
        case ENTER, TAB -> commitSelected();
        case ESCAPE -> dismiss();
        case UP -> list.getSelectionModel().selectPrevious();
        case DOWN -> list.getSelectionModel().selectNext();
        case PAGE_UP -> list.getSelectionModel().selectFirst();
        case PAGE_DOWN -> list.getSelectionModel().selectLast();
        case BACK_SPACE, DELETE -> { queueRefresh(); return; }
        default -> { dismiss(); return; }
      }
      list.scrollTo(list.getSelectionModel().getSelectedIndex());
      e.consume();
    } else {
      refreshVersion++;
    }
  }

  /**
   * Returns whether typing a character should open the popup: part of a word, or one of the characters after
   * which VNS and JES expect certain words.
   */
  private static boolean triggersCompletion(char c) {
    return tokenChar(c) || "@[\" :".indexOf(c) >= 0;
  }

  /** Closes the popup and cancels a request that is still waiting. */
  private void dismiss() {
    refreshVersion++;
    popup.hide();
  }

  /**
   * Asks for suggestions after the current key event, when the text and the caret have changed. Of several
   * requests in a row, only the last one is carried out.
   */
  private void queueRefresh() {
    int version = ++refreshVersion;
    Platform.runLater(() -> {
      if (refreshVersion == version && area.isFocused()) showInternal();
    });
  }

  /**
   * Asks the provider and shows its suggestions below the caret, with the first one selected. The popup closes
   * instead if there are none, if text is selected or if the editor isn't visible.
   */
  private void showInternal() {
    if (area.getSelection().getLength() != 0 || area.getScene() == null || area.getScene().getWindow() == null) {
      dismiss();
      return;
    }
    int caret = area.getCaretPosition();
    String text = area.getText();
    List<Suggestion> suggestions = provider.suggest(new Context(text, caret, currentPrefix(text, caret), projectRoot));
    var bounds = area.getCaretBounds();
    if (suggestions.isEmpty() || bounds.isEmpty()) { dismiss(); return; }

    list.getItems().setAll(suggestions);
    list.getSelectionModel().selectFirst();
    list.setPrefHeight(Math.min(8, suggestions.size()) * list.getFixedCellSize() + 6);
    var anchor = bounds.get(); // RichTextFX supplies screen coordinates.
    if (popup.isShowing()) {
      popup.setX(anchor.getMinX());
      popup.setY(anchor.getMaxY());
    } else {
      list.getStylesheets().setAll(EditorTheme.stylesheetUrl());
      popup.show(area, anchor.getMinX(), anchor.getMaxY());
    }
  }

  /**
   * Returns the start of the quoted text that the caret is in, looking only at its line. Escaped quotes don't
   * count.
   *
   * @return offset of the opening quote, or -1 if the caret isn't in a quoted text
   */
  static int openQuote(String text, int caret) {
    int quote = -1;
    for (int i = text.lastIndexOf('\n', caret - 1) + 1; i < caret; i++) {
      char c = text.charAt(i);
      if (c == '\\' && quote >= 0) i++;
      else if (c == '"') quote = quote < 0 ? i : -1;
    }
    return quote;
  }

  /**
   * Returns the text before the caret that a suggestion replaces. Within quotes, this is everything since the
   * opening quote. Otherwise it is the current word, with a {@code [} or {@code @} directly before it, because
   * these belong to the names of commands.
   */
  static String currentPrefix(String text, int caret) {
    int quote = openQuote(text, caret);
    if (quote >= 0) return text.substring(quote + 1, caret);
    int start = caret;
    while (start > 0 && tokenChar(text.charAt(start - 1))) start--;
    if (start > 0 && (text.charAt(start - 1) == '[' || text.charAt(start - 1) == '@')) start--;
    return text.substring(start, caret);
  }

  /**
   * Returns whether a character is part of a word: a letter, a digit or one of the characters that occur in
   * paths, numbers and options.
   */
  private static boolean tokenChar(char c) {
    return Character.isLetterOrDigit(c) || "_./-=".indexOf(c) >= 0;
  }

  /**
   * Returns where the text ends that a suggestion replaces. The rest of the word behind the caret is replaced
   * too, so that completing in the middle of a word doesn't leave its end behind.
   *
   * <p>Characters that the suggestion ends with aren't doubled if they are already there. If a suggestion is
   * only the name of an option, such as {@code pos=}, a value that was already typed is kept.
   *
   * @param insert text of the suggestion
   * @return offset after the last character to replace
   */
  static int replacementEnd(String text, int caret, String insert) {
    int end = caret;
    if (openQuote(text, caret) >= 0) {
      while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r' && text.charAt(end) != '"') {
        if (text.charAt(end) == '\\' && end + 1 < text.length() && text.charAt(end + 1) != '\n') end++;
        end++;
      }
      return end;
    }
    // A key-only suggestion should preserve a value that was already typed.
    if (insert.endsWith("=") && currentPrefix(text, caret).endsWith("=")) return caret;
    while (end < text.length() && tokenChar(text.charAt(end))) {
      if (insert.endsWith("=") && text.charAt(end) == '=') return end + 1;
      end++;
    }
    if (insert.endsWith(": ") && end < text.length() && text.charAt(end) == ':') end++;
    if (!insert.isEmpty() && end < text.length() && insert.charAt(insert.length() - 1) == text.charAt(end)) end++;
    return end;
  }

  /**
   * Inserts the selected suggestion in place of the current word, closes the popup and returns the focus to the
   * editor.
   */
  private void commitSelected() {
    Suggestion suggestion = list.getSelectionModel().getSelectedItem();
    dismiss();
    if (suggestion == null) return;
    int caret = area.getCaretPosition();
    String text = area.getText();
    int start = caret - currentPrefix(text, caret).length();
    area.replaceText(start, replacementEnd(text, caret, suggestion.insert), suggestion.insert);
    area.requestFocus();
  }

  /**
   * Returns the files in a folder of the project as IDs: their paths within that folder without extension. Only
   * the folder itself and the folders directly in it are searched.
   *
   * @param root project folder; {@code null} gives an empty list
   * @param subDir folder within the project
   * @param exts file name endings in lower case, such as {@code .png}
   * @return the sorted IDs; empty if the folder can't be read
   */
  public static List<String> listAssetIds(File root, String subDir, String... exts) {
    if (root == null) return List.of();
    Path base = new File(root, subDir).toPath();
    List<String> ids = new ArrayList<>();
    for (String path : listAssetPaths(root, subDir, 2, exts)) {
      String id = base.relativize(root.toPath().resolve(path)).toString().replace('\\', '/');
      int dot = id.lastIndexOf('.');
      ids.add(dot > 0 ? id.substring(0, dot) : id);
    }
    Collections.sort(ids);
    return ids;
  }

  /**
   * Returns the files in a folder of the project and all folders below it.
   *
   * @param root project folder; {@code null} gives an empty list
   * @param subDir folder within the project
   * @param exts file name endings in lower case, such as {@code .png}
   * @return the sorted paths, relative to the project and with forward slashes; empty if the folder can't be
   *     read
   */
  static List<String> listAssetPaths(File root, String subDir, String... exts) {
    return listAssetPaths(root, subDir, Integer.MAX_VALUE, exts);
  }

  /** Lists the files that have one of the endings, down to a depth. 1 means only the folder itself. */
  private static List<String> listAssetPaths(File root, String subDir, int maxDepth, String... exts) {
    try {
      if (root == null) return List.of();
      File d = new File(root, subDir);
      if (!d.exists()) return List.of();
      List<String> out = new ArrayList<>();
      try (Stream<Path> files = Files.walk(d.toPath(), maxDepth)) {
        files.filter(Files::isRegularFile).forEach(p -> {
          String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
          for (String e : exts) {
            if (n.endsWith(e)) {
              String id = root.toPath().relativize(p).toString().replace('\\','/');
              out.add(id);
              break;
            }
          }
        });
      }
      Collections.sort(out);
      return out;
    } catch (Exception ignore) { return List.of(); }
  }
}
