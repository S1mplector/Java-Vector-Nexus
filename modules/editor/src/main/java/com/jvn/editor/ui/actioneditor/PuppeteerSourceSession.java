package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorDialogs;
import com.jvn.editor.ui.FileEditorTab;
import com.jvn.editor.ui.PuppeteerLauncherPanel.SceneSnapshot;
import java.io.File;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import javafx.beans.InvalidationListener;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.WindowEvent;

/**
 * Connects a Puppeteer window with a place in a script: where it was opened, and where it writes the animation.
 *
 * <p>The place is kept by a {@link PuppeteerScriptLink}, which finds it again after the script was edited. The session also
 * brings the author back to the script, saves it, and tells the window whether what was applied is saved.
 */
public final class PuppeteerSourceSession {
    private static final Pattern SCENARIO_LINE = Pattern.compile("(?im)^[ \\t]*@scenario[ \\t]+[^\\n]*(?:\\n|\\z)");

    private final PuppeteerWindow window;
    private final File file;
    private final Supplier<FileEditorTab> reopen;
    private final PuppeteerScriptLink link;
    private final InvalidationListener saved = observable -> updateSaveState();
    private FileEditorTab observed;
    private String appliedText;
    private BiFunction<FileEditorTab, Integer, SceneSnapshot> sceneReader;
    /** What the scenes contained that the window was or will be asked to show. The window can go back to an earlier one. */
    private final Map<SceneSnapshot, SnapshotContents> scenes = new WeakHashMap<>();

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
        window.setOnSaveSource(this::save);
        window.setInsertDeclarations(this::insertDeclarations);
        window.setReplacingAnimation(!link.isNew());
        window.setOnUpdateSource(code -> prepare(code, false).run());
        window.setOnApplyReference(command -> prepare(command, true), link.isReference(), link.waitsForPlayback());
        destination(snapshot, link.line(text));
        window.setOnSceneChanged(this::checkScene);
        window.focusedProperty().addListener((o, old, focused) -> { if (focused) checkScene(); });
    }

    /**
     * Sets how the scene at a line of the script is found. With this, the window points out when the script shows something
     * else than the window, each time the author comes back to it.
     */
    public void setSceneReader(BiFunction<FileEditorTab, Integer, SceneSnapshot> reader) { sceneReader = reader; }

    /**
     * Compares the scene in the script with the one in the window. If the script is closed, the last result stays. A scene
     * from somewhere else, such as the running preview, is never out of date.
     */
    void checkScene() {
        if (sceneReader == null || observed == null || observed.getScene() == null) return;
        SnapshotContents shown = scenes.get(window.shownSnapshot());
        try {
            window.setSceneOutdated(shown != null && !shown.equals(contents(sceneReader.apply(observed, line(observed)), line(observed))));
        } catch (IllegalStateException moved) {
            // The place is no longer clear, so there is nothing to compare with. Applying and refreshing will say so.
            window.setSceneOutdated(false);
        }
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
        window.setSourceUnsaved(observed.isDirty());
    }

    /** Runs an action once the window has closed. */
    void onClosed(Runnable action) {
        window.addEventHandler(WindowEvent.WINDOW_HIDDEN, event -> action.run());
    }

    /**
     * Returns whether this session edits the animation at a place.
     *
     * @param script the script as it is open in the editor
     * @param line line from 0 at which the animation begins, or after which a new one is to be added
     * @param existing whether the animation is already in the script
     */
    boolean isAt(FileEditorTab script, int line, boolean existing) {
        if (!file.equals(script.getFile()) || editing() != existing) return false;
        try {
            // A new animation can go below the line it was asked for, if lines there belong together.
            String text = script.getCurrentTextSnapshot();
            return link.line(text) == (existing ? line : PuppeteerScriptLink.insertAfter(text, line).line(text));
        } catch (IllegalStateException moved) {
            // The place was removed or is no longer clear. Applying will say so.
            return false;
        }
    }

    /** Brings the window to the front, also if it was minimized. */
    public void show() {
        window.setIconified(false);
        window.toFront();
        window.requestFocus();
    }

    /** Saves the script with everything in it. If that fails or is cancelled, the editor says why. */
    private void save() {
        var tab = source();
        if (!tab.trySaveTo(file)) throw new IllegalStateException("The script was not saved. See the message in the editor.");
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

    /** A new animation comes after the line, so that one on the line itself is already over. */
    private SnapshotContents contents(SceneSnapshot snapshot, int line) {
        return SnapshotContents.of(snapshot, link.isNew() ? line + 1 : line);
    }

    /** Shows where the animation goes, and remembers what the scene there contains. */
    public void destination(SceneSnapshot snapshot, int line) {
        scenes.put(snapshot, contents(snapshot, line));
        window.setDestination(file.getName() + " · " + (snapshot.currentLabel == null ? "" : snapshot.currentLabel + " · ")
            + (link.isNew() ? "after line " : "line ") + (line + 1));
    }

    /**
     * Writes declarations of characters and images into the script, as one step that can be undone.
     *
     * @throws IllegalStateException if one of them is declared already, or the place of the animation isn't clear
     */
    void insertDeclarations(String snippet) {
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
        int place = declarationsPlace(text);
        boolean lastLine = place > 0 && text.charAt(place - 1) != '\n';
        area.insertText(place, lastLine ? nl + prefix : prefix);
        area.getUndoManager().preventMerge();
        if (place == 0) link.prepended(text, prefix);
        window.setDestination(file.getName() + " · " + (link.isNew() ? "after line " : "line ") + (line(tab) + 1));
        window.setSourceState("Declarations added · save script");
        window.setSourceUnsaved(true);
    }

    /** Returns where declarations go: at the top, but below {@code @scenario}, which must be the first thing in a script. */
    private static int declarationsPlace(String text) {
        var scenario = SCENARIO_LINE.matcher(text);
        return scenario.find() ? scenario.end() : 0;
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
            window.setSourceUnsaved(tab.isDirty());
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
