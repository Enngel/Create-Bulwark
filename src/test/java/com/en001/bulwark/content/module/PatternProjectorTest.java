package com.en001.bulwark.content.module;

import net.minecraft.world.ItemInteractionResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PatternProjectorTest {
    @Test
    void onlyAnEmptyHandFallsThroughToInspectionOrEjection() {
        assertEquals(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, PatternProjectorBlock.CardUse.fallback(true));
        assertEquals(ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION, PatternProjectorBlock.CardUse.fallback(false));
    }

    @Test
    void anEmptySlotIsDistinctFromABlankCardAndTheLastFieldLook() {
        assertEquals("create_bulwark.projector.no_card", PatternProjectorBlock.CardUse.label(true, "create_bulwark:glass_bubble"));
        assertEquals("item.create_bulwark.style_card.blank", PatternProjectorBlock.CardUse.label(false, ""));
        assertEquals("style.create_bulwark.glass_bubble", PatternProjectorBlock.CardUse.label(false, "create_bulwark:glass_bubble"));
        assertEquals("style.pack.custom", PatternProjectorBlock.CardUse.label(false, "pack:custom"));
    }
}
