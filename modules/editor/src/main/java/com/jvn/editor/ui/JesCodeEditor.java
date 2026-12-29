package com.jvn.editor.ui;

import com.jvn.core.script.SyntaxRules;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.StyleSpans;

import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Code editor for JES scripts with highlighting, completion and error checking.
 *
 * <p>The whole text is highlighted and checked again after each change, on the JavaFX thread. Only the most
 * important problem is shown, in the row below the text and by marking its line. The names of entities and
 * labels found by the check are offered as completions.
 */
public class JesCodeEditor extends BorderPane {
  /** How the text is checked and which completions fit at its top level. */
  public enum LintMode {
    JES_DOCUMENT,
    TIMELINE_BLOCK
  }

  private final CodeArea codeArea = new CodeArea();
  private CodeAutoCompleter completer;
  /** Folder of the open project, in which the check looks for files, or {@code null}. */
  private File projectRoot;
  private final Label lintLabel = new Label();
  /** Line that is marked as wrong, from 0, or -1. */
  private int lastErrorLine = -1;
  private final List<String> cachedEntities = new ArrayList<>();
  private final List<String> cachedLabels = new ArrayList<>();
  private Consumer<String> onTextChanged;
  /** Set while the text is replaced by the program, so that the listener isn't told. */
  private boolean suppressTextChanged = false;
  private double fontSizePx = 13.0;
  private LintMode lintMode = LintMode.JES_DOCUMENT;
  private final Label statusLabel = new Label("Ln 1, Col 1");

  /** Creates an empty editor for whole JES documents. */
  public JesCodeEditor() {
    getStyleClass().add("text-editor-root");
    if (!codeArea.getStyleClass().contains("code-area")) {
      codeArea.getStyleClass().add("code-area");
    }
    codeArea.setParagraphGraphicFactory(this::lineNumber);
    codeArea.textProperty().addListener((obs, oldText, newText) -> {
      applyHighlighting(newText);
      applyAnalysis(newText);
      updateStatusBar();
      if (!suppressTextChanged && onTextChanged != null) {
        onTextChanged.accept(newText);
      }
    });
    applyHighlighting("");
    applyAnalysis("");

    VirtualizedScrollPane<CodeArea> sp = new VirtualizedScrollPane<>(codeArea);
    VBox wrapper = new VBox(sp);
    VBox.setVgrow(sp, Priority.ALWAYS);
    sp.setMaxHeight(Double.MAX_VALUE);
    lintLabel.getStyleClass().add("lint-label");
    lintLabel.setText("Ready");
    setCenter(wrapper);
    setupStatusBar();

    String css = EditorTheme.stylesheetUrl();
    if (!css.isEmpty()) {
      getStylesheets().add(css);
      codeArea.getStylesheets().add(css);
    }

    JesCompletion suggestions = new JesCompletion();
    completer = new CodeAutoCompleter(codeArea, ctx ->
        suggestions.suggest(ctx, cachedEntities, cachedLabels, lintMode == LintMode.TIMELINE_BLOCK));
    CodeEditingKeys.install(codeArea, "{}()\"\"", true);
    applyFontSize();
  }

  /** Adds the row below the text and keeps the caret position in it up to date. */
  private void setupStatusBar() {
    setBottom(CodeEditorStatusBar.create(lintLabel, statusLabel));

    codeArea.caretPositionProperty().addListener((obs, oldVal, newVal) -> updateStatusBar());
    codeArea.currentParagraphProperty().addListener((obs, oldVal, newVal) -> updateStatusBar());
    updateStatusBar();
  }

  /** Shows line and column of the caret, both from 1, the number of lines and the length of the selection. */
  private void updateStatusBar() {
    int line = codeArea.getCurrentParagraph() + 1;
    int col = codeArea.getCaretColumn() + 1;
    int lines = Math.max(1, codeArea.getParagraphs().size());
    int selected = codeArea.getSelectedText() == null ? 0 : codeArea.getSelectedText().length();
    String selection = selected > 0 ? "  |  Sel " + selected : "";
    statusLabel.setText("Ln " + line + ", Col " + col + "  |  " + lines + " lines" + selection);
  }

  public String getText() { return codeArea.getText(); }
  /** Replaces the whole text and tells the listener. The change can be undone. {@code null} means an empty text. */
  public void setText(String s) {
    codeArea.replaceText(s == null ? "" : s);
    refreshSyntaxHighlighting();
  }
  /**
   * Sets the project folder and checks the text again, because it may refer to files of the project.
   * {@code null} for none.
   */
  public void setProjectRoot(File root) {
    this.projectRoot = root;
    if (completer != null) completer.setProjectRoot(root);
    applyAnalysis(getText());
  }
  /**
   * Replaces the whole text without telling the listener, for a text that was loaded and not typed.
   * {@code null} means an empty text.
   */
  public void setTextNoEvent(String s) {
    try {
      suppressTextChanged = true;
      codeArea.replaceText(s == null ? "" : s);
      refreshSyntaxHighlighting();
    } finally {
      suppressTextChanged = false;
    }
  }
  /** Sets who is told the whole text after each change, or {@code null} for nobody. */
  public void setOnTextChanged(Consumer<String> listener) { this.onTextChanged = listener; }
  /**
   * Moves the caret to the start of a line, scrolls there and takes the focus. A number outside of the text
   * means its first or last line.
   */
  public void goToLine(int oneBasedLine) {
    int paragraphs = codeArea.getParagraphs().size();
    if (paragraphs <= 0) return;
    int target = Math.max(0, Math.min(paragraphs - 1, oneBasedLine - 1));
    codeArea.moveTo(target, 0);
    codeArea.requestFollowCaret();
    codeArea.requestFocus();
  }
  public void undo() { codeArea.undo(); }
  public void redo() { codeArea.redo(); }
  /** Sets the size of the text in pixels, limited to 8 through 30. */
  public void setFontSizePx(double fontSizePx) {
    this.fontSizePx = Math.max(8.0, Math.min(30.0, fontSizePx));
    applyFontSize();
  }

