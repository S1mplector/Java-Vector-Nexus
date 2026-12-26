package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.TimelineRegistry;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Which autosaved drafts are left after each way to close a Puppeteer window. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerDraftOnCloseFxTest {
    private static final String NAME = "draft_on_close";

    @TempDir Path root;

    @Test
    void discardDropsEditsThatWereNotAutosavedYet() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        closeWith(window, "Discard");
        assertEquals(Optional.empty(), draft(NAME));
    }

    @Test
    void discardDropsEditsThatWereAutosaved() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        autosave(window);
        assertTrue(draft(NAME).isPresent());
        edit(window);
        closeWith(window, "Discard");
        assertEquals(Optional.empty(), draft(NAME));
    }

    @Test
    void discardDropsEditsThatWereAutosavedUnderAnEarlierName() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        autosave(window);
        rename(window, "draft_renamed");
        edit(window);
        autosave(window);
        assertTrue(draft(NAME).isPresent());
        assertTrue(draft("draft_renamed").isPresent());
        closeWith(window, "Discard");
        assertEquals(Optional.empty(), draft(NAME));
        assertEquals(Optional.empty(), draft("draft_renamed"));
    }

    @Test
    void discardLeavesAnOlderDraftThatTheUserKept() throws Exception {
        writeOlderDraft();
        PuppeteerWindow window = open();
        press(window, "Keep Draft");
        edit(window);
        closeWith(window, "Discard");
        assertEquals("older draft", draft(NAME).orElseThrow().code());
    }

    @Test
    void closingWithoutChangesLeavesAnOlderDraft() throws Exception {
        writeOlderDraft();
        PuppeteerWindow window = open();
        press(window, "Keep Draft");
        closeWith(window, null);
        assertEquals("older draft", draft(NAME).orElseThrow().code());
    }

    @Test
    void cancelKeepsAutosaving() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        FxToolkit.runFx(() -> { window.requestWindowClose(); return null; });
        press(window, "Cancel");
        assertTrue(window.dirty);
        // A draft written now is what is left if the editor crashes.
        autosave(window);
        assertTrue(draft(NAME).orElseThrow().code().contains("hero"));
        closeWith(window, "Discard");
    }

    @Test
    void saveAndRegisterReplacesTheDraft() throws Exception {
        try {
            PuppeteerWindow window = open();
            edit(window);
            autosave(window);
            edit(window);
            FxToolkit.runFx(() -> { window.requestWindowClose(); return null; });
            press(window, "Save & Register");
            press(window, "Register");
            finishClosing();
            assertTrue(Files.readString(registered(NAME)).contains("hero"));
            assertFalse(Files.exists(root.resolve("config/puppeteer/.draft/" + NAME + ".jes")));
        } finally {
            TimelineRegistry.remove(NAME);
        }
    }

    private PuppeteerWindow open() throws Exception {
        PuppeteerWindow window = FxToolkit.runFx(() -> {
            var opened = new PuppeteerWindow();
            opened.setProjectRoot(root.toFile());
            opened.setTimelineName(NAME);
            return opened;
        });
        // The window asks about an older draft on a later JavaFX turn.
        FxToolkit.runFx(() -> null);
        return window;
    }

    private static void edit(PuppeteerWindow window) throws Exception {
        FxToolkit.runFx(() -> {
            EntityTrack track = window.project.getOrCreateTrack("hero");
            track.addKeyframe(PropertyType.X, new Keyframe(0, 0));
            track.addKeyframe(PropertyType.X, new Keyframe(500, 90));
            window.refreshExportPreviewAndMarkDirty();
            return null;
        });
    }

    private static void rename(PuppeteerWindow window, String name) throws Exception {
        FxToolkit.runFx(() -> { window.setTimelineName(name); return null; });
    }

    /** Does what the autosave does once its delay has passed. */
    private static void autosave(PuppeteerWindow window) throws Exception {
        FxToolkit.runFx(() -> { window.draftStore.flushNow(); return null; });
    }

    /** Closes the window as a user does, answering the question about unsaved changes if there is one. */
    private static void closeWith(PuppeteerWindow window, String answer) throws Exception {
        FxToolkit.runFx(() -> { window.requestWindowClose(); return null; });
        if (answer != null) press(window, answer);
        finishClosing();
    }

    /** Waits for what the window saves in the background after it closed. */
    private static void finishClosing() throws Exception {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!thread.getName().equals("puppeteer-close-cleanup")) continue;
            thread.join(20_000);
            assertFalse(thread.isAlive(), "closing did not finish");
        }
    }

    private static void press(PuppeteerWindow window, String text) throws Exception {
        FxToolkit.runFx(() -> {
            assertTrue(window.overlayDialog.isShowingOverlay(), "no dialog for " + text);
            button(window.overlayDialog, text).orElseThrow().fire();
            return null;
        });
    }

    private static Optional<Button> button(Node node, String text) {
        if (node instanceof Button button && text.equals(button.getText())) return Optional.of(button);
        if (!(node instanceof Parent parent)) return Optional.empty();
        return parent.getChildrenUnmodifiable().stream().flatMap(child -> button(child, text).stream()).findFirst();
    }

    private void writeOlderDraft() throws Exception {
        Path draft = root.resolve("config/puppeteer/.draft/" + NAME + ".jes");
        Files.createDirectories(draft.getParent());
        Files.writeString(draft, "older draft");
    }

    private Path registered(String name) {
        return root.resolve("scripts/timelines/" + name + ".jes");
    }

    /** Returns the draft that a window opened next would offer. */
    private Optional<PuppeteerDraftStore.DraftRecord> draft(String name) {
        return new PuppeteerDraftStore(root.toFile()).findRestorableDraft(name, registered(name).toFile());
    }
}
