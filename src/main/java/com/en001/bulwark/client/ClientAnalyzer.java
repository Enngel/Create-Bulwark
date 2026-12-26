package com.en001.bulwark.client;

import com.en001.bulwark.network.AnalyzerPayloads;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

public final class ClientAnalyzer {
    private static final Map<BlockPos, AnalyzerPayloads.Data> DATA = new HashMap<>();
    private static AnalyzerPayloads.Outbound outbound;

    private ClientAnalyzer() {
    }

    public static void put(AnalyzerPayloads.Data d) {
        DATA.put(d.analyzer().immutable(), d);
        if (!d.connected() && outbound != null && outbound.analyzer().equals(d.analyzer())) {
            outbound = null;
        }
    }

    public static AnalyzerPayloads.Data get(BlockPos analyzer) {
        return DATA.get(analyzer);
    }

    public static void putOutbound(AnalyzerPayloads.Outbound stats) {
        outbound = stats;
    }

    public static AnalyzerPayloads.Outbound outbound(BlockPos analyzer, BlockPos core) {
        return outbound != null && outbound.analyzer().equals(analyzer) && outbound.core().equals(core) ? outbound : null;
    }

    public static void clear() {
        DATA.clear();
        outbound = null;
    }
}
