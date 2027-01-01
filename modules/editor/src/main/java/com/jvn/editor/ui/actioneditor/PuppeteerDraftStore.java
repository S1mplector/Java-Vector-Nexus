package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorFiles;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Debounced autosave for Puppeteer timeline drafts.
 *
 * <p>Drafts live in {@code <projectRoot>/config/puppeteer/.draft/<sanitized_name>.jes}.
 * Calls to {@link #scheduleSave(String, String)} coalesce: only the most recent payload
 * is written, after {@link #debounceMillis} of quiescence. {@link #flushNow()} writes
 * any pending payload synchronously, waiting for an earlier write before replacing it. Run shutdown
 * persistence off the JavaFX thread so a slow disk does not hold up the window.
 *
 * <p>{@link #findRestorableDraft(String, java.io.File)} returns a draft only when it is
 * strictly newer than the registered timeline file (or the registered file is missing
 * entirely). Empty drafts are ignored.
 *
 * <p>Each window has its own store. {@link #shutdown()} keeps the unsaved edits as a draft, while
 * {@link #discardAndShutdown()} removes what this store wrote and leaves other drafts alone.
 * {@link #deleteDraftsAfterRegistering(String)} does the same for edits that are now in a registered timeline.
 *
 * <p>The store owns a single daemon scheduler thread, so it never blocks JVM exit.
 */
public final class PuppeteerDraftStore {
    private static final Logger log = LoggerFactory.getLogger(PuppeteerDraftStore.class);
    /** Waiting time after the last edit before a draft is written. */
    private static final long DEFAULT_DEBOUNCE_MS = 30_000L;
    /** Longest time that {@link #discardAndShutdown} waits for a save that is being written. */
    private static final long DISCARD_WAIT_SECONDS = 5L;
    /** Start of the first line of a draft. The timeline's name and the time of saving follow. */
    private static final String DRAFT_HEADER_PREFIX = "# puppeteer-draft:";

    private final File projectRoot;
    private final long debounceMillis;
    private final DraftWriter writer;

    /** Writes a draft atomically; supplied separately so tests can hold an in-flight write. */
    @FunctionalInterface
    interface DraftWriter {
        /** Replaces the file with the supplied draft text, or throws if it cannot be saved. */
        void write(Path file, String text) throws IOException;
    }
    private final ScheduledExecutorService scheduler;
    /** The latest edits that are not on disk yet, or {@code null}. */
    private final AtomicReference<PendingSave> pending = new AtomicReference<>(null);
    /** The text this store last wrote to each draft file. */
    private final Map<Path, String> written = new ConcurrentHashMap<>();
    /** Counts registrations, so that a save from before the latest one can be recognised. */
    private final AtomicLong registrations = new AtomicLong();
    private ScheduledFuture<?> scheduledTask;
    private Consumer<String> onSaveCallback;

    /**
     * Creates a store that writes drafts 30 seconds after the last edit.
     *
     * @param projectRoot the project's folder. Without one, the store does nothing.
     */
    public PuppeteerDraftStore(File projectRoot) {
        this(projectRoot, DEFAULT_DEBOUNCE_MS);
    }

    /**
     * Creates a store and its background thread, which runs until {@link #shutdown} or
     * {@link #discardAndShutdown}.
     *
     * @param projectRoot the project's folder. Without one, the store does nothing.
     * @param debounceMillis time without edits before a draft is written, at least 250 ms
     */
    public PuppeteerDraftStore(File projectRoot, long debounceMillis) {
        this(projectRoot, debounceMillis, EditorFiles::write);
    }

    /** Creates a store with a writer that completes before the save callback runs. */
    PuppeteerDraftStore(File projectRoot, long debounceMillis, DraftWriter writer) {
        this.writer = writer;
        this.projectRoot = projectRoot;
        this.debounceMillis = Math.max(250L, debounceMillis);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "puppeteer-draft-store");
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Saves the code as a draft once there have been no further calls for the waiting time. Each call replaces
     * the code of the one before it, also if the timeline has another name. Without a project or name, nothing
     * happens.
     */
    public synchronized void scheduleSave(String timelineName, String jesCode) {
        if (projectRoot == null) return;
        if (timelineName == null || timelineName.isBlank()) return;
        if (jesCode == null) jesCode = "";
        pending.set(new PendingSave(timelineName.trim(), jesCode, registrations.get()));
        if (scheduledTask != null) scheduledTask.cancel(false);
        scheduledTask = scheduler.schedule(this::writePendingSafely,
            debounceMillis, TimeUnit.MILLISECONDS);
    }

    /** Force any pending save to disk immediately. Safe to call from any thread. */
    public synchronized void flushNow() {
        if (scheduledTask != null) scheduledTask.cancel(false);
        writePendingSafely();
    }

    /**
     * Sets what happens after a draft was saved. The callback receives the timeline's name and runs on the
     * thread that saved it, which is the store's own thread unless the save came from {@link #flushNow}.
     */
    public synchronized void setOnSaveCallback(Consumer<String> callback) {
        this.onSaveCallback = callback;
    }

    /**
     * Drops the drafts that a successful Save &amp; Register made outdated: the one of the registered timeline, and
     * those this store saved or was about to save under earlier names of it. A draft of an earlier name that something
     * else wrote stays. Doesn't wait for a save that is being written; that save removes its own draft.
     */
    public void deleteDraftsAfterRegistering(String timelineName) {
        registrations.incrementAndGet();
        pending.set(null);
        deleteDraft(timelineName);
        deleteWrittenDrafts();
    }

    /** Deletes the draft of the given timeline, whoever wrote it, and drops a save of it that is still waiting. */
    public void deleteDraft(String timelineName) {
        if (projectRoot == null || timelineName == null || timelineName.isBlank()) return;
        // A save that is still waiting would bring the draft back.
        pending.updateAndGet(save ->
            save != null && save.timelineName.equals(timelineName.trim()) ? null : save);
        try {
            Path file = draftPath(timelineName);
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // reason: I/O failure on best-effort save/load; in-memory state remains valid
        }
    }

    /** Writes a save that is still waiting and stops the background scheduler. The store can't be used afterwards. */
    public void shutdown() {
        flushNow();
        // Lets a save that is being written finish; the waiting one was cancelled above.
        scheduler.shutdown();
    }

    /**
     * Drops the edits this store saved or was about to save, under every timeline name it used, and stops the
     * background scheduler. A draft that something else wrote stays. Waits for a save that is being written, so call
     * it off the JavaFX thread. The store can't be used afterwards.
     */
    public void discardAndShutdown() {
        synchronized (this) {
            pending.set(null);
            if (scheduledTask != null) scheduledTask.cancel(false);
            scheduler.shutdown();
        }
        try {
            if (!scheduler.awaitTermination(DISCARD_WAIT_SECONDS, TimeUnit.SECONDS)) {
                log.warn("A Puppeteer draft was still being saved while discarding it");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        deleteWrittenDrafts();
    }

    /** Deletes the drafts this store wrote, except those that something else has replaced since. */
    private void deleteWrittenDrafts() {
        written.forEach(this::deleteIfUnchanged);
    }

    /**
     * Deletes a draft if it still has the text that this store wrote, and forgets it. If the file can't be read
     * or deleted, it is remembered, so that a later call tries again.
     */
    private void deleteIfUnchanged(Path file, String text) {
        try {
            // Another window may have saved a draft of the same timeline since.
            if (Files.isRegularFile(file) && Files.readString(file).equals(text)) Files.deleteIfExists(file);
            written.remove(file, text);
        } catch (IOException ex) {
            log.warn("Could not delete the outdated draft {}: {}", file, ex.toString());
        }
    }

    /**
     * Find a recoverable draft for the given timeline name.
     *
     * @param timelineName  current timeline name in the editor
     * @param registeredJes the file at {@code scripts/timelines/<name>.jes}; may not exist
     * @return a draft record only when the draft is strictly newer than the registered file
     */
    public Optional<DraftRecord> findRestorableDraft(String timelineName, File registeredJes) {
        if (projectRoot == null || timelineName == null || timelineName.isBlank()) {
            return Optional.empty();
        }
        Path draft = draftPath(timelineName);
        if (!Files.isRegularFile(draft)) return Optional.empty();
        try {
            long draftMs = Files.getLastModifiedTime(draft).toMillis();
            long registeredMs = (registeredJes != null && registeredJes.isFile())
                ? registeredJes.lastModified()
                : 0L;
            if (draftMs <= registeredMs) return Optional.empty();
            String content = Files.readString(draft, StandardCharsets.UTF_8);
            if (content == null || content.isBlank()) return Optional.empty();
            return Optional.of(new DraftRecord(timelineName.trim(), draft.toFile(), content, draftMs));
        } catch (IOException ex) {
            return Optional.empty();
        }
    }

    /**
     * Writes the waiting draft, if there is one, and tells the callback. Blank code is not written. A failure
     * is logged and the draft is dropped, because trying again could go on forever.
     *
     * <p>Shares the store lock with scheduling and flushing: an older background write must finish before
     * a newer shutdown flush can replace it. Registration stays independent of that lock; if it happens
     * while the file is being written, the draft is deleted again.
     */
    private synchronized void writePendingSafely() {
        PendingSave snapshot = pending.getAndSet(null);
        if (snapshot == null) return;
        if (snapshot.code == null || snapshot.code.isBlank()) return;
        try {
            Path file = draftPath(snapshot.timelineName);
            Files.createDirectories(file.getParent());
            String header = DRAFT_HEADER_PREFIX + " " + snapshot.timelineName
                + " @ " + System.currentTimeMillis() + "\n";
            String text = header + snapshot.code;
            writer.write(file, text);
            written.put(file, text);
            if (snapshot.registration != registrations.get()) {
                // The timeline was registered during the write, and its drafts were already deleted.
                deleteIfUnchanged(file, text);
                return;
            }
            Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
            Consumer<String> callback = onSaveCallback;
            if (callback != null) {
                callback.accept(snapshot.timelineName);
            }
        } catch (IOException e) {
            log.warn("Could not save the draft of timeline {}: {}", snapshot.timelineName, e.toString());
            // Drafts are best-effort. Re-pushing pending would risk an infinite retry loop.
        }
    }

    /** Returns the draft file of a timeline. */
    private Path draftPath(String timelineName) {
        return projectRoot.toPath()
            .resolve("config").resolve("puppeteer").resolve(".draft")
            .resolve(sanitize(timelineName.trim()) + ".jes");
    }

    /**
     * Replaces everything except letters, digits, underscores, hyphens and dots with an underscore. Different
     * names can therefore share a draft file.
     */
    private static String sanitize(String name) {
        if (name == null || name.isBlank()) return "untitled";
        StringBuilder out = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.') {
                out.append(c);
            } else {
                out.append('_');
            }
        }
        return out.length() == 0 ? "untitled" : out.toString();
    }

    /**
     * A draft that can be offered to the user.
     *
     * @param timelineName name the draft was looked up by
     * @param file the draft file
     * @param code the whole text of the file, including the header line
     * @param lastModifiedMs time of the last save in milliseconds since 1970
     */
    public record DraftRecord(String timelineName, File file, String code, long lastModifiedMs) {}

    /**
     * Edits that wait to be written.
     *
     * @param registration value of {@link #registrations} when the edits were made
     */
    private record PendingSave(String timelineName, String code, long registration) {}
}
