package com.jvn.editor.ui.actioneditor;

import com.jvn.core.text.TextValues;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import org.jspecify.annotations.Nullable;

/**
 * The dialogs that show what Puppeteer found in a timeline and what it is about to do, before a timeline is
 * registered or its code is generated.
 *
 * <p>They only show and ask. The caller runs the diagnostics (see {@link PuppeteerVerification}) and does the work
 * in the callbacks, which run on the JavaFX thread after the dialog has closed.
 */
final class PuppeteerExportReviewDialogs {
    private static final String STYLE_HEADING = "-fx-font-size: 11px; -fx-font-weight: bold;";
    private static final String STYLE_WARNING_HEADING = "-fx-text-fill: #ffe2a8; " + STYLE_HEADING;
    private static final String STYLE_OPTION = "-fx-text-fill: #d0d0d0; -fx-font-size: 11px;";

    private final ActionEditorDialogOverlay overlay;

    /** Creates the dialogs, which open in {@code overlay}. */
    PuppeteerExportReviewDialogs(ActionEditorDialogOverlay overlay) {
        this.overlay = overlay;
    }

    /**
     * What the user is asked to confirm before a timeline is registered.
     *
     * @param name the valid name to register the timeline under
     * @param summary the size of the export
     * @param findings the diagnostics of the timeline, without errors
     * @param filePath where the timeline will be written
     * @param backupPath where an existing file will be copied first
     * @param stagedPreview whether code staged in the preview becomes the registered timeline
     * @param followUp whether something else happens afterwards, such as closing the window
     */
    record Registration(
        String name,
        TimelineExportSummary summary,
        List<TimelineDiagnostic.Message> findings,
        String filePath,
        String backupPath,
        boolean stagedPreview,
        boolean followUp
    ) {}

    /**
     * What the user is asked to confirm before code is generated.
     *
     * @param title title of the dialog
     * @param header text below the title
     * @param actionLabel the text of the button that continues
     * @param details the steps that will be done, one sentence each
     * @param summary the size of the export
     * @param orbitWarnings rotations that will not be exported around their pivot
     * @param layerWarnings character layers that the game would not find
     */
    record CodeGeneration(
        String title,
        String header,
        String actionLabel,
        List<String> details,
        TimelineExportSummary summary,
        List<TimelineDiagnostic.Message> orbitWarnings,
        List<TimelineDiagnostic.Message> layerWarnings
    ) {}

    /**
     * A box that makes warnings stop the action when the user ticks it.
     *
     * @param box the box in the dialog
     * @param kind name of the warnings, such as {@code orbit-pivot}
     * @param findings the warnings, which are shown if they stop the action
     */
    private record StrictCheck(CheckBox box, String kind, List<TimelineDiagnostic.Message> findings) {}

    /** Shows diagnostics that the user can only close. */
    void showFindings(String title, String header, List<TimelineDiagnostic.Message> findings) {
        overlay.showDialog(
            title,
            header,
            findingsContent(findings),
            ActionEditorDialogOverlay.ActionSpec.neutral("Close", overlay::hideOverlay).defaultFocus(true)
        );
    }

    /** Shows diagnostics with a button that continues in spite of them. */
    void showFindings(
        String title,
        String header,
        List<TimelineDiagnostic.Message> findings,
        String continueText,
        Runnable onContinue
    ) {
        overlay.showDialog(
            title,
            header,
            findingsContent(findings),
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.accent(continueText, onContinue)
        );
    }

    /**
     * Asks whether to register a timeline. It shows the steps and warnings, and lets the user turn single kinds
     * of warnings into reasons to stop. If a ticked kind has warnings, they are shown and nothing is
     * registered.
     *
     * @param registration what will be registered and what was found in it
     * @param onRegister receives whether the story should wait for the timeline to finish
     */
    void confirmRegistration(Registration registration, Consumer<Boolean> onRegister) {
        confirmRegistration(registration, null, false, onRegister);
    }

