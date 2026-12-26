package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PuppeteerDraftStoreTest {
    /** Otherwise a timeline that was saved and registered is offered as an unsaved draft next time. */
    @Test
    void deletingADraftAlsoDropsItsPendingSave(@TempDir Path tempDir) {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        store.scheduleSave("intro", "timeline { wait 100 }");
        store.deleteDraft("intro");
        store.shutdown();

        assertTrue(store.findRestorableDraft("intro", null).isEmpty());
    }

    @Test
    void deletingADraftKeepsThePendingSaveOfAnotherTimeline(@TempDir Path tempDir) {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        store.scheduleSave("outro", "timeline { wait 100 }");
        store.deleteDraft("intro");
        store.shutdown();

        assertTrue(store.findRestorableDraft("outro", null).isPresent());
    }

    @Test
    void deletingADraftUsesTheSameNameAsSaving(@TempDir Path tempDir) {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        store.scheduleSave(" intro ", "timeline { wait 100 }");
        store.flushNow();
        store.deleteDraft(" intro ");
        store.shutdown();
        assertTrue(store.findRestorableDraft("intro", null).isEmpty());
    }
}
