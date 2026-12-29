package com.jvn.editor.ui.actioneditor;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javafx.scene.input.Dragboard;

/** Turns an asset that is dragged within Puppeteer into clipboard text and back. */
final class PuppeteerAssetTransfer {
    private static final String PREFIX = "jvn-puppeteer-asset:";

    /**
     * The dragged asset: its path in the project and a name for the new entity. {@code null} texts become
     * empty.
     */
    record Payload(String relativePath, String suggestedName) {
        Payload {
            relativePath = relativePath == null ? "" : relativePath.trim();
            suggestedName = suggestedName == null ? "" : suggestedName.trim();
        }

        /** Returns whether there is a path. */
        boolean isValid() {
            return !relativePath.isBlank();
        }
    }

    private PuppeteerAssetTransfer() {
    }

    /** Returns the text for a drag, or an empty string if the path is blank. */
    static String encode(String relativePath, String suggestedName) {
        Payload payload = new Payload(relativePath, suggestedName);
        if (!payload.isValid()) return "";
        return PREFIX + encodePart(payload.relativePath()) + "|" + encodePart(payload.suggestedName());
    }

    /** Returns the asset in a dragged text, or {@code null} if the text doesn't come from {@link #encode}. */
    static Payload decode(String raw) {
        if (raw == null || !raw.startsWith(PREFIX)) return null;
        String encoded = raw.substring(PREFIX.length());
        int delimiter = encoded.indexOf('|');
        if (delimiter < 0) return null;
        String relativePath = decodePart(encoded.substring(0, delimiter));
        String suggestedName = decodePart(encoded.substring(delimiter + 1));
        Payload payload = new Payload(relativePath, suggestedName);
        return payload.isValid() ? payload : null;
    }

    /** Returns the asset being dragged, or {@code null} if something else is dragged. */
    static Payload fromDragboard(Dragboard dragboard) {
        return dragboard == null ? null : decode(dragboard.getString());
    }

    /** Encodes a text as URL-safe Base64 without padding, so that it can't contain the separator {@code |}. */
    private static String encodePart(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            (value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
    }

    /** Reverses {@link #encodePart}. Text that isn't Base64 gives an empty string. */
    private static String decodePart(String value) {
        if (value == null || value.isBlank()) return "";
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(value);
            return new String(decoded, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return "";
        }
    }
}
