package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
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
    void registeringDropsTheDraftsAndWaitingSaveOfEarlierNames(@TempDir Path tempDir) {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        store.scheduleSave("intro", "timeline { wait 100 }");
        store.flushNow();
        store.scheduleSave("outro", "timeline { wait 200 }");
        store.deleteDraftsAfterRegistering("credits");
        store.scheduleSave("credits", "timeline { wait 300 }");
        store.shutdown();

        assertTrue(store.findRestorableDraft("intro", null).isEmpty());
        assertTrue(store.findRestorableDraft("outro", null).isEmpty());
        assertTrue(store.findRestorableDraft("credits", null).isPresent());
    }

    /** Registers at varying moments of a save that another thread is writing. */
    @Test
    void aSaveBeingWrittenDoesNotBringTheDraftBackAfterRegistering(@TempDir Path tempDir) throws Exception {
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile());
        for (int i = 0; i < 300; i++) {
            store.scheduleSave("intro", "timeline { wait 100 }");
            CountDownLatch started = new CountDownLatch(1);
            Thread writer = new Thread(() -> {
                started.countDown();
                store.flushNow();
            });
            writer.start();
            started.await();
            long registerAt = System.nanoTime() + (i % 30) * 100_000L;
            while (System.nanoTime() < registerAt) Thread.onSpinWait();
            store.deleteDraftsAfterRegistering(i % 2 == 0 ? "intro" : "outro");
            writer.join();
            assertEquals(Optional.empty(), store.findRestorableDraft("intro", null), "round " + i);
        }
        store.shutdown();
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
