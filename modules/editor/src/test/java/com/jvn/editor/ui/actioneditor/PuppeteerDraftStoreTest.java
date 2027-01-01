package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.editor.ui.EditorFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PuppeteerDraftStoreTest {
    @Test
    void aKeptDraftSurvivesNewAutosavesAndDiscard(@TempDir Path root) throws Exception {
        var first = new PuppeteerDraftStore(root.toFile());
        first.scheduleSave("intro", "kept");
        first.shutdown();
        var kept = first.findRestorableDraft("intro", null).orElseThrow();
        var second = new PuppeteerDraftStore(root.toFile());
        second.scheduleSave("intro", "replacement");
        second.flushNow();
        second.scheduleSave("intro", "latest");
        second.flushNow();
        assertTrue(second.findRestorableDraft("intro", null).orElseThrow().code().contains("latest"));
        assertEquals(kept.code(), Files.readString(kept.file().toPath()));
        second.discardAndShutdown();
        assertEquals(kept, first.findRestorableDraft("intro", null).orElseThrow());
    }

    @Test
    void registeringOneWindowLeavesAnotherWindowsCopy(@TempDir Path root) {
        var a = new PuppeteerDraftStore(root.toFile());
        var b = new PuppeteerDraftStore(root.toFile());
        a.scheduleSave("intro", "first window");
        a.flushNow();
        b.scheduleSave("intro", "second window");
        b.shutdown();
        a.deleteDraftsAfterRegistering("intro");
        a.shutdown();
        assertTrue(a.findRestorableDraft("intro", null).orElseThrow().code().contains("second window"));
    }

    @Test
    void discardFromAnOldPromptCannotDeleteNewerWork(@TempDir Path root) {
        var store = new PuppeteerDraftStore(root.toFile());
        store.scheduleSave("opening", "was offered");
        store.flushNow();
        var offered = store.findRestorableDraft("opening", null).orElseThrow();
        store.scheduleSave("opening", "newer text");
        store.shutdown();
        store.discardRecovery(offered);
        assertTrue(store.findRestorableDraft("opening", null).orElseThrow().code().contains("newer text"));
    }

    @Test
    void sanitizedAliasesDoNotShareRecoveryText(@TempDir Path root) {
        var store = new PuppeteerDraftStore(root.toFile());
        for (String name : List.of("a b", "a+b", "a_b")) {
            store.scheduleSave(name, "belongs to " + name);
            store.flushNow();
        }
        store.shutdown();
        for (String name : List.of("a b", "a+b", "a_b")) {
            assertTrue(store.findRestorableDraft(name, null).orElseThrow().code().endsWith("belongs to " + name));
        }
    }

    @Test
    void failedWriteRetainsEarlierCopyAndFlushRetriesTheLatestEdit(@TempDir Path root) {
        var writes = new java.util.concurrent.atomic.AtomicInteger();
        var failures = new java.util.ArrayList<String>();
        var store = new PuppeteerDraftStore(root.toFile(), 30_000, (file, text) -> {
            if (writes.incrementAndGet() == 2) throw new IOException("Disk temporarily unavailable");
            EditorFiles.write(file, text);
        });
        store.setOnFailureCallback(failures::add);
        store.scheduleSave("intro", "previous edit");
        store.flushNow();
        store.scheduleSave("intro", "latest edit");
        store.flushNow();
        assertEquals(List.of("intro"), failures);
        assertTrue(store.hasPendingSave());
        assertTrue(store.findRestorableDraft("intro", null).orElseThrow().code().contains("previous edit"));
        store.shutdown();
        assertEquals(3, writes.get());
        assertTrue(store.findRestorableDraft("intro", null).orElseThrow().code().contains("latest edit"));
    }

    @Test
    void savingAnotherEditDoesNotWaitForTheDiskAndOldFailureCannotReplaceIt(@TempDir Path root) throws Exception {
        var writing = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var store = new PuppeteerDraftStore(root.toFile(), 250, (file, text) -> {
            if (text.endsWith("old")) {
                writing.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new IOException("Timed out");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IOException(ex);
                }
                throw new IOException("Old write failed");
            }
            EditorFiles.write(file, text);
        });
        try {
            store.scheduleSave("intro", "old");
            assertTrue(writing.await(5, TimeUnit.SECONDS));
            CompletableFuture.runAsync(() -> store.scheduleSave("intro", "new")).get(2, TimeUnit.SECONDS);
            release.countDown();
            store.shutdown();
            assertEquals("new", store.findRestorableDraft("intro", null).orElseThrow().script());
        } finally {
            release.countDown();
            store.shutdown();
        }
    }

    @Test
    void automaticSaveRetriesATransientFailure(@TempDir Path root) throws Exception {
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        var done = new CountDownLatch(1);
        var store = new PuppeteerDraftStore(root.toFile(), 250, (file, text) -> {
            if (attempts.incrementAndGet() == 1) throw new IOException("Transient error");
            EditorFiles.write(file, text);
        });
        try {
            store.setOnSaveCallback(name -> done.countDown());
            store.scheduleSave("intro", "unfinished animation");
            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(2, attempts.get());
            assertEquals("unfinished animation", store.findRestorableDraft("intro", null).orElseThrow().script());
        } finally {
            store.shutdown();
        }
    }

    @Test
    void anInterruptedHeaderIsNotRecoverable(@TempDir Path root) throws Exception {
        var store = new PuppeteerDraftStore(root.toFile());
        var folder = Files.createDirectories(root.resolve("config/puppeteer/.draft"));
        Files.writeString(folder.resolve("intro.jes"), "# puppeteer-draft: intro @ 42\n");
        assertTrue(store.findRestorableDraft("intro", null).isEmpty());
        store.shutdown();
    }

    /** A slow autosave must finish before shutdown writes the next edit to the same draft. */
    @Test
    void shutdownKeepsTheNewestDraftWhileAnAutosaveIsInFlight(@TempDir Path tempDir) throws Exception {
        CountDownLatch oldWriteStarted = new CountDownLatch(1);
        CountDownLatch releaseOldWrite = new CountDownLatch(1);
        CountDownLatch bothWritesFinished = new CountDownLatch(2);
        PuppeteerDraftStore store = new PuppeteerDraftStore(tempDir.toFile(), 250, (file, text) -> {
            if (text.contains("wait 100")) {
                oldWriteStarted.countDown();
                try {
                    if (!releaseOldWrite.await(5, TimeUnit.SECONDS)) throw new IOException("Timed out waiting for release");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException(e);
                }
            }
            EditorFiles.write(file, text);
        });
        store.setOnSaveCallback(name -> bothWritesFinished.countDown());
        try {
            store.scheduleSave("intro", "timeline { wait 100 }");
            assertTrue(oldWriteStarted.await(5, TimeUnit.SECONDS));
            CountDownLatch newestSaveStarted = new CountDownLatch(1);
            CountDownLatch newestSaveFinished = new CountDownLatch(1);
            CompletableFuture<Void> closing = CompletableFuture.runAsync(() -> {
                newestSaveStarted.countDown();
                store.scheduleSave("intro", "timeline { wait 200 }");
                store.shutdown();
                newestSaveFinished.countDown();
            });
            assertTrue(newestSaveStarted.await(5, TimeUnit.SECONDS));
            // Before the fix, shutdown can finish while the older writer is still held.
            // With ordered writes it waits; release that writer after giving shutdown a chance.
            newestSaveFinished.await(200, TimeUnit.MILLISECONDS);
            releaseOldWrite.countDown();
            closing.get(5, TimeUnit.SECONDS);
            assertTrue(bothWritesFinished.await(5, TimeUnit.SECONDS));
            assertTrue(store.findRestorableDraft("intro", null).orElseThrow().code().contains("wait 200"));
        } finally {
            releaseOldWrite.countDown();
            store.shutdown();
        }
    }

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
