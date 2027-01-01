package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorDialogs;
import com.jvn.editor.ui.FileEditorTab;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import java.io.File;
import java.util.function.Supplier;
import javafx.beans.InvalidationListener;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.WindowEvent;

/** Keeps the document destination independent of the currently focused script or preview. */
public final class PuppeteerSourceSession {
    private final PuppeteerWindow window;
    private final File file;
    private final Supplier<FileEditorTab> reopen;
    private final PuppeteerScriptLink link;
    private final InvalidationListener saved = observable -> updateSaveState();
    private FileEditorTab observed;
    private String appliedText;

    public PuppeteerSourceSession(PuppeteerWindow window, FileEditorTab editor, Supplier<FileEditorTab> reopen,
                                   SceneSnapshot snapshot, boolean editing) {
        this.window = window;
        this.file = editor.getFile();
        this.reopen = reopen;
        String text = editor.getCurrentTextSnapshot();
        if (editing) {
            link = PuppeteerScriptLink.existing(text, snapshot.hasInlineTimeline()
                ? snapshot.inlineTimelineStartLine : snapshot.referencedTimelineLine, !snapshot.hasInlineTimeline());
        } else {
            int after = snapshot.atLine;
            for (var block : snapshot.inlineTimelineHistory) {
                if (block.startLine() <= after && block.endLine() >= after) after = block.endLine();
            }
            link = PuppeteerScriptLink.insertAfter(text, after);
        }
        observe(editor);
        window.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> observe(null));
        window.setOnRevealSource(this::reveal);
        window.setInsertDeclarations(this::insertDeclarations);
        window.setReplacingAnimation(!link.isNew());
        window.setOnUpdateSource(code -> prepare(code, false).run());
        window.setOnApplyReference(command -> prepare(command, true), link.isReference(), link.waitsForPlayback());
        destination(snapshot, link.line(text));
    }

    private void observe(FileEditorTab tab) {
        if (observed == tab) return;
        if (observed != null) observed.saveRevisionProperty().removeListener(saved);
        observed = tab;
        if (tab != null) tab.saveRevisionProperty().addListener(saved);
    }

    private void updateSaveState() {
        observed.saveRevisionProperty().get();
        if (appliedText != null && !window.dirty) {
            String text = observed.getCurrentTextSnapshot();
            window.setSourceState(text.contains(appliedText) ? "Script saved" : "Script changed");
        }
    }

    public FileEditorTab source() {
        var tab = reopen.get();
        if (tab == null || tab.getVnsEditor() == null || tab.getLoadProblem() != null
                || !file.equals(tab.getFile())) throw new IllegalStateException("Cannot read " + file.getName());
        observe(tab);
        return tab;
    }

    public int line(FileEditorTab tab) { return link.line(tab.getCurrentTextSnapshot()); }
    public boolean editing() { return !link.isNew(); }

    public void destination(SceneSnapshot snapshot, int line) {
        window.setDestination(file.getName() + " · " + (snapshot.currentLabel == null ? "" : snapshot.currentLabel + " · ")
            + (link.isNew() ? "after line " : "line ") + (line + 1));
    }

    private void insertDeclarations(String snippet) {
        var tab = source();
        var area = tab.getVnsEditor().getCodeArea();
        String text = area.getText();
        link.line(text);
        for (String line : snippet.lines().toList()) {
            String[] tokens = line.strip().split("\\s+", 4);
            if (tokens.length < 4) continue;
            String id = String.join(" ", tokens[0], tokens[1], tokens[2]);
            if (text.lines().map(String::strip).map(s -> s.replaceAll("\\s+", " ")).anyMatch(s -> s.startsWith(id + " "))) {
                throw new IllegalStateException(id + " already exists. Choose a new name.");
            }
        }
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        String prefix = snippet.strip().replace("\r\n", "\n").replace("\n", nl) + nl + nl;
        area.getUndoManager().preventMerge();
        area.insertText(0, prefix);
        area.getUndoManager().preventMerge();
        link.prepended(text, prefix);
        window.setDestination(file.getName() + " · " + (link.isNew() ? "after line " : "line ") + (line(tab) + 1));
        window.setSourceState("Declarations added · save script");
    }

    private void reveal() {
        var tab = source();
        tab.navigateToLine(line(tab) + 1);
        var owner = tab.getScene().getWindow();
        if (owner instanceof javafx.stage.Stage stage) stage.toFront();
        owner.requestFocus();
        tab.focusEditor();
    }

    private Runnable prepare(String code, boolean reference) {
        var tab = source();
        var area = tab.getVnsEditor().getCodeArea();
        String text = area.getText();
        var change = link.prepare(text, code, reference);
        if (change.conflict()) {
            var current = comparison(change.current());
            var proposed = comparison(change.block());
            var body = new VBox(6, new Label("Current script"), current, new Label("Puppeteer"), proposed);
            var choice = EditorDialogs.show(window, "Script changed", "Review the changes in " + file.getName(), body,
                EditorDialogs.ActionSpec.neutral("cancel", "Keep both edits separate", null).defaultFocus(true),
                EditorDialogs.ActionSpec.accent("replace", "Replace script version", null));
            if (!choice.orElse("").equals("replace")) throw new java.util.concurrent.CancellationException();
            if (source() != tab || !area.getText().equals(text)) throw new IllegalStateException("The script changed during review. Apply again.");
        }
        return () -> {
            if (!area.getText().equals(text)) throw new IllegalStateException("Script changed. Apply again.");
            if (!text.substring(change.start(), change.end()).equals(change.text())) {
                area.getUndoManager().preventMerge();
                area.replaceText(change.start(), change.end(), change.text());
                area.getUndoManager().preventMerge();
            }
            link.applied(change);
            appliedText = change.block();
            window.setReplacingAnimation(true);
            window.setSourceState(tab.isDirty() ? "Applied · save script" : "Script saved");
            window.setSourceLine(line(tab) + 1);
        };
    }

    private static TextArea comparison(String code) {
        var area = new TextArea(code);
        area.setEditable(false);
        area.setPrefRowCount(7);
        area.setStyle("-fx-font-family: monospace;");
        return area;
    }
}
