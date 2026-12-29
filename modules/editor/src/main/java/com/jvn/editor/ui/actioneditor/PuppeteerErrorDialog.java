package com.jvn.editor.ui.actioneditor;

import com.jvn.editor.ui.EditorDialogs;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/** Explains errors inside the Puppeteer window, with suggestions and a report that can be copied. */
final class PuppeteerErrorDialog {
    private final ActionEditorDialogOverlay overlay;

    /** Creates a dialog that opens in {@code overlay}. */
    PuppeteerErrorDialog(ActionEditorDialogOverlay overlay) {
        this.overlay = overlay;
    }

    /** Shows that something, such as {@code clip 'walk'}, could not be saved. */
    void showSaveFailed(String what, @Nullable String detail) {
        Platform.runLater(() -> show(
            PuppeteerErrorType.SAVE_IO,
            "Save Failed",
            "Could not save " + what + " to disk.",
            detail,
            null));
    }

    /** Shows an error whose type is worked out from its text. */
    void show(String title, String header, @Nullable String detail) {
        show(PuppeteerErrorType.of(title + " " + header + " " + (detail == null ? "" : detail)),
            title, header, detail, null);
    }

    /**
     * Shows an error. Call it on the JavaFX thread.
     *
     * @param type kind of error, which gives the first suggestion
     * @param title title of the dialog
     * @param header what failed; a general sentence is used if it is blank
     * @param detail why it failed. If it is blank, the message of {@code cause} is shown.
     * @param cause the exception, whose stack trace is added to the text for copying, or {@code null}
     */
    void show(PuppeteerErrorType type, String title, @Nullable String header, @Nullable String detail,
              @Nullable Throwable cause) {
        String summary = header == null || header.isBlank() ? "Puppeteer could not complete this action." : header.trim();
        String details = Stream.of(detail, cause == null ? null : cause.getMessage())
            .filter(text -> text != null && !text.isBlank())
            .map(String::trim)
            .findFirst().orElse("Unknown error");
        List<String> hints = hints(type, summary + " " + details);

        VBox content = new VBox(10,
            sectionLabel("Type"),
            bodyLabel(type.label(), "#9eb8d8"),
            sectionLabel("What happened"),
            bodyLabel(summary, "#d8d8d8"),
            sectionLabel("Details"),
            bodyLabel(details, "#e6a8b3"),
            sectionLabel("What you can try"));
        content.setFillWidth(true);
        for (String hint : hints) {
            content.getChildren().add(bodyLabel("- " + hint, "#b8b8b8"));
        }

        String report = report(type, title, summary, details, hints, cause);
        overlay.showDialog(
            title,
            "JVN could not complete this Puppeteer action.",
            content,
            ActionEditorDialogOverlay.ActionSpec.neutral("Copy Details", () -> EditorDialogs.copyToClipboard(report))
                .closeOnAction(false),
            ActionEditorDialogOverlay.ActionSpec.accent("Close", overlay::hideOverlay)
        );
    }

    /** Creates the heading above a part of the dialog. */
    private static Label sectionLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #f0f0f0; -fx-font-size: 11px; -fx-font-weight: bold;");
        return label;
    }

    /**
     * Creates a text that wraps.
     *
     * @param color CSS color of the text
     */
    private static Label bodyLabel(String text, String color) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 11px;");
        return label;
    }

    /**
     * Returns suggestions for an error, without repeats. The type's own comes first, then those for words in
     * the message, and last a reminder to copy the details.
     */
    static List<String> hints(PuppeteerErrorType type, String message) {
        String text = message.toLowerCase(Locale.ROOT);
        Set<String> hints = new LinkedHashSet<>();
        hints.add(type.hint());
        if (containsAny(text, "project root")) {
            hints.add(PuppeteerErrorType.PROJECT_CONTEXT.hint());
        }
        if (containsAny(text, "save", "disk", "write")) {
            hints.add("Confirm the destination folder exists and your account can write to it.");
        }
        if (containsAny(text, "parse", "code", "syntax")) {
            hints.add("Use the line-numbered diagnostics in the code pane to locate the bad action or property.");
        }
        if (containsAny(text, "asset", "image", "missing")) {
            hints.add("Verify referenced files exist relative to the project root.");
        }
        if (containsAny(text, "audio")) {
            hints.add("Use music, sound, or voice channels and keep audio assets under the project folder.");
        }
        if (containsAny(text, "timeline name", "filename")) {
            hints.add("Use a portable name like hero_intro_01 with no spaces or path separators.");
        }
        if (containsAny(text, "loop")) {
            hints.add("Ensure loop IN is before loop OUT and both are within the timeline duration.");
        }
        if (text.contains("duration") && text.contains("negative")) {
            hints.add("Timeline duration must be a positive number. Use Fit Duration to auto-adjust based on keyframes.");
        }
        if (containsAny(text, "snap", "grid")) {
            hints.add("Adjust the snap step value or disable snapping if you need finer time resolution.");
        }
        hints.add("Copy the details if you need to report the issue.");
        return new ArrayList<>(hints);
    }

    /** Returns whether the text contains any of the words. Case matters. */
    private static boolean containsAny(String text, String... words) {
        return Stream.of(words).anyMatch(text::contains);
    }

    /**
     * Returns the error as plain text for the clipboard, with the suggestions and the stack trace of
     * {@code cause}, if there is one.
     */
    static String report(
        PuppeteerErrorType type,
        String title,
        String header,
        String details,
        List<String> hints,
        @Nullable Throwable cause
    ) {
        StringBuilder report = new StringBuilder();
        report.append("Title: ").append(title).append('\n');
        report.append("Type: ").append(type.label()).append('\n');
        report.append("Summary: ").append(header).append('\n');
        report.append("Details: ").append(details).append('\n');
        report.append("\nSuggested next steps:\n");
        for (String hint : hints) {
            report.append("- ").append(hint).append('\n');
        }
        if (cause != null) {
            StringWriter stack = new StringWriter();
            cause.printStackTrace(new PrintWriter(stack));
            report.append("\nStack trace:\n").append(stack);
        }
        return report.toString().stripTrailing();
    }
}
