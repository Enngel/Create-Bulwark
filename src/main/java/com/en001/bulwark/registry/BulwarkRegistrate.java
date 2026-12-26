package com.en001.bulwark.registry;

import com.en001.bulwark.Bulwark;
import com.simibubi.create.foundation.data.CreateRegistrate;

public final class BulwarkRegistrate {
    public static final CreateRegistrate INSTANCE = CreateRegistrate.create(Bulwark.MOD_ID);

    private BulwarkRegistrate() {
    }
}
