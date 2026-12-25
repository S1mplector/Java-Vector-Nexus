package com.jvn.editor.ui.actioneditor;

import java.util.List;
import java.util.Locale;

/** The kinds of errors that Puppeteer explains, each with a first suggestion for fixing it. */
enum PuppeteerErrorType {
    VALIDATION("Validation",
        "Correct the highlighted field or timeline diagnostic, then try again.",
        "duration", "timeline name", "validation"),
    PROJECT_CONTEXT("Project context",
        "Open Puppeteer from a project-backed scene or reopen the project in the editor.",
        "project root", "project-backed"),
    CODE_PARSE("Code parse",
        "Check the edited JES timeline code for missing braces, missing quoted targets, or invalid values.",
        "parse", "syntax", "code"),
    EXPORT("Export",
        "Open the code pane diagnostics and fix blocking export errors before copying or registering.",
        "export", "generate"),
    SAVE_IO("Save / disk",
        "Confirm the project folder exists, is writable, and is not locked by another process.",
        "save", "disk", "write"),
    REGISTRATION("Runtime registration",
        "Run Runtime Verification and fix errors before registering for VNS interop.",
        "register", "runtime"),
    PREVIEW("Preview",
        "Regenerate the code preview, then stage the code again once parser diagnostics are clear.",
        "preview"),
    ASSET("Asset",
        "Relink missing image or stage assets from inside the project folder.",
        "asset", "image", "missing"),
    AUDIO("Audio",
        "Check the audio path, channel, and file format, then retry preview or registration.",
        "audio", "media"),
    CLIP("Animation clip",
        "Verify the clip still matches the selected track and entity/property type.",
        "clip"),
    CLIPBOARD("Clipboard",
        "Try copying again after focusing the editor window.",
        "clipboard", "copy"),
    TIMELINE("Timeline",
        "Check timeline duration, loop region bounds, and playhead position. Use Fit Duration if needed.",
        "timeline", "loop", "playhead"),
    KEYFRAME("Keyframe",
        "Verify keyframe times are non-negative and properly sorted. Use Timeline Diagnostics to locate conflicts.",
        "keyframe", "key", "kf"),
    PROPERTY("Property",
        "Confirm the property is supported for the selected entity type. Check value ranges in the Keyframe Editor.",
        "property", "prop", "channel"),
    ENTITY("Entity / Track",
        "Ensure the entity exists in the project and is visible in the Entities tab. Check spelling and case sensitivity.",
        "entity", "track", "sprite", "character"),
    CAMERA("Camera",
        "Verify camera bounds are within the viewport. Check DOF values are non-negative and within valid ranges.",
        "camera", "dof", "zoom", "pan"),
    CUE("Cue",
        "Confirm audio cue files exist and event cue payloads are valid. Check cue timing is within timeline duration.",
        "cue", "event", "marker"),
    INTERPOLATION("Interpolation",
        "Verify easing curve control points are valid. Try resetting to LINEAR or a built-in easing preset.",
        "easing", "interpol", "curve", "bezier"),
    IMPORT("Import",
        "Check the source file exists and has a valid format. Ensure you have read permissions on the file.",
        "import", "load", "read"),
    STATE("State",
        "Try undoing recent changes or reopening Puppeteer. Check if the command stack is corrupted.",
        "state", "undo", "redo", "command"),
    PLAYBACK("Playback",
        "Verify the timeline has keyframes to play. Check if auto-key is enabled and try setting a keyframe first.",
        "playback", "play", "pause", "stop"),
    UNKNOWN("Unknown",
        "Review the selected timeline, track, and project context, then try again.");

    private final String label;
    private final String hint;
    private final List<String> keywords;

    PuppeteerErrorType(String label, String hint, String... keywords) {
        this.label = label;
        this.hint = hint;
        this.keywords = List.of(keywords);
    }

    String label() {
        return label;
    }

    String hint() {
        return hint;
    }

    /** Finds the first type, in the order above, that has a keyword in the message. */
    static PuppeteerErrorType of(String message) {
        String text = message.toLowerCase(Locale.ROOT);
        for (PuppeteerErrorType type : values()) {
            if (type.keywords.stream().anyMatch(text::contains)) return type;
        }
        return UNKNOWN;
    }
}