    void confirmRegistration(Registration registration, String destination, boolean wait, Consumer<Boolean> onRegister) {
        String name = registration.name();
        List<TimelineDiagnostic.Message> findings = registration.findings();
        boolean hasWarnings = findings.stream()
            .anyMatch(message -> message.severity() == TimelineDiagnostic.Severity.WARNING);

        VBox body = new VBox(10);
        body.setFillWidth(true);
        body.getChildren().add(summaryContent(registration.summary()));
        var details = registrationDetails(registration);
        if (destination != null) {
            details.set(details.size() - 1, "Apply the playback command to " + destination + ". Save the script in the editor.");
        }
        body.getChildren().add(detailsContent(details));
        if (hasWarnings) {
            body.getChildren().add(warningHeading("Warnings that will be accepted if you continue:"));
            body.getChildren().add(findingsContent(findings));
        }
        List<StrictCheck> strictChecks = new ArrayList<>();
        addStrictCheck(body, strictChecks, "orbit-pivot", "registration",
            findingsWith(findings, PuppeteerVerification.ORBIT_PIVOT_RISK_MARKER));
        addStrictCheck(body, strictChecks, "unresolved-layer", "registration",
            findingsWith(findings, PuppeteerVerification.UNRESOLVED_LAYER_PROXY_MARKER));

        Label playbackHeader = new Label("Timeline playback:");
        playbackHeader.setStyle("-fx-text-fill: #d8eefc; " + STYLE_HEADING);
        ToggleGroup playbackGroup = new ToggleGroup();
        RadioButton nonBlockingOption = playbackOption(playbackGroup,
            "Non-blocking - dialogue can continue during playback");
        nonBlockingOption.setSelected(true);
        RadioButton blockingOption = playbackOption(playbackGroup,
            "Blocking - VNS waits for the timeline to finish before advancing");
        if (wait) blockingOption.setSelected(true);
        body.getChildren().addAll(playbackHeader, nonBlockingOption, blockingOption);

        overlay.showDialog(
            hasWarnings ? "Register Timeline With Warnings?" : "Register Timeline?",
            "Review exactly what Puppeteer will do before it saves and registers \"" + name + "\".",
            body,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.accent(destination == null ? "Register" : "Save and Apply", () -> {
                StrictCheck blocking = firstTicked(strictChecks);
                if (blocking != null) {
                    showFindings(
                        "Registration Blocked",
                        "Strict validation is on for this registration. Resolve the " + blocking.kind()
                            + " warnings below before registering.",
                        blocking.findings()
                    );
                    return;
                }
                onRegister.accept(blockingOption.isSelected());
            })
        );
    }

    /**
     * Asks whether to generate code. As in {@link #confirmRegistration}, the user can make kinds of warnings
     * stop the action.
     *
     * @param onContinue runs if the user continues and no ticked kind has warnings
     */
    void confirmCodeGeneration(CodeGeneration generation, Runnable onContinue) {
        VBox body = new VBox(10);
        body.setFillWidth(true);
        body.getChildren().add(summaryContent(generation.summary()));
        body.getChildren().add(detailsContent(generation.details()));

        List<StrictCheck> strictChecks = new ArrayList<>();
        if (!generation.orbitWarnings().isEmpty()) {
            body.getChildren().add(warningHeading("Orbit-pivot warnings that will be accepted if you continue:"));
            body.getChildren().add(findingsContent(generation.orbitWarnings()));
            addStrictCheck(body, strictChecks, "orbit-pivot", "action", generation.orbitWarnings());
        }
        if (!generation.layerWarnings().isEmpty()) {
            body.getChildren().add(
                warningHeading("Unresolved-layer warnings that will be accepted if you continue:"));
            body.getChildren().add(findingsContent(generation.layerWarnings()));
            addStrictCheck(body, strictChecks, "unresolved-layer", "action", generation.layerWarnings());
        }

        overlay.showDialog(
            generation.title(),
            generation.header(),
            body,
            ActionEditorDialogOverlay.ActionSpec.neutral("Cancel", overlay::hideOverlay).defaultFocus(true),
            ActionEditorDialogOverlay.ActionSpec.accent(generation.actionLabel(), () -> {
                StrictCheck blocking = firstTicked(strictChecks);
                if (blocking != null) {
                    showFindings(
                        "Action Blocked",
                        "Strict validation is on for this action. Resolve the " + blocking.kind()
                            + " warnings below before continuing.",
                        blocking.findings()
                    );
                    return;
                }
                onContinue.run();
            })
        );
    }

