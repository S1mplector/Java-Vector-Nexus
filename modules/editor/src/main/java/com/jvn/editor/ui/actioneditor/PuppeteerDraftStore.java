package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorFiles;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.LinkOption;
import java.util.UUID;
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
 * If that file is already occupied, each window keeps an independent recovery copy in
 * {@code .draft/copies/<sanitized_name>/}. A later edit never overwrites an unclaimed draft.
 * Calls to {@link #scheduleSave(String, String)} coalesce: only the most recent payload
 * is written after {@link #debounceMillis} of quiescence or 30 seconds of activity. {@link #flushNow()} writes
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
    private volatile Consumer<String> onSaveCallback;
    private volatile Consumer<String> onFailureCallback;
    private final Object writeLock = new Object();
    private final Map<String, Path> targets = new java.util.HashMap<>();
    private boolean closing;
    private long firstEditNanos;
    private static final long MAX_WAIT_NANOS = TimeUnit.SECONDS.toNanos(30);

    /**
     * Creates a store that writes drafts at least every 30 seconds while editing.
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
     * Saves after the debounce interval, or 30 seconds of continuous editing. Each call replaces
     * the code of the one before it, also if the timeline has another name. Without a project or name, nothing
     * happens.
     */
    public synchronized void scheduleSave(String timelineName, String jesCode) {
        if (closing || projectRoot == null || timelineName == null || timelineName.isBlank()) return;
        if (jesCode == null || jesCode.isBlank()) return;
        PendingSave edit = new PendingSave(timelineName.trim(), jesCode, registrations.get());
        long now = System.nanoTime();
        if (pending.getAndSet(edit) == null) firstEditNanos = now;
        if (scheduledTask != null) scheduledTask.cancel(false);
        long remaining = Math.max(0L, MAX_WAIT_NANOS - (now - firstEditNanos));
        scheduledTask = scheduler.schedule(() -> writePendingSafely(edit, true),
            Math.min(TimeUnit.MILLISECONDS.toNanos(debounceMillis), remaining), TimeUnit.NANOSECONDS);
    }

    /** Waits for any writer, then saves the newest pending edit. Call off the UI thread. */
    public void flushNow() {
        synchronized (this) {
            if (scheduledTask != null) scheduledTask.cancel(false);
        }
        writePendingSafely(null, false);
    }

    /** Reports a failed attempt on the writer thread. The edit stays available for a later flush. */
    void setOnFailureCallback(Consumer<String> callback) {
        onFailureCallback = callback;
    }

    boolean hasPendingSave() {
        return pending.get() != null;
    }

    /**
     * Sets what happens after a draft was saved. The callback receives the timeline's name and runs on the
     * thread that saved it, which is the store's own thread unless the save came from {@link #flushNow}.
     */
    public synchronized void setOnSaveCallback(Consumer<String> callback) {
        this.onSaveCallback = callback;
    }

    /** A successful registration retires edits made by this window, including earlier names. */
    public void deleteDraftsAfterRegistering(String timelineName) {
        synchronized (this) {
            registrations.incrementAndGet();
            pending.set(null);
            if (scheduledTask != null) scheduledTask.cancel(false);
        }
        deleteWrittenDrafts();
    }

    /** Drop the pending edit and the most recent recovery copy with this name. */
    public void deleteDraft(String timelineName) {
        if (projectRoot == null || timelineName == null || timelineName.isBlank()) return;
        synchronized (writeLock) {
            pending.updateAndGet(save ->
                save != null && save.timelineName.equals(timelineName.trim()) ? null : save);
            findRestorableDraft(timelineName, null).ifPresent(this::discardRecovery);
        }
    }

    /** Discard only the copy the author reviewed. Other windows may have saved since the prompt. */
    void discardRecovery(DraftRecord record) {
        deleteIfUnchanged(record.file.toPath(), record.code);
    }

    /** Flushes the latest edit before stopping the store. Later UI notifications are harmless. */
    public void shutdown() {
        synchronized (this) {
            if (closing) return;
            closing = true;
            if (scheduledTask != null) scheduledTask.cancel(false);
            scheduler.shutdown();
        }
        flushNow();
    }

    /**
     * Drops the edits this store saved or was about to save, under every timeline name it used, and stops the
     * background scheduler. A draft that something else wrote stays. Waits for a save that is being written, so call
     * it off the JavaFX thread. The store can't be used afterwards.
     */
    public void discardAndShutdown() {
        synchronized (this) {
            closing = true;
            registrations.incrementAndGet();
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
        String name = timelineName.trim();
        long registeredMs = registeredJes != null && registeredJes.isFile() ? registeredJes.lastModified() : 0L;
        Path primary = draftPath(name);
        Optional<DraftRecord> newest = readDraft(name, primary, registeredMs);
        Path copies = copiesPath(name);
        if (!Files.isDirectory(copies)) return newest;
        try (var files = Files.newDirectoryStream(copies, "*.jes")) {
            for (Path file : files) {
                var candidate = readDraft(name, file, registeredMs);
                if (candidate.isPresent() && (newest.isEmpty()
                        || candidate.get().lastModifiedMs >= newest.get().lastModifiedMs)) {
                    newest = candidate;
                }
            }
        } catch (IOException ex) {
            log.warn("Could not list recovery copies for {}: {}", name, ex.toString());
        }
        return newest;
    }

    private Optional<DraftRecord> readDraft(String name, Path file, long registeredMs) {
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return Optional.empty();
        try {
            long modified = Files.getLastModifiedTime(file).toMillis();
            if (modified <= registeredMs) return Optional.empty();
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.isBlank()) return Optional.empty();
            if (text.startsWith(DRAFT_HEADER_PREFIX)) {
                int lineEnd = text.indexOf('\n');
                if (lineEnd < 0 || text.substring(lineEnd).isBlank()) return Optional.empty();
                String header = text.substring(0, lineEnd);
                int timestamp = header.lastIndexOf(" @ ");
                if (timestamp < DRAFT_HEADER_PREFIX.length() || !header.substring(DRAFT_HEADER_PREFIX.length(), timestamp).trim().equals(name)) {
                    return Optional.empty();
                }
            } else if (!sanitize(name).equals(name)) {
                // A headerless legacy file cannot establish ownership of a sanitized alias.
                return Optional.empty();
            }
            return Optional.of(new DraftRecord(name, file.toFile(), text, modified));
        } catch (IOException ex) {
            log.warn("Could not read draft {}: {}", file, ex.toString());
            return Optional.empty();
        }
    }

    private Path copiesPath(String name) {
        return draftPath(name).resolveSibling("copies").resolve(sanitize(name) + ".drafts");
    }

    /** Reserve a fresh path atomically. Other windows and kept copies always retain their files. */
    private Path reserveDraft(String name) throws IOException {
        Path primary = draftPath(name);
        Files.createDirectories(primary.getParent());
        Path existing = targets.get(name);
        if (existing != null) {
            String previous = written.get(existing);
            if (previous != null && Files.isRegularFile(existing, LinkOption.NOFOLLOW_LINKS)
                    && previous.equals(Files.readString(existing))) return existing;
        }
        Path target;
        try {
            target = Files.createFile(primary);
        } catch (FileAlreadyExistsException occupied) {
            Path copies = Files.createDirectories(copiesPath(name));
            target = Files.createFile(copies.resolve(UUID.randomUUID() + ".jes"));
        }
        targets.put(name, target);
        return target;
    }

    /**
     * Serialize disk writes separately from scheduling. An edit made during a slow save
     * replaces the pending snapshot without blocking the UI or being cleared by the writer.
     */
    private void writePendingSafely(PendingSave expected, boolean retry) {
        synchronized (writeLock) {
            PendingSave snapshot = pending.get();
            if (snapshot == null || (expected != null && snapshot != expected)) return;
            Path file = null;
            try {
                file = reserveDraft(snapshot.timelineName);
                String text = DRAFT_HEADER_PREFIX + " " + snapshot.timelineName
                    + " @ " + System.currentTimeMillis() + "\n" + snapshot.code;
                writer.write(file, text);
                written.put(file, text);
                pending.compareAndSet(snapshot, null);
                if (snapshot.registration != registrations.get()) {
                    deleteIfUnchanged(file, text);
                    return;
                }
                Consumer<String> callback = onSaveCallback;
                if (callback != null) callback.accept(snapshot.timelineName);
            } catch (IOException ex) {
                if (file != null) deleteIfUnchanged(file, "");
                log.warn("Could not save the draft of timeline {}: {}", snapshot.timelineName, ex.toString());
                synchronized (this) {
                    if (pending.get() != snapshot) return;
                    if (retry && !closing) {
                        scheduledTask = scheduler.schedule(() -> writePendingSafely(snapshot, false),
                            Math.min(5_000L, debounceMillis), TimeUnit.MILLISECONDS);
                    }
                }
                Consumer<String> callback = onFailureCallback;
                if (callback != null) callback.accept(snapshot.timelineName);
            }
        }
    }

    /** Returns the draft file of a timeline. */
    private Path draftPath(String timelineName) {
        return projectRoot.toPath()
            .resolve("config").resolve("puppeteer").resolve(".draft")
            .resolve(sanitize(timelineName.trim()) + ".jes");
    }

    /**
     * Replaces unsafe filename characters. The draft header distinguishes names with the same spelling on disk.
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
    public record DraftRecord(String timelineName, File file, String code, long lastModifiedMs) {
        /** Keep generated metadata out of the editable code across repeated recoveries. */
        String script() {
            return code.startsWith(DRAFT_HEADER_PREFIX) ? code.substring(code.indexOf('\n') + 1) : code;
        }
    }

    /**
     * Edits that wait to be written.
     *
     * @param registration value of {@link #registrations} when the edits were made
     */
    private record PendingSave(String timelineName, String code, long registration) {}
}
