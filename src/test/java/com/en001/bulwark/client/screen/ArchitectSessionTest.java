package com.en001.bulwark.client.screen;

import com.en001.bulwark.network.ArchitectApplyPayload;
import com.en001.bulwark.network.FieldInfoPayloads;
import com.en001.bulwark.network.FieldTrustPayloads;
import com.en001.bulwark.network.PassagePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ArchitectSessionTest {
    private final BlockPos table = new BlockPos(-21, 70, 4);
    private final BlockPos core = table.east();
    private final AtomicReference<BlockPos> current = new AtomicReference<>(core);
    private final List<CustomPacketPayload> sent = new ArrayList<>();
    private final ArchitectSession session = new ArchitectSession(table, core, current::get, sent::add);

    private ArchitectApplyPayload edit(boolean look, boolean shape) {
        return new ArchitectApplyPayload(table, look, "", -1, 1, 1, 1, shape, "", 1, 1, (byte) 0);
    }

    @Test
    void applyingPassageAloneDoesNotWriteStaleLookOrShape() {
        assertFalse(session.apply(this::edit));
        var rules = new PassagePayloads.Apply(table, "");
        assertTrue(session.send(rules));
        assertEquals(List.of(rules), sent);
    }

    @Test
    void eachApplyOnlyWritesTheSectionsChangedSinceThePreviousSend() {
        session.dirtyLook = true;
        assertTrue(session.apply(this::edit));
        assertFalse(session.apply(this::edit));
        session.dirtyShape = true;
        assertTrue(session.apply(this::edit));
        session.dirtyLook = session.dirtyShape = true;
        assertTrue(session.apply(this::edit));
        assertFalse(session.apply(this::edit));
        assertEquals(List.of(edit(true, false), edit(false, true), edit(true, true)), sent);
    }

    @Test
    void relinkBetweenTicksStopsLiveEditsAndImmediateActionsOnEveryTab() {
        session.dirtyShape = true;
        assertTrue(session.connected());
        current.set(table.west());
        assertFalse(session.apply(this::edit));
        assertFalse(session.send(new FieldInfoPayloads.SetGates(table, (byte) 1)));
        assertFalse(session.send(new PassagePayloads.Filter(table, true)));
        assertFalse(session.send(new PassagePayloads.Apply(table, "")));
        assertFalse(session.send(new FieldTrustPayloads.Request(table, FieldTrustPayloads.ADD, "Guest")));
        assertFalse(session.connected());
        assertTrue(sent.isEmpty());
    }

    @Test
    void missingTableStopsRequestsAndCannotConsumeAnEdit() {
        session.dirtyLook = true;
        current.set(null);
        assertFalse(session.connected());
        assertFalse(session.send(new FieldTrustPayloads.Request(table, FieldTrustPayloads.LIST, "")));
        assertFalse(session.apply(this::edit));
        assertTrue(session.dirtyLook);
        assertTrue(sent.isEmpty());
    }
}