    /** Returns the steps of a registration, one sentence each, in the order they are done. */
    private static List<String> registrationDetails(Registration registration) {
        String name = registration.name();
        List<String> details = new ArrayList<>();
        details.add("Validate the timeline name and runtime registration diagnostics.");
        details.add("Capture current scene entity snapshots so Puppeteer can reopen the animation with the same visible scene context.");
        details.add("Convert the visual timeline to TimelineData named \"" + name + "\".");
        details.add("Generate a named JES export with VNS usage comments and Puppeteer metadata comments.");
        details.add("Write the file to: " + registration.filePath());
        details.add("If that file already exists, write a backup to: " + registration.backupPath());
        details.add("Save Puppeteer anchor/orbit metadata for this project.");
        details.add("Register the TimelineData in TimelineRegistry for immediate runtime/VNS playback in this editor session.");
        details.add("Mark the animation clean, remove its autosave draft, and add it to Puppeteer's recent registered timelines.");
        if (registration.stagedPreview()) {
            details.add("Keep the currently staged code-preview model as the saved registered model.");
        }
        if (registration.followUp()) {
            details.add("Run the requested follow-up action after registration succeeds, such as closing this Puppeteer window.");
        }
        details.add("This will not insert or edit any .vns script line; reference it manually with @external jes_timeline " + name + " when needed.");
        return details;
    }

    /** Returns the findings whose description contains a marker, which {@link PuppeteerVerification} puts there. */
    private static List<TimelineDiagnostic.Message> findingsWith(
        List<TimelineDiagnostic.Message> findings,
        String marker
    ) {
        return findings.stream().filter(message -> message.description().contains(marker)).toList();
    }

    /**
     * Adds a box for one kind of warning. Nothing is added if there are no such warnings.
     *
     * @param scope word for the action that the warnings would stop
     */
    private static void addStrictCheck(
        VBox body,
        List<StrictCheck> checks,
        String kind,
        String scope,
        List<TimelineDiagnostic.Message> findings
    ) {
        if (findings.isEmpty()) return;
        CheckBox box = new CheckBox("Treat " + kind + " warnings as blocking for this " + scope);
        box.setStyle(STYLE_OPTION);
        body.getChildren().add(box);
        checks.add(new StrictCheck(box, kind, findings));
    }

    /**
     * Returns the first ticked box, or {@code null}. Every box has warnings, so a ticked one always stops the
     * action.
     */
    private static @Nullable StrictCheck firstTicked(List<StrictCheck> checks) {
        for (StrictCheck check : checks) {
            if (check.box().isSelected()) return check;
        }
        return null;
    }

    /** Creates a choice for how the story plays the timeline. */
    private static RadioButton playbackOption(ToggleGroup group, String text) {
        RadioButton option = new RadioButton(text);
        option.setToggleGroup(group);
        option.setStyle(STYLE_OPTION);
        return option;
    }

    /** Creates the heading above a list of warnings. */
    private static Label warningHeading(String text) {
        Label heading = new Label(text);
        heading.setStyle(STYLE_WARNING_HEADING);
        return heading;
    }

    /**
     * Creates a box with the number of lines, tracks and actions, the entities that move and, for a large
     * export, a warning.
     */
    private static VBox summaryContent(TimelineExportSummary summary) {
        VBox content = new VBox(4);
        content.setFillWidth(true);
        content.setMaxWidth(520);
        content.setStyle(
            "-fx-background-color: #14202b;"
                + "-fx-background-radius: 6;"
                + "-fx-border-color: #2c4257;"
                + "-fx-border-radius: 6;"
                + "-fx-padding: 8 10;"
        );

        Label statsLine = new Label(String.format(
            Locale.ROOT,
            "%d lines (%d metadata comments, %d script actions) - %d tracks - %d actions - %.1fs duration",
            summary.totalLineCount(),
            summary.commentLineCount(),
            summary.actionLineCount(),
            summary.trackCount(),
            summary.actionCount(),
            summary.durationMs() / 1000.0
        ));
        statsLine.setWrapText(true);
        statsLine.setStyle("-fx-text-fill: #d8eefc; " + STYLE_HEADING);
        content.getChildren().add(statsLine);

        if (!summary.affectedEntityNames().isEmpty()) {
            Label affected = new Label("Affected: " + String.join(", ", summary.affectedEntityNames()));
            affected.setWrapText(true);
            affected.setStyle("-fx-text-fill: #9eb8d8; -fx-font-size: 11px;");
            content.getChildren().add(affected);
        }

        if (summary.isLarge()) {
            Label warning = warningHeading("Large export - may increase editor parse time and runtime script load.");
            warning.setWrapText(true);
            content.getChildren().add(warning);
        }

        return content;
    }

