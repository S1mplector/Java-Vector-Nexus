package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jvn.core.vn.VnEyeFocusProfileStore;

/**
 * Pure I/O coordinator for Puppeteer project persistence.
 *
 * <p>All methods operate on the file system only — no JavaFX or UI references.
 * Callers are responsible for showing errors and driving UI state changes.
 *
 * <p>Covers:
 * <ul>
 *   <li>Timeline {@code .jes} file save with automatic {@code .bak} backup</li>
 *   <li>Workspace prefs load/save</li>
 *   <li>Anchor store load/save</li>
 *   <li>Reusable rig/link store load/save</li>
 *   <li>Draft store lifecycle (create, flush)</li>
 *   <li>On-close background persistence</li>
 * </ul>
 */
public final class PuppeteerPersistenceCoordinator {

    private static final Logger log = LoggerFactory.getLogger(PuppeteerPersistenceCoordinator.class);

    private final File projectRoot;

    /**
     * Creates a coordinator for a project. With {@code null}, nothing is loaded, {@link #saveAnchors} does
     * nothing and {@link #saveTimelineFile} fails. {@link #saveWorkspacePrefs} and {@link #flushOnClose} still
     * save the prefs and drafts that they are given, because those know their own files.
     */
    public PuppeteerPersistenceCoordinator(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    // -----------------------------------------------------------------------
    // Timeline file I/O
    // -----------------------------------------------------------------------

    /**
     * Saves {@code jesCode} to {@code <projectRoot>/scripts/timelines/<name>.jes}.
     * Creates the directory if absent. Backs up any pre-existing file to
     * {@code .backups/<name>.jes.bak} before overwriting.
     *
     * @throws IllegalArgumentException if {@code name} fails validation
     * @throws IOException              on file-system failure
     */
    public void saveTimelineFile(String name, String jesCode) throws IOException {
        if (projectRoot == null) {
            throw new IOException("No project root is set.");
        }
        if (!PuppeteerVerification.isValidTimelineName(name)) {
            throw new IllegalArgumentException("Timeline name '" + name + "' is not safe to use as a .jes filename.");
        }
        Path dir = projectRoot.toPath().resolve("scripts").resolve("timelines");
        Files.createDirectories(dir);
        Path file = dir.resolve(name + ".jes");
        backupExistingTimelineFile(file);
        EditorFiles.write(file, jesCode);
    }

    /**
     * Copies {@code file} to {@code .backups/<filename>.bak} next to it if it exists. The copy replaces the one
     * before it, so only the last version is kept.
     *
     * @return the backup path, or {@code null} if there was nothing to back up
     * @throws IOException if the copy can't be written
     */
    public static Path backupExistingTimelineFile(Path file) throws IOException {
        if (file == null || !Files.isRegularFile(file)) return null;
        Path backupDir = file.getParent().resolve(".backups");
        Files.createDirectories(backupDir);
        String fileName = file.getFileName().toString();
        Path backup = backupDir.resolve(fileName + ".bak");
        Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        return backup;
    }

    // -----------------------------------------------------------------------
    // Workspace prefs
    // -----------------------------------------------------------------------

    /**
     * Loads workspace prefs for {@link #projectRoot}.
     * Returns {@code null} if {@code projectRoot} is {@code null}.
     */
    public PuppeteerWorkspacePrefs loadWorkspacePrefs() {
        if (projectRoot == null) return null;
        return PuppeteerWorkspacePrefs.load(projectRoot);
    }

    /** Saves {@code prefs} to disk. A failure is logged, not thrown. */
    public void saveWorkspacePrefs(PuppeteerWorkspacePrefs prefs) {
        if (prefs == null) return;
        try {
            prefs.save();
        } catch (Exception ex) {
            log.warn("Failed to save workspace prefs", ex);
        }
    }

    // -----------------------------------------------------------------------
    // Anchor store
    // -----------------------------------------------------------------------

    /**
     * Loads the project's pivots, eye focus profiles and rig (groups, track states and links) into
     * {@code project}. The rig replaces the groups and links that it has, so load it after the tracks exist.
     */
    public void loadAnchors(AnimationProject project) {
        if (projectRoot == null || project == null) return;
        PuppeteerAnchorStore.load(projectRoot, project);
        project.setEyeFocusProfiles(VnEyeFocusProfileStore.load(projectRoot));
        PuppeteerRigStore.load(projectRoot, project);
    }

    /**
     * Saves the pivots, eye focus profiles and rig of {@code project}. A failure is logged, not thrown, and
     * what comes after it isn't saved.
     */
    public void saveAnchors(AnimationProject project) {
        if (projectRoot == null || project == null) return;
        try {
            PuppeteerAnchorStore.save(projectRoot, project);
            VnEyeFocusProfileStore.save(projectRoot, project.getEyeFocusProfilesView().values());
            PuppeteerRigStore.save(projectRoot, project);
        } catch (Exception ex) {
            log.warn("Failed to save anchor store", ex);
        }
    }

    // -----------------------------------------------------------------------
    // Draft store
    // -----------------------------------------------------------------------

    /**
     * Creates a new {@link PuppeteerDraftStore} rooted at {@link #projectRoot}. The caller must shut it down.
     *
     * @return the store, or {@code null} if {@code projectRoot} is {@code null}
     */
    public PuppeteerDraftStore createDraftStore() {
        if (projectRoot == null) return null;
        return new PuppeteerDraftStore(projectRoot);
    }

    // -----------------------------------------------------------------------
    // On-close background flush
    // -----------------------------------------------------------------------

    /**
     * Saves everything on a background thread when a window closes: the prefs, a draft that is still waiting, the
     * pivots, eye focus profiles and rig. Each is saved even if another fails, and failures are logged.
     *
     * <p>It returns at once, so it can be called on the JavaFX thread. The caller must not change
     * {@code project} afterwards. Any argument can be {@code null}. {@code drafts} is shut down and can't be
     * used again.
     */
    public void flushOnClose(PuppeteerWorkspacePrefs prefs,
                             PuppeteerDraftStore drafts,
                             AnimationProject project) {
        if (prefs == null && drafts == null && (projectRoot == null || project == null)) return;
        Thread cleanup = new Thread(() -> {
            try { if (prefs != null) prefs.save(); } catch (Throwable ex) {
                log.warn("prefs save failed on close", ex);
            }
            try { if (drafts != null) drafts.shutdown(); } catch (Throwable ex) {
                log.warn("draft flush failed on close", ex);
            }
            try {
                if (projectRoot != null && project != null) PuppeteerAnchorStore.save(projectRoot, project);
            } catch (Throwable ex) {
                log.warn("anchor save failed on close", ex);
            }
            try {
                if (projectRoot != null && project != null) {
                    VnEyeFocusProfileStore.save(projectRoot, project.getEyeFocusProfilesView().values());
                }
            } catch (Throwable ex) {
                log.warn("eye focus profile save failed on close", ex);
            }
            try {
                if (projectRoot != null && project != null) PuppeteerRigStore.save(projectRoot, project);
            } catch (Throwable ex) {
                log.warn("rig save failed on close", ex);
            }
        }, "puppeteer-close-cleanup");
        // A pending draft must finish even if the last window has just closed.
        cleanup.setDaemon(drafts == null);
        cleanup.start();
    }
}
