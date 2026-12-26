package com.musicplayer.core.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.jvn.fx.testkit.FxToolkitExtension;
import com.musicplayer.data.models.Song;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javazoom.jlgui.basicplayer.BasicPlayerEvent;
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

    /**
     * The hybrid engine disposes this one when it switches to MP3, and uses it again for the next OGG. The file is
     * not audio, so that the test stops before it needs a sound device.
     */
    @Test
    void opensFilesAgainAfterItWasDisposed(@TempDir Path folder) throws Exception {
        Path track = Files.writeString(folder.resolve("track.ogg"), "not audio");
        Song song = new Song(0L, "track", null, null, null, 0L, track.toString(), 0, 0);
        BlockingQueue<Integer> events = new LinkedBlockingQueue<>();
        JavaZoomAudioEngine engine = new JavaZoomAudioEngine() {
            @Override
            public void stateUpdated(BasicPlayerEvent event) {
                events.add(event.getCode());
            }
        };
        engine.dispose();

        assertFalse(engine.loadSong(song));

        assertEquals(BasicPlayerEvent.OPENING, events.poll(10, TimeUnit.SECONDS));
        engine.dispose();
    }
}