    /** Creates a list of the steps, each with a dash. */
    private static VBox detailsContent(List<String> details) {
        VBox content = new VBox(8);
        content.setFillWidth(true);
        content.setMaxWidth(520);
        content.setStyle("-fx-padding: 0 0 2 0;");

        for (String detail : details) {
            HBox row = new HBox(8);
            row.setAlignment(Pos.TOP_LEFT);
            Label bullet = new Label("-");
            bullet.setStyle("-fx-text-fill: #7ab3e0; -fx-font-size: 12px; -fx-font-weight: bold;");
            Label text = new Label(detail.trim());
            text.setWrapText(true);
            text.setMaxWidth(470);
            text.setStyle("-fx-text-fill: #d7d7d7; -fx-font-size: 11px;");
            HBox.setHgrow(text, Priority.ALWAYS);
            row.getChildren().addAll(bullet, text);
            content.getChildren().add(row);
        }
        return content;
    }

    /** Creates a list of findings. If there are none, it says so. {@code null} entries are skipped. */
    private static VBox findingsContent(List<TimelineDiagnostic.Message> findings) {
        VBox content = new VBox(8);
        content.setFillWidth(true);
        content.setMaxWidth(500);
        content.setStyle("-fx-padding: 0 0 2 0;");

        List<TimelineDiagnostic.Message> shown = findings.stream().filter(Objects::nonNull).toList();
        if (shown.isEmpty()) {
            shown = List.of(new TimelineDiagnostic.Message(
                TimelineDiagnostic.Severity.INFO,
                "(timeline)",
                "No issues found.",
                ""
            ));
        }

        for (TimelineDiagnostic.Message finding : shown) {
            content.getChildren().add(findingRow(finding));
        }
        return content;
    }

    /**
     * Creates a row with the finding's severity, entity, description and, if there is one, its fix. A missing
     * severity counts as information.
     */
    private static Node findingRow(TimelineDiagnostic.Message finding) {
        TimelineDiagnostic.Severity severity = finding.severity() == null
            ? TimelineDiagnostic.Severity.INFO
            : finding.severity();

        Label badge = new Label(severityLabel(severity));
        badge.setMinWidth(58);
        badge.setAlignment(Pos.CENTER);
        badge.setStyle(severityBadgeStyle(severity));

        Label target = new Label(TextValues.firstNonBlankOrEmpty(finding.entityOrTrack(), "(timeline)"));
        target.setWrapText(true);
        target.setStyle("-fx-text-fill: #f0f0f0; " + STYLE_HEADING);

        Label description = new Label(
            TextValues.firstNonBlankOrEmpty(finding.description(), "No details available."));
        description.setWrapText(true);
        description.setStyle("-fx-text-fill: #cfcfcf; -fx-font-size: 11px;");

        VBox text = new VBox(3, target, description);
        text.setFillWidth(true);
        HBox.setHgrow(text, Priority.ALWAYS);

        String quickFix = finding.quickFix();
        if (quickFix != null && !quickFix.isBlank()) {
            Label fix = new Label("Fix: " + quickFix.trim());
            fix.setWrapText(true);
            fix.setStyle("-fx-text-fill: #9eb8d8; -fx-font-size: 11px;");
            text.getChildren().add(fix);
        }

        HBox row = new HBox(10, badge, text);
        row.setAlignment(Pos.TOP_LEFT);
        row.setMaxWidth(Double.MAX_VALUE);
        row.setStyle(
            "-fx-background-color: #111111;"
                + "-fx-background-radius: 6;"
                + "-fx-border-color: #2e2e2e;"
                + "-fx-border-radius: 6;"
                + "-fx-padding: 8 10;"
        );
        return row;
    }

    /** Returns the text of a severity's badge. */
    private static String severityLabel(TimelineDiagnostic.Severity severity) {
        return switch (severity) {
            case ERROR -> "ERROR";
            case WARNING -> "WARN";
            case INFO -> "INFO";
        };
    }

    /** Returns the colors and shape of a severity's badge as CSS. */
    private static String severityBadgeStyle(TimelineDiagnostic.Severity severity) {
        String colors = switch (severity) {
            case ERROR -> "-fx-background-color: #5d2430; -fx-text-fill: #ffd9df; -fx-border-color: #8a3a49;";
            case WARNING -> "-fx-background-color: #4b3a1d; -fx-text-fill: #ffe2a8; -fx-border-color: #765c2d;";
            case INFO -> "-fx-background-color: #213a4a; -fx-text-fill: #d8eefc; -fx-border-color: #365a70;";
        };
        return colors
            + " -fx-background-radius: 999;"
            + " -fx-border-radius: 999;"
            + " -fx-font-size: 10px;"
            + " -fx-font-weight: bold;"
            + " -fx-padding: 3 8;";
    }
}
