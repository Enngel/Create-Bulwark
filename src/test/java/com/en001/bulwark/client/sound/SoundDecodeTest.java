package com.en001.bulwark.client.sound;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundDecodeTest {
    private static final Path SOUNDS = Path.of("src/main/resources/assets/create_bulwark/sounds");

    @Test
    void theGameCanReadEveryFile() throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.walk(SOUNDS)) {
            files = s.filter(p -> p.toString().endsWith(".ogg")).toList();
        }
        assertTrue(files.size() > 120, "expected the full sound list, found " + files.size());
        for (Path f : files) {
            float[] pcm = read(f);
            float peak = 0;
            for (float v : pcm) {
                peak = Math.max(peak, Math.abs(v));
            }
            assertTrue(pcm.length > 44100 / 50, f + ": only " + pcm.length + " samples");
            assertTrue(peak > 0.02f && peak < 1.0f, f + ": peak " + peak);
        }
    }

    @Test
    void loopsCloseWithoutAStep() throws IOException {
        for (String name : List.of("field/hum", "field/hum_bubble", "field/hum_hull", "field/hum_strained", "field/hum_critical",
                "machine/loop", "machine/loop_heavy")) {
            float[] pcm = read(SOUNDS.resolve(name + ".ogg"));
            assertTrue(pcm.length > 44100 * 3, name + ": too short to loop without tiring the ear");
            float widest = 0;
            for (int i = 1; i < pcm.length; i++) {
                widest = Math.max(widest, Math.abs(pcm[i] - pcm[i - 1]));
            }
            float seam = Math.abs(pcm[0] - pcm[pcm.length - 1]);
            assertTrue(seam <= widest, name + ": step " + seam + " at the seam, at most " + widest + " inside");
        }
    }

    private static float[] read(Path file) throws IOException {
        FloatArrayList out = new FloatArrayList();
        try (InputStream in = Files.newInputStream(file); JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
            assertEquals(1, ogg.getFormat().getChannels(), file + ": must be mono, stereo has no position in the world");
            assertEquals(44100f, ogg.getFormat().getSampleRate(), file + ": sample rate");
            while (ogg.readChunk(out::add)) {
            }
        }
        return out.toFloatArray();
    }
}
