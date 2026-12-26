package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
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
    void discardingRemovesEveryDraftThisStoreWrote(@TempDir Path tempDir) {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        store.scheduleSave("intro", "timeline { wait 100 }");
        store.flushNow();
        store.scheduleSave("outro", "timeline { wait 200 }");
        store.flushNow();
        store.scheduleSave("credits", "timeline { wait 300 }");
        store.discardAndShutdown();

        for (String name : List.of("intro", "outro", "credits")) {
            assertTrue(store.findRestorableDraft(name, null).isEmpty(), name);
        }
    }

    @Test
    void discardingLeavesADraftThatAnotherWindowWroteLater(@TempDir Path tempDir) {
        PuppeteerDraftStore first = new PuppeteerDraftStore(tempDir.toFile());
        PuppeteerDraftStore second = new PuppeteerDraftStore(tempDir.toFile());
        first.scheduleSave("intro", "timeline { wait 100 }");
        first.flushNow();
        second.scheduleSave("intro", "timeline { wait 200 }");
        second.shutdown();
        first.discardAndShutdown();

        assertTrue(first.findRestorableDraft("intro", null).orElseThrow().code().contains("wait 200"));
    }
}
