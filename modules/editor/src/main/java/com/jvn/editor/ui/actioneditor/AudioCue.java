package com.jvn.editor.ui.actioneditor;

import java.util.Locale;

/**
 * A sound that starts at a time of a Puppeteer animation. Cues are ordered by time only, so two different cues
 * at the same time compare as equal although {@code equals} tells them apart.
 *
 * <p>The channel is stored as given; which channels exist is decided by the code that plays the timeline.
 */
public class AudioCue implements Comparable<AudioCue> {
    private double timeMs;
    private String audioFile;
    private String channel; // "music", "sound", "voice"
    private double volume = 1.0;
    private boolean fadeIn = false;
    private double fadeDurationMs = 0;

    /**
     * Creates a cue at full volume without a fade.
     *
     * @param timeMs start in milliseconds; negative times and values that aren't finite become 0
     * @param audioFile path of the audio file; {@code null} becomes an empty text
     * @param channel {@code music}, {@code sound} or {@code voice}; blank for {@code sound}
     */
    public AudioCue(double timeMs, String audioFile, String channel) {
        this.timeMs = Keyframe.sanitizeNonNegativeFinite(timeMs, 0.0);
        this.audioFile = normalizeText(audioFile);
        this.channel = normalizeChannel(channel);
    }

    /** Returns the start in milliseconds. */
    public double getTimeMs() { return timeMs; }
    /** Sets the start in milliseconds. Negative times become 0, and values that aren't finite are ignored. */
    public void setTimeMs(double timeMs) { this.timeMs = Keyframe.sanitizeNonNegativeFinite(timeMs, this.timeMs); }

    /** Returns the path of the audio file, never {@code null}. */
    public String getAudioFile() { return audioFile; }
    /** Sets the path of the audio file. It is trimmed, and {@code null} becomes an empty text. */
    public void setAudioFile(String audioFile) { this.audioFile = normalizeText(audioFile); }

    /** Returns the channel that plays the sound. */
    public String getChannel() { return channel; }
    /** Sets the channel that plays the sound; blank for {@code sound}. */
    public void setChannel(String channel) { this.channel = normalizeChannel(channel); }

    /** Returns the volume from 0 to 1. */
    public double getVolume() { return volume; }
    /** Sets the volume, limited to 0 to 1. Values that aren't finite are ignored. */
    public void setVolume(double volume) { this.volume = clamp01Finite(volume, this.volume); }

    /** Returns whether the sound fades in. */
    public boolean isFadeIn() { return fadeIn; }
    /** Sets whether the sound fades in over {@link #getFadeDurationMs()}. */
    public void setFadeIn(boolean fadeIn) { this.fadeIn = fadeIn; }

    /** Returns the length of the fade in milliseconds. */
    public double getFadeDurationMs() { return fadeDurationMs; }
    /**
     * Sets the length of the fade in milliseconds. Negative values become 0, and values that aren't finite are
     * ignored.
     */
    public void setFadeDurationMs(double fadeDurationMs) {
        this.fadeDurationMs = Keyframe.sanitizeNonNegativeFinite(fadeDurationMs, this.fadeDurationMs);
    }

    /** Returns an independent copy. */
    public AudioCue copy() {
        AudioCue c = new AudioCue(timeMs, audioFile, channel);
        c.volume = volume;
        c.fadeIn = fadeIn;
        c.fadeDurationMs = fadeDurationMs;
        return c;
    }

    @Override
    public int compareTo(AudioCue other) {
        return Double.compare(this.timeMs, other.timeMs);
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "AudioCue[t=%.0fms, %s, %s]", timeMs, channel, audioFile);
    }

    /** Returns the trimmed text, never {@code null}. */
    private static String normalizeText(String value) {
        return value == null ? "" : value.trim();
    }

    /** Returns the trimmed channel, or {@code sound} if it is blank. Its case is kept. */
    private static String normalizeChannel(String channel) {
        String normalized = normalizeText(channel);
        return normalized.isBlank() ? "sound" : normalized;
    }

    /** Limits a number to 0 to 1, or returns the fallback if it isn't finite. */
    private static double clamp01Finite(double value, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        if (value < 0.0) return 0.0;
        if (value > 1.0) return 1.0;
        return value;
    }
}