  /** Sets how the text is checked and checks it again. {@code null} means {@link LintMode#JES_DOCUMENT}. */
  public void setLintMode(LintMode mode) {
    this.lintMode = mode == null ? LintMode.JES_DOCUMENT : mode;
    applyAnalysis(codeArea.getText());
  }

  /** Shows or hides the message about problems. The line with the problem is marked in either case. */
  public void setLintVisible(boolean visible) {
    lintLabel.setVisible(visible);
    lintLabel.setManaged(visible);
  }

  /** Applies the font size. It is a style of the code area, because this wins over the stylesheet. */
  private void applyFontSize() {
    codeArea.setStyle("-fx-font-size: " + (int) fontSizePx + "px;");
  }

  /** Highlights the whole text. */
  private void applyHighlighting(String text) {
    codeArea.setStyleSpans(0, computeHighlighting(text == null ? "" : text));
  }

  /** Highlights the current text again. */
  public void refreshSyntaxHighlighting() {
    applyHighlighting(codeArea.getText());
  }

  /** Returns the styles for a JES text. */
  private static StyleSpans<Collection<String>> computeHighlighting(String text) {
    return DslSyntaxHighlighter.spans(SyntaxRules.JES, text);
  }

  /** Checks the text, keeps the names it declares for the completion and shows the result. */
  private void applyAnalysis(String text) {
    JesScriptAnalyzer.Analysis analysis =
        JesScriptAnalyzer.analyze(text, projectRoot, null, toAnalyzerMode(lintMode));
    cachedEntities.clear();
    cachedEntities.addAll(analysis.entityNames());
    cachedLabels.clear();
    cachedLabels.addAll(analysis.timelineLabelNames());
    showAnalysis(analysis);
  }

  /** Returns the mode of the analyzer that belongs to the mode of the editor. */
  private static JesScriptAnalyzer.Mode toAnalyzerMode(LintMode mode) {
    return mode == LintMode.TIMELINE_BLOCK
        ? JesScriptAnalyzer.Mode.TIMELINE_BLOCK
        : JesScriptAnalyzer.Mode.JES_DOCUMENT;
  }

  /**
   * Shows the first error, or the first other problem if there are no errors. A mere hint doesn't mark its
   * line.
   */
  private void showAnalysis(JesScriptAnalyzer.Analysis analysis) {
    if (analysis == null || analysis.diagnostics().isEmpty()) {
      showLintMessage("No errors", -1);
      return;
    }
    LanguageDiagnostic primary = analysis.diagnostics().stream()
        .filter(d -> d.severity() == LanguageDiagnostic.Severity.ERROR)
        .findFirst()
        .orElseGet(() -> analysis.diagnostics().get(0));
    int errLine = primary.severity() == LanguageDiagnostic.Severity.INFO
        ? -1
        : primary.oneBasedLine();
    showLintMessage(primary.message(), errLine);
  }

  /**
   * Shows a message and marks a line after the current change of the text has been completed. The styles of
   * lines can't be set reliably before that.
   *
   * @param msg message; {@code null} for none
   * @param errLine line to mark, from 1, or -1 for none
   */
  private void showLintMessage(String msg, int errLine) {
    Platform.runLater(() -> {
      lintLabel.setText(msg == null ? "" : msg);
      clearErrorLine();
      if (errLine > 0) {
        lastErrorLine = errLine - 1; // CodeArea is 0-based
        if (lastErrorLine >= 0 && lastErrorLine < codeArea.getParagraphs().size()) {
          codeArea.setParagraphStyle(lastErrorLine, Collections.singleton("error-line"));
        }
      } else {
        lastErrorLine = -1;
      }
      codeArea.setParagraphGraphicFactory(this::lineNumber);
    });
  }

  /**
   * Creates the line number for the gutter, marked if the line has the error.
   *
   * @param line line from 0
   */
  private javafx.scene.Node lineNumber(int line) {
    Label number = new Label(Integer.toString(line + 1));
    number.getStyleClass().add("lineno");
    if (line == lastErrorLine) number.getStyleClass().add("lineno-error");
    return CodeEditorGutter.wrap(number);
  }

  /** Removes the mark from the line with the error, if that line still exists. */
  private void clearErrorLine() {
    if (lastErrorLine >= 0 && lastErrorLine < codeArea.getParagraphs().size()) {
      codeArea.setParagraphStyle(lastErrorLine, Collections.emptyList());
    }
  }
}
