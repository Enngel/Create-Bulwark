package com.en001.bulwark.visual;

import com.en001.bulwark.client.visual.TexturePixels;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayerTypeTest {
    @Test
    void acceptedTypesHaveTextureAndRendererMetadata() {
        Set<String> ids = Arrays.stream(LayerType.values()).map(LayerType::id).collect(Collectors.toSet());

        assertEquals(ids, VisualDefs.LAYER_TYPES);
        for (LayerType type : LayerType.values()) {
            assertNotNull(LayerType.byId(type.id()));
            assertTrue(TexturePixels.supportsFamily(type.textureFamily()), type.id());
            assertNotNull(type.vertexEffect());
            assertTrue(type.defaultBlend().equals("alpha") || type.defaultBlend().equals("additive"), type.id());
        }
    }
}
