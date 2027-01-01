package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.core.animation.TimelineRegistry;
import com.jvn.fx.testkit.FxToolkit;
import com.jvn.fx.testkit.FxToolkitExtension;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Optional;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Which autosaved drafts are left after a Puppeteer window is closed or its timeline is registered. */
@ExtendWith(FxToolkitExtension.class)
class PuppeteerDraftOnCloseFxTest {
    private static final String NAME = "draft_on_close";
    private static final String RENAMED = "draft_renamed";

    @TempDir Path root;

    @Test
    void closingTheStageDirectlyFlushesPendingEdits() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        FxToolkit.runFx(() -> { window.close(); return null; });
        finishClosing();
        assertTrue(draft(NAME).orElseThrow().script().contains("hero"));
    }

    @Test
    void manualCodeSurvivesAutosaveAndCannotBeReplacedByAnUnstagedRegistration() throws Exception {
        PuppeteerWindow window = open();
        String unfinished = "timeline { wait 200";
        FxToolkit.runFx(() -> {
            var editor = window.codePreview.getChildren().stream()
                .filter(com.jvn.editor.ui.JesCodeEditor.class::isInstance)
                .map(com.jvn.editor.ui.JesCodeEditor.class::cast)
                .findFirst().orElseThrow();
            editor.setText("timeline { wait 100 }");
            editor.setText(unfinished);
            assertTrue(window.dirty);
            window.requestRegisterTimeline();
            assertFalse(window.overlayDialog.isShowingOverlay());
            assertTrue(window.isCodePaneVisible());
            window.refreshExportPreview();
            assertEquals(unfinished, window.codePreview.getCode());
            return null;
        });
        autosave(window);
        assertEquals(unfinished, draft(NAME).orElseThrow().script());
        assertFalse(Files.exists(registered(NAME)));
        closeWith(window, "Discard");
        assertTrue(draft(NAME).isEmpty());
    }

    @Test
    void keepingADraftThroughAnotherAutosaveAndDiscardPreservesTheOriginal() throws Exception {
        writeOlderDraft();
        PuppeteerWindow window = open();
        press(window, "Keep Draft");
        edit(window);
        autosave(window);
        assertTrue(draft(NAME).orElseThrow().code().contains("hero"));
        closeWith(window, "Discard");
        assertEquals("older draft", draft(NAME).orElseThrow().code());
    }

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
        rename(window, RENAMED);
        edit(window);
        autosave(window);
        assertTrue(draft(NAME).isPresent());
        assertTrue(draft(RENAMED).isPresent());
        closeWith(window, "Discard");
        assertEquals(Optional.empty(), draft(NAME));
        assertEquals(Optional.empty(), draft(RENAMED));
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
    }

    @Test
    void registeringUnderANewNameDropsTheDraftOfTheEarlierName() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        autosave(window);
        rename(window, RENAMED);
        assertTrue(draft(NAME).isPresent());
        register(window);
        assertEquals(Optional.empty(), draft(NAME));
        closeWith(window, null);
        assertEquals(Optional.empty(), draft(NAME));
    }

    @Test
    void registeringUnderANewNameDropsTheWaitingSaveOfTheEarlierName() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        rename(window, RENAMED);
        register(window);
        autosave(window);
        assertEquals(Optional.empty(), draft(NAME));
        closeWith(window, null);
    }

    @Test
    void closingWithSaveAndRegisterDropsDraftsOfTheEarlierName() throws Exception {
        for (boolean autosaved : new boolean[] {true, false}) {
            PuppeteerWindow window = open();
            edit(window);
            if (autosaved) autosave(window);
            rename(window, RENAMED);
            FxToolkit.runFx(() -> { window.requestWindowClose(); return null; });
            press(window, "Save & Register");
            press(window, "Register");
            finishClosing();
            assertTrue(Files.exists(registered(RENAMED)));
            assertEquals(Optional.empty(), draft(NAME), "autosaved: " + autosaved);
        }
    }

    @Test
    void registeringUnderANewNameLeavesAnOlderDraftOfTheEarlierName() throws Exception {
        writeOlderDraft();
        PuppeteerWindow window = open();
        press(window, "Keep Draft");
        edit(window);
        rename(window, RENAMED);
        register(window);
        closeWith(window, null);
        assertEquals("older draft", draft(NAME).orElseThrow().code());
    }

    @Test
    void registeringUnderANewNameLeavesADraftThatAnotherWindowWrote() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        autosave(window);
        var other = new PuppeteerDraftStore(root.toFile());
        other.scheduleSave(NAME, "from another window");
        other.shutdown();
        rename(window, RENAMED);
        register(window);
        closeWith(window, null);
        assertTrue(draft(NAME).orElseThrow().code().contains("from another window"));
    }

    @Test
    void editsAfterRegisteringAreStillAutosaved() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        rename(window, RENAMED);
        register(window);
        // The draft has to be newer than the registered file to be offered.
        Files.setLastModifiedTime(registered(RENAMED), FileTime.fromMillis(System.currentTimeMillis() - 5_000));
        edit(window);
        autosave(window);
        assertTrue(draft(RENAMED).isPresent());
        closeWith(window, "Discard");
    }

    @Test
    void cancelledOrFailedRegistrationLeavesDraftsAndWaitingSaves() throws Exception {
        PuppeteerWindow window = open();
        edit(window);
        autosave(window);
        rename(window, RENAMED);
        edit(window);
        FxToolkit.runFx(() -> { window.requestRegisterTimeline(); return null; });
        press(window, "Cancel");
        assertTrue(draft(NAME).isPresent());

        // A file where the folder should be makes saving the timeline fail.
        Files.writeString(root.resolve("scripts"), "");
        FxToolkit.runFx(() -> { window.requestRegisterTimeline(); return null; });
        press(window, "Register");
        assertTrue(window.dirty);
        assertTrue(draft(NAME).isPresent());
        assertEquals(Optional.empty(), draft(RENAMED));
        autosave(window);
        assertTrue(draft(RENAMED).isPresent());
        closeWith(window, "Discard");
    }

    @AfterEach
    void forgetRegisteredTimelines() {
        TimelineRegistry.remove(NAME);
        TimelineRegistry.remove(RENAMED);
    }

    private static void register(PuppeteerWindow window) throws Exception {
        FxToolkit.runFx(() -> { window.requestRegisterTimeline(); return null; });
        press(window, "Register");
        assertFalse(window.dirty, "the timeline was not registered");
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
