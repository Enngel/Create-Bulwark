package com.en001.bulwark.compat.jade;

import com.en001.bulwark.content.module.BulwarkModuleBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class BulwarkJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(FieldJadeProvider.INSTANCE, com.en001.bulwark.content.generator.BulwarkGeneratorBlock.class);
        for (Class<? extends net.minecraft.world.level.block.Block> block : java.util.List.of(BulwarkModuleBlock.class,
                com.en001.bulwark.content.link.FieldLinkBlock.class, com.en001.bulwark.content.dynamo.FieldDynamoBlock.class,
                com.en001.bulwark.content.energy.FieldEnergyPortBlock.class, com.en001.bulwark.content.energy.EmergencyRackBlock.class,
                com.en001.bulwark.content.generator.GeneratorPartBlock.class)) {
            registration.registerBlockComponent(FieldJadeProvider.INSTANCE, block);
        }
    }
}
