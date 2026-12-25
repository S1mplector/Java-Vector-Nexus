package com.jvn.editor.ui.actioneditor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PuppeteerErrorTypeTest {
    @Test
    void findsTheTypeFromTheMessage() {
        assertEquals(PuppeteerErrorType.SAVE_IO, PuppeteerErrorType.of("Disk is full"));
        assertEquals(PuppeteerErrorType.CLIPBOARD, PuppeteerErrorType.of("The clipboard is busy"));
        assertEquals(PuppeteerErrorType.CLIP, PuppeteerErrorType.of("Bad clip"));
        assertEquals(PuppeteerErrorType.UNKNOWN, PuppeteerErrorType.of("zzz"));
    }

    @Test
    void suggestsCheckingTheLoopOnlyForLoopErrors() {
        assertFalse(mentionsLoop(PuppeteerErrorDialog.hints(PuppeteerErrorType.AUDIO, "Missing audio in the project")));
        assertTrue(mentionsLoop(PuppeteerErrorDialog.hints(PuppeteerErrorType.TIMELINE, "The loop region is empty")));
    }

    private static boolean mentionsLoop(List<String> hints) {
        return hints.stream().anyMatch(hint -> hint.contains("loop IN"));
    }
}
