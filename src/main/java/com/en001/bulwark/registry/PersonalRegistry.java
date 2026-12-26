package com.en001.bulwark.registry;

import com.en001.bulwark.content.personal.PersonalEvents;
import com.en001.bulwark.content.personal.PersonalFieldUnitItem;
import com.en001.bulwark.content.personal.UnitState;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class PersonalRegistry {
    public static final ItemEntry<PersonalFieldUnitItem> UNIT = BulwarkRegistry.REGISTRATE
            .item("personal_field_unit", PersonalFieldUnitItem::new)
            .properties(p -> p.stacksTo(1).rarity(Rarity.UNCOMMON))
            .register();
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UnitState>> STATE =
            BulwarkRegistry.COMPONENTS.registerComponentType("personal_unit", b -> b.persistent(UnitState.CODEC)
                    .networkSynchronized(UnitState.STREAM_CODEC));

    private PersonalRegistry() {
    }

    public static void init() {
    }

    public static void register() {
        PersonalEvents.register(NeoForge.EVENT_BUS);
    }
}
