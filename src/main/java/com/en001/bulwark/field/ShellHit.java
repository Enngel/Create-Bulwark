package com.en001.bulwark.field;

import net.minecraft.world.phys.Vec3;

public record ShellHit(Vec3 world, Vec3 normal, Vec3 local, Vec3 localNormal) {
}
