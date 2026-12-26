package com.jvn.editor.ui.actioneditor;

/** Shared cleanup for tests that open Puppeteer windows. */
final class PuppeteerWindows {
    private PuppeteerWindows() {}

    /**
     * Closes a window without saving anything and stops its draft thread. After an edit in a project,
     * {@code window.close()} alone would leave that thread running, which keeps the window in memory.
     */
    static void closeWithoutSaving(PuppeteerWindow window) {
        if (window.draftStore != null) window.draftStore.discardAndShutdown();
        window.close();
    }
}
