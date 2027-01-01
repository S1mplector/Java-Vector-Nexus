package com.jvn.editor.ui.actioneditor;

import javafx.scene.Node;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import org.jspecify.annotations.Nullable;

/**
 * What is dragged while the user moves a panel or toolbar with drag and drop. It travels as text on the
 * {@link Dragboard}, so text dragged from elsewhere has to be told apart from it.
 *
 * @param source what the drag started on
 * @param id the id of that slot or toolbar. It isn't checked and may belong to nothing.
 */
record DockDrag(Source source, String id) {
    /** What a drag can start on. */
    enum Source {
        /** A {@link DockSlot}; its active item is dragged. */
        SLOT("jvn-puppeteer-dock-slot:"),
        /** A toolbar, identified by the key of its {@link CollapsibleToolbarCluster}. */
        TOOLBAR("jvn-puppeteer-toolbar:");

        private final String prefix;

        Source(String prefix) {
            this.prefix = prefix;
        }
    }

    /** Returns what is on a dragboard, or {@code null} if it isn't a panel or toolbar. */
    static @Nullable DockDrag from(@Nullable Dragboard dragboard) {
        return dragboard == null || !dragboard.hasString() ? null : parse(dragboard.getString());
    }

    /** Reads the text written by {@link #text()}. Returns {@code null} for any other text. */
    static @Nullable DockDrag parse(@Nullable String text) {
        if (text == null) return null;
        for (Source source : Source.values()) {
            if (text.startsWith(source.prefix)) return new DockDrag(source, text.substring(source.prefix.length()));
        }
        return null;
    }

    /** Returns the text that stands for this on a dragboard. */
    String text() {
        return source.prefix + id;
    }

    /** Starts the drag. Call it from the {@code onDragDetected} handler of {@code node} or of something inside it. */
    void start(Node node) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text());
        node.startDragAndDrop(TransferMode.MOVE).setContent(content);
    }
}
