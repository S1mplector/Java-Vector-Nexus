package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.FileEditorTab;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The open Puppeteer windows that are linked to a place in a script. The editor asks here before it opens another window, so
 * that an animation is never edited in two windows that would overwrite each other's changes.
 *
 * <p>A session is forgotten when its window closes. For use on the JavaFX thread.
 */
public final class PuppeteerSessions {
    private final List<PuppeteerSourceSession> open = new ArrayList<>();

    /** Remembers a session until its window closes. */
    public void add(PuppeteerSourceSession session) {
        open.add(session);
        session.onClosed(() -> open.remove(session));
    }

    /**
     * Returns the session that edits an animation.
     *
     * @param script the script as it is open in the editor
     * @param line line from 0 at which the animation begins, or after which a new one is to be added
     * @param existing whether the animation is already in the script
     * @return the session; empty if no window is open for this place
     */
    public Optional<PuppeteerSourceSession> find(FileEditorTab script, int line, boolean existing) {
        return open.stream().filter(session -> session.isAt(script, line, existing)).findFirst();
    }
}
