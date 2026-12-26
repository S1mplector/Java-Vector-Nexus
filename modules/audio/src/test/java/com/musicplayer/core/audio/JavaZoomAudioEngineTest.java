package com.musicplayer.core.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jvn.fx.testkit.FxToolkitExtension;
import com.musicplayer.data.models.Song;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

@ExtendWith(FxToolkitExtension.class)
class JavaZoomAudioEngineTest {

    @Test
    void basicPlayerGainRemainsInNormalizedApiRange() {
        assertEquals(0.0, JavaZoomAudioEngine.normalizeBasicPlayerGain(-1.0));
        assertEquals(0.0, JavaZoomAudioEngine.normalizeBasicPlayerGain(Double.NaN));
        assertEquals(0.65, JavaZoomAudioEngine.normalizeBasicPlayerGain(0.65));
        assertEquals(1.0, JavaZoomAudioEngine.normalizeBasicPlayerGain(2.0));
    }

    /** The hybrid engine disposes this one when it switches to MP3, and uses it again for the next OGG. */
    @Test
    void playsAgainAfterItWasDisposed(@TempDir Path folder) throws Exception {
        Path track = folder.resolve("track.wav");
        AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
        try (AudioInputStream silence = new AudioInputStream(new ByteArrayInputStream(new byte[1600]), format, 800)) {
            AudioSystem.write(silence, AudioFileFormat.Type.WAVE, track.toFile());
        }
        Song song = new Song(0L, "track", null, null, null, 0L, track.toString(), 0, 0);
        JavaZoomAudioEngine engine = new JavaZoomAudioEngine();
        assertTrue(engine.loadSong(song));

        engine.dispose();

        assertTrue(engine.loadSong(song));
        engine.dispose();
    }
}
