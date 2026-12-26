package com.en001.bulwark.network;

import com.en001.bulwark.core.PanelStress;
import com.en001.bulwark.core.SectorModel;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WireTextTest {
    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }

    @Test
    void longTextsAreShortened() {
        assertEquals("", WireText.clip(null, 4));
        assertEquals("abcd", WireText.clip("abcd", 4));
        assertEquals("abcd", WireText.clip("abcde", 4));
        assertEquals("abc", WireText.clip("abc\uD83D\uDE00", 4), "half a character is not sent");
    }

    @Test
    void anAnalyzerAnswersWhateverTheTextsAre() {
        String huge = "x".repeat(5000);
        AnalyzerPayloads.Data sent = new AnalyzerPayloads.Data(BlockPos.ZERO, true, BlockPos.ZERO, huge, new float[0], new float[0],
                new float[0], new float[0], List.of(new AnalyzerPayloads.Hit(3, huge, 2f, false, 1, huge)), new float[SectorModel.COUNT],
                new float[PanelStress.COUNT], 0L, false, 0);
        RegistryFriendlyByteBuf b = buffer();
        AnalyzerPayloads.Data.STREAM_CODEC.encode(b, sent);
        AnalyzerPayloads.Data got = AnalyzerPayloads.Data.STREAM_CODEC.decode(b);
        assertEquals(256, got.verdict().length());
        assertEquals(128, got.hits().get(0).source().length());
        assertEquals(0, b.readableBytes(), "everything was read");
    }

    @Test
    void payloadsDoNotWriteLimitedTextsThemselves() throws Exception {
        Pattern allowed = Pattern.compile("MAX_TEXT|262144|p\\.name|buf\\.writeUtf\\(clip");
        List<String> found = new ArrayList<>();
        try (var files = Files.list(Path.of("src/main/java/com/en001/bulwark/network"))) {
            for (Path f : files.toList()) {
                for (String line : Files.readAllLines(f)) {
                    if (line.contains(".writeUtf(") && !allowed.matcher(line).find()) {
                        found.add(f.getFileName() + ": " + line.strip());
                    }
                }
            }
        }
        assertTrue(found.isEmpty(), "use WireText.write: " + found);
    }
}
