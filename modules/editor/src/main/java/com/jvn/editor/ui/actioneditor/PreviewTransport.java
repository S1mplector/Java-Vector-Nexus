package com.jvn.editor.ui.actioneditor;

/** Window-local audition controls. Direction never changes exported keys or the project's loop flag. */
final class PreviewTransport {
    enum Mode {
        FORWARD("Forward"), REVERSE("Reverse"), PING_PONG("Ping-Pong");
        final String label;
        Mode(String label) { this.label = label; }
    }

    private Mode mode = Mode.FORWARD;
    private boolean returning;

    Mode mode() { return mode; }

    void setMode(Mode mode) {
        this.mode = mode;
        returning = false;
    }

    /** Restart at the useful end when pressing Play again after completion. */
    void prepare(AnimationProject project) {
        double time = project.getPlayheadMs();
        boolean region = project.hasLoopRegion() && (project.isLooping() || mode == Mode.PING_PONG);
        double start = region ? project.getLoopStartMs() : 0;
        double end = region ? project.getLoopEndMs() : project.getTotalDurationMs();
        if (mode == Mode.PING_PONG) {
            if (time <= start || time > end) {
                project.setPlayheadMs(start);
                returning = false;
            }
        } else if (mode == Mode.REVERSE) {
            if (time <= start || time > end) project.setPlayheadMs(end);
        } else if (time >= end) project.setPlayheadMs(start);
    }

    /** Advances by elapsed time, including any overshoot. Returns true at the end of one-shot playback. */
    boolean advance(AnimationProject project, double elapsed) {
        if (!Double.isFinite(elapsed) || elapsed <= 0) return false;
        double time = project.getPlayheadMs();
        if (mode == Mode.PING_PONG) {
            double start = project.hasLoopRegion() ? project.getLoopStartMs() : 0;
            double end = project.hasLoopRegion() ? project.getLoopEndMs() : project.getTotalDurationMs();
            double length = end - start;
            double offset = Math.clamp(time - start, 0, length);
            double phase = ((returning ? 2 * length - offset : offset) + elapsed) % (2 * length);
            returning = phase >= length;
            project.setPlayheadMs(start + (returning ? 2 * length - phase : phase));
            return false;
        }
        boolean reverse = mode == Mode.REVERSE;
        double next = project.playheadAfter(reverse ? -elapsed : elapsed);
        project.setPlayheadMs(next);
        return !project.isLooping() && (reverse ? next <= 0 : next >= project.getTotalDurationMs());
    }
}
