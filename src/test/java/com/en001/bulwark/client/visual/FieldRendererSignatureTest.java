package com.en001.bulwark.client.visual;

import com.en001.bulwark.visual.VisualDefs;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldRendererSignatureTest {
    @Test
    void bulwarkSignatureIsIndependentOfResourcePackStyles() {
        VisualDefs.LayerDef layer = FieldRenderer.bulwarkSignature();
        assertEquals("circuit", layer.type());
        assertEquals("bulwark_signature", layer.id());
        assertTrue(layer.additive());
        assertEquals(0x58D6FF, layer.color().fixed());
    }
}
