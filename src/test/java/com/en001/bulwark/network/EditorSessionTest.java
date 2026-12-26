package com.en001.bulwark.network;

import com.en001.bulwark.client.ClientAnalyzer;
import com.en001.bulwark.client.ClientFieldInfo;
import com.en001.bulwark.client.screen.ClientScreens;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EditorSessionTest {
    @Test
    void onlySelectedEditsCanClaimAField() {
        for (byte sectors : new byte[]{-1, 0, 1, 2, 3}) {
            for (int fields = 0; fields < 8; fields++) {
                var edit = new ArchitectApplyPayload(BlockPos.ZERO, (fields & 1) != 0, "", 0, 1, 1, 1,
                        (fields & 2) != 0, "", 1, 0, (byte) 0, sectors,
                        (fields & 4) != 0, (byte) 0, (byte) 0, (byte) 0);
                assertEquals(fields != 0 || sectors == ArchitectApplyPayload.SECTORS_ON
                        || sectors == ArchitectApplyPayload.SECTORS_OFF, edit.hasEdits());
            }
        }
    }

    @Test
    void changingLevelDropsOldControllerRepliesAtIdenticalCoordinates() {
        BlockPos core = new BlockPos(4, 17, -2);
        BlockPos analyzer = core.above();
        ClientAnalyzer.put(AnalyzerPayloads.Data.notConnected(analyzer));
        ClientAnalyzer.putOutbound(new AnalyzerPayloads.Outbound(analyzer, core, 12, 3, 5.2));
        ClientFieldInfo.put(new FieldInfoPayloads.Info(core, (byte) 3, (byte) 0, List.of()));
        FieldTrustPayloads.CLIENT.put(core, new FieldTrustPayloads.TrustList(core, "One", List.of("Two")));
        assertNotNull(ClientAnalyzer.get(analyzer));
        assertNotNull(ClientAnalyzer.outbound(analyzer, core));
        assertNotNull(ClientFieldInfo.get(core));
        assertNotNull(FieldTrustPayloads.CLIENT.get(core));
        ClientScreens.clear();
        ClientScreens.clear();
        assertNull(ClientAnalyzer.get(analyzer));
        assertNull(ClientAnalyzer.outbound(analyzer, core));
        assertNull(ClientFieldInfo.get(core));
        assertNull(FieldTrustPayloads.CLIENT.get(core));
    }

    @Test
    void offlinePlayersWithoutCachedNamesHaveDistinctRevocableIdentifiers() {
        String a = FieldTrustPayloads.trustedName(null, UUID.fromString("12345678-0001-4f69-81a2-011512345678"));
        String b = FieldTrustPayloads.trustedName(null, UUID.fromString("12345678-0002-4f69-81a2-011512345678"));
        assertTrue(a.length() <= 16);
        assertTrue(a.startsWith("#"));
        assertNotEquals(a, b);
    }

    @Test
    void theAccessListTellsComputersFromPlayers() {
        assertEquals(12, FieldTrustPayloads.computerOf("@12"));
        assertEquals(-1, FieldTrustPayloads.computerOf("Player12"));
        assertEquals(-1, FieldTrustPayloads.computerOf("@"));
        assertEquals(-1, FieldTrustPayloads.computerOf("@-7"));
        assertEquals(-1, FieldTrustPayloads.computerOf("@99999999999"));
    }
}
