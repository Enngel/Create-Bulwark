package com.en001.bulwark.command;

import com.en001.bulwark.compat.SelfCheck;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.damage.ProfileManager;
import com.en001.bulwark.util.WorldPos;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;

public final class BulwarkCommands {
    private BulwarkCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("bulwark").requires(s -> s.hasPermission(2))
                .then(Commands.literal("list").executes(BulwarkCommands::list))
                .then(Commands.literal("inspect").executes(BulwarkCommands::inspect))
                .then(Commands.literal("selftest").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("[Bulwark] optional integrations: " + SelfCheck.verdict()
                            + " | damage types=" + ProfileManager.typeCount() + " profiles=" + ProfileManager.profileCount()), false);
                    return SelfCheck.allOk() ? 1 : 0;
                }))
                .then(Commands.literal("setintegrity")
                        .then(Commands.argument("percent", DoubleArgumentType.doubleArg(0, 100)).executes(c -> {
                            Target t = nearest(c);
                            if (t == null) return 0;
                            t.assembly.setIntegrityFraction(DoubleArgumentType.getDouble(c, "percent") / 100.0);
                            c.getSource().sendSuccess(() -> Component.literal("[Bulwark] " + t.assembly.summary()), false);
                            return 1;
                        })))
                .then(Commands.literal("settemperature")
                        .then(Commands.argument("celsius", DoubleArgumentType.doubleArg(-100, 1000)).executes(c -> {
                            Target t = nearest(c);
                            if (t == null) return 0;
                            t.assembly.setTemperature(DoubleArgumentType.getDouble(c, "celsius"));
                            return 1;
                        })))
                .then(Commands.literal("collapse").executes(c -> {
                    Target t = nearest(c);
                    if (t == null) return 0;
                    t.assembly.collapse(t.level, t.be, (BulwarkCoreHolder) t.be, "command");
                    return 1;
                }))
                .then(Commands.literal("metrics").executes(c -> {
                    var metrics = com.en001.bulwark.core.FieldMetrics.snapshot();
                    say(c, "[Bulwark] Session events " + metrics);
                    return metrics.size();
                }))
                .then(Commands.literal("measure").executes(BulwarkCommands::measure))
                .then(Commands.literal("offset")
                        .then(Commands.argument("x", IntegerArgumentType.integer(-10, 10))
                                .then(Commands.argument("y", IntegerArgumentType.integer(-10, 10))
                                        .then(Commands.argument("z", IntegerArgumentType.integer(-10, 10))
                                                .executes(c -> offset(c, IntegerArgumentType.getInteger(c, "x"),
                                                        IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z")))))))
                .then(Commands.literal("trust")
                        .then(Commands.literal("list").executes(c -> trust(c, 0, "")))
                        .then(Commands.literal("add").then(Commands.argument("player", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(c -> trust(c, 1, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "player")))))
                        .then(Commands.literal("remove").then(Commands.argument("player", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(c -> trust(c, 2, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "player"))))))
                .then(Commands.literal("owner").then(Commands.argument("player", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(c -> owner(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "player")))))
                .then(Commands.literal("sectors").executes(BulwarkCommands::sectors)
                        .then(Commands.literal("on").executes(c -> setSectors(c, true)))
                        .then(Commands.literal("off").executes(c -> setSectors(c, false))))
                .then(Commands.literal("power")
                        .executes(c -> power(c, -1))
                        .then(Commands.argument("percent", IntegerArgumentType.integer(50, 300))
                                .executes(c -> power(c, IntegerArgumentType.getInteger(c, "percent")))))
                .then(Commands.literal("energy").executes(BulwarkCommands::energy))
                .then(Commands.literal("multicore")
                        .then(Commands.literal("independent").executes(c -> multicore(c, CoreAssembly.MultiCore.INDEPENDENT)))
                        .then(Commands.literal("shared").executes(c -> multicore(c, CoreAssembly.MultiCore.SHARED))))
                .then(Commands.literal("setpulse").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(c -> {
                    Target t = nearest(c);
                    if (t == null) {
                        return 0;
                    }
                    t.assembly.setPulseFraction(IntegerArgumentType.getInteger(c, "percent") / 100.0);
                    c.getSource().sendSuccess(() -> Component.literal("[Bulwark] " + t.assembly.summary()), false);
                    return 1;
                })))
                .then(Commands.literal("brownout")
                        .executes(c -> brownout(c, null))
                        .then(Commands.literal("weaken").executes(c -> brownout(c, "weaken")))
                        .then(Commands.literal("shrink").executes(c -> brownout(c, "shrink")))
                        .then(Commands.literal("sectors").executes(c -> brownout(c, "sectors")))
                        .then(Commands.literal("hold").executes(c -> brownout(c, "hold")))
                        .then(Commands.literal("default").executes(c -> brownout(c, "default"))))
                .then(Commands.literal("priority")
                        .executes(c -> priority(c, null))
                        .then(Commands.literal("balanced").executes(c -> priority(c, "balanced")))
                        .then(Commands.literal("regeneration").executes(c -> priority(c, "regeneration")))
                        .then(Commands.literal("defense").executes(c -> priority(c, "defense"))))
                .then(Commands.literal("gate")
                        .then(Commands.literal("clear").executes(c -> gate(c, null, false)))
                        .then(Commands.argument("side", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(com.en001.bulwark.core.SectorModel.IDS, b))
                                .then(Commands.literal("open").executes(c -> gate(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "side"), true)))
                                .then(Commands.literal("close").executes(c -> gate(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "side"), false)))))
                .then(Commands.literal("size")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(50, 300))
                                .executes(c -> size(c, IntegerArgumentType.getInteger(c, "percent")))))
                .then(Commands.literal("docs").executes(BulwarkCommands::docs))
                .then(Commands.literal("preview")
                        .then(Commands.argument("style", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                .executes(c -> preview(c, net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "style"), 30))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 600))
                                        .executes(c -> preview(c, net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "style"),
                                                IntegerArgumentType.getInteger(c, "seconds"))))))
                .then(Commands.literal("shapes").executes(BulwarkCommands::shapes))
                .then(PassageCommand.build())
                .then(Commands.literal("shape")
                        .then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .suggests((c, b) -> {
                                    b.suggest("none");
                                    for (var def : com.en001.bulwark.shape.ShieldTypes.all()) {
                                        b.suggest(def.id().substring(def.id().indexOf(':') + 1));
                                    }
                                    return b.buildFuture();
                                })
                                .executes(c -> shape(c, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "type").trim())))));
    }

    private static int measure(CommandContext<CommandSourceStack> c) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        var shape = t.assembly.shape();
        var sub = com.en001.bulwark.shape.ShipMeasure.findSubLevel(t.level, t.be.getBlockPos());
        String type = shape.typeId().isEmpty() ? "default (" + (sub == null ? "dome" : "hull skin") + ")" : shape.typeId();
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + ": " + (sub == null ? "on the ground" : "on a Sable ship")
                + ", shape " + type);
        double area = t.assembly.shieldArea();
        if (area > 0) {
            double upkeep = Math.max(0, t.assembly.upkeep());
            say(c, String.format(Locale.ROOT, "  measured shell area %.0f blocks²; upkeep %.0f FE/t (%.0f FE/min)",
                    area, upkeep, upkeep * 1200.0));
        } else {
            say(c, "  shell area and FE rate have not been measured yet");
        }
        if (sub == null) {
            var spec = shape.spec();
            if (spec != null) {
                double[] b = spec.bounds();
                say(c, String.format(Locale.ROOT, "  %s, %.1f x %.1f x %.1f blocks, area %.0f", spec.kind().id(),
                        b[3] - b[0], b[4] - b[1], b[5] - b[2], spec.area()));
            }
            return 1;
        }
        com.en001.bulwark.shape.Measure m = com.en001.bulwark.shape.ShipMeasure.measure(t.level, sub, t.be.getBlockPos());
        say(c, String.format(Locale.ROOT, "  ship: %d blocks, %.0f x %.0f x %.0f (x/y/z)%s", m.count(), m.sizeX(), m.sizeY(), m.sizeZ(),
                m.truncated ? " (too big to list: measured as its plot box)" : ""));
        var spec = shape.spec();
        if (spec == null || spec.kind() == com.en001.bulwark.shape.ShapeKind.HULL) {
            say(c, "  the hull skin wraps the ship's hull (re-measured when the ship changes); parts one block wide stick out");
            if (shape.coverage() >= 0) {
                say(c, String.format(Locale.ROOT, "  wrapped: %.1f %% of the blocks", shape.coverage() * 100.0));
            }
            return 1;
        }
        var fitted = shape.fitted() != null ? shape.fitted() : spec;
        double cov = m.coverage(fitted);
        say(c, String.format(Locale.ROOT, "  %s covers %.2f %% of the ship's blocks (all 8 corners inside)%s", spec.kind().id(), cov * 100.0,
                spec.kind().closed() ? "" : " - this type protects one side on purpose"));
        int[][] out = m.uncovered(fitted, 5);
        for (int[] p : out) {
            say(c, "    outside: " + (p[0] + t.be.getBlockPos().getX()) + " " + (p[1] + t.be.getBlockPos().getY()) + " "
                    + (p[2] + t.be.getBlockPos().getZ()));
        }
        shape.invalidate();
        return cov >= 0.9999 ? 1 : 0;
    }

    private static int power(CommandContext<CommandSourceStack> c, int percent) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (percent > 0) {
            t.assembly.setPower(percent / 100.0);
            t.be.setChanged();
        }
        say(c, String.format(Locale.ROOT, "[Bulwark] Field at %s: power x%.2f%s, upkeep %.0f FE/t (%s), paid %.0f%%",
                t.be.getBlockPos().toShortString(), t.assembly.power(),
                Math.abs(t.assembly.power() - t.assembly.powerSetting()) > 1e-9 ? " (set by a Field Link)" : "",
                t.assembly.upkeep(), t.assembly.energyRule() ? "requireFe on" : "requireFe off", t.assembly.energyActualPaid() * 100));
        return 1;
    }

    private static int multicore(CommandContext<CommandSourceStack> c, CoreAssembly.MultiCore mode) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        t.assembly.setMultiCore(mode);
        t.be.setChanged();
        say(c, String.format(Locale.ROOT, "[Bulwark] Field at %s: multi-core %s", t.be.getBlockPos().toShortString(), mode.id()));
        return 1;
    }

    private static int energy(CommandContext<CommandSourceStack> c) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        CoreAssembly a = t.assembly;
        double secs = a.reserveSeconds();
        say(c, String.format(Locale.ROOT, "[Bulwark] Field at %s energy: draw %.0f FE/t (hold %.0f + burn %.0f), needs %.0f FE/t unrestricted, "
                        + "intake %.0f FE/t, balance %+.0f FE/t, store %.0f/%.0f FE, reserve %s",
                t.be.getBlockPos().toShortString(), a.drawPerTick(), a.upkeep(), a.burnAverage(), a.fullDrawPerTick(), a.intakeAvg(),
                a.intakeAvg() - a.drawPerTick(), a.feStored(), a.feCapacity(),
                Double.isInfinite(secs) ? "covered" : String.format(Locale.ROOT, "%.0f s", secs)));
        say(c, String.format(Locale.ROOT, "[Bulwark]   brownout %s%s%s, running power x%.2f of x%.2f, size x%.3f, dropped sides %d; Pulse priority %s",
                a.brownout().id(), a.brownoutSet() ? "" : " (server default)", a.governing() ? " (holding the field back)" : "",
                a.runningPower(), a.power(), a.brownoutSize(), Integer.bitCount(a.brownoutGateMask()), a.pulsePriority().id()));
        return 1;
    }

    private static int brownout(CommandContext<CommandSourceStack> c, String id) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (id != null) {
            t.assembly.setBrownout("default".equals(id) ? null : com.en001.bulwark.core.EnergyBudget.Brownout.parse(id, null));
            t.be.setChanged();
        }
        say(c, String.format(Locale.ROOT, "[Bulwark] Field at %s: brownout %s%s", t.be.getBlockPos().toShortString(),
                t.assembly.brownout().id(), t.assembly.brownoutSet() ? "" : " (server default)"));
        return 1;
    }

    private static int priority(CommandContext<CommandSourceStack> c, String id) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (id != null) {
            t.assembly.setPulsePriority(com.en001.bulwark.core.EnergyBudget.PulsePriority.parse(id, null));
            t.be.setChanged();
        }
        say(c, String.format(Locale.ROOT, "[Bulwark] Field at %s: Pulse priority %s", t.be.getBlockPos().toShortString(),
                t.assembly.pulsePriority().id()));
        return 1;
    }

    private static int gate(CommandContext<CommandSourceStack> c, String side, boolean open) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (side == null) {
            t.assembly.clearGates();
            say(c, "[Bulwark] All sides of " + t.be.getBlockPos().toShortString() + " closed again");
            return 1;
        }
        int i = java.util.Arrays.asList(com.en001.bulwark.core.SectorModel.IDS).indexOf(side.toLowerCase(Locale.ROOT));
        if (i < 0) {
            c.getSource().sendFailure(Component.literal("[Bulwark] Unknown side '" + side + "': "
                    + String.join(", ", com.en001.bulwark.core.SectorModel.IDS)));
            return 0;
        }
        t.assembly.setGate(i, open);
        say(c, "[Bulwark] Side " + side + " of " + t.be.getBlockPos().toShortString() + (open
                ? " is open: everything passes there and it costs no integrity" : " is closed again"));
        return 1;
    }

    private static int offset(CommandContext<CommandSourceStack> c, int x, int y, int z) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        t.assembly.writeOffset(x, y, z);
        t.be.setChanged();
        String lock = t.assembly.shape().offsetLock();
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + ": offset " + x + " " + y + " " + z
                + (lock == null ? "" : " (saved; not applied: the shield wraps a " + lock + ")"));
        return 1;
    }

    private static int trust(CommandContext<CommandSourceStack> c, int action, String name) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (action != 0) {
            String err = com.en001.bulwark.network.FieldTrustPayloads.change(t.level.getServer(), t.be, null, action == 1, name);
            if (err != null) {
                c.getSource().sendFailure(Component.translatable(err, name));
                return 0;
            }
        }
        var l = com.en001.bulwark.network.FieldTrustPayloads.list(t.level.getServer(), t.be);
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + ": owner " + (l.owner().isEmpty() ? "none" : l.owner())
                + ", trusted " + (l.trusted().isEmpty() ? "nobody" : String.join(", ", l.trusted())));
        return 1;
    }

    private static int owner(CommandContext<CommandSourceStack> c, String name) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        net.minecraft.server.level.ServerPlayer online = t.level.getServer().getPlayerList().getPlayerByName(name);
        java.util.UUID who = online != null ? online.getUUID() : t.level.getServer().getProfileCache() == null ? null
                : t.level.getServer().getProfileCache().get(name).map(com.mojang.authlib.GameProfile::getId).orElse(null);
        if (who == null) {
            c.getSource().sendFailure(Component.translatable("create_bulwark.trust.unknown_player", name));
            return 0;
        }
        com.en001.bulwark.core.PassageStore.setOwner(t.be, who);
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + " now belongs to " + name);
        return 1;
    }

    private static int setSectors(CommandContext<CommandSourceStack> c, boolean on) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        t.assembly.setSectorMode(on);
        t.be.setChanged();
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + ": sector mode " + (on ? "on" : "off"));
        return 1;
    }

    private static int sectors(CommandContext<CommandSourceStack> c) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        if (!t.assembly.sectorMode()) {
            say(c, "[Bulwark] Sector mode is off for this field (/bulwark sectors on, or the Architect's Table)");
            return 1;
        }
        com.en001.bulwark.core.SectorModel s = t.assembly.sectors();
        StringBuilder b = new StringBuilder("[Bulwark] Sectors of " + t.be.getBlockPos().toShortString() + ":");
        for (int i = 0; i < com.en001.bulwark.core.SectorModel.COUNT; i++) {
            b.append("\n  ").append(com.en001.bulwark.core.SectorModel.IDS[i])
                    .append(String.format(Locale.ROOT, " [%.0f%%]: ", s.weight(i) * 100))
                    .append(s.down(i) ? "OPEN" : String.format(Locale.ROOT, "%.0f / %.0f (%.0f%%)", s.pool(i), s.capacity(i), s.fill(i) * 100));
            if (i == s.boosted()) {
                b.append("  <- boosted");
            }
            if (i == t.assembly.focusSector()) {
                b.append("  <- regen focus (threat)");
            }
            if ((t.assembly.gateMask() & (1 << i)) != 0) {
                b.append("  [gate open]");
            }
        }
        say(c, b.toString());
        return 1;
    }

    private static int size(CommandContext<CommandSourceStack> c, int percent) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        t.assembly.writeShapeSize(percent / 100.0);
        t.be.setChanged();
        t.assembly.forceRescan();
        say(c, "[Bulwark] Field at " + t.be.getBlockPos().toShortString() + ": size " + percent + "% (upkeep follows the area)");
        return 1;
    }

    private static int preview(CommandContext<CommandSourceStack> c, net.minecraft.resources.ResourceLocation style, int seconds) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        t.assembly.preview(style.toString(), t.level.getGameTime() + seconds * 20L);
        say(c, "[Bulwark] Previewing " + style + " on " + t.be.getBlockPos().toShortString() + " for " + seconds + " s (nothing is saved)");
        return 1;
    }

    private static int docs(CommandContext<CommandSourceStack> c) {
        java.nio.file.Path dir = net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("create_bulwark").resolve("docs");
        try {
            java.nio.file.Files.createDirectories(dir);
            try (var in = BulwarkCommands.class.getResourceAsStream("/assets/create_bulwark/docs/DATA_FORMATS.md")) {
                if (in != null) {
                    java.nio.file.Files.copy(in, dir.resolve("DATA_FORMATS.md"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
            StringBuilder s = new StringBuilder("# Shield types loaded on this server\n\n| id | ground | ship | protects | integrity | regen | upkeep | heat | spool | resist | weak spot | special |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n");
            for (var d : com.en001.bulwark.shape.ShieldTypes.everything()) {
                StringBuilder special = new StringBuilder();
                if (!d.enabled()) special.append("DISABLED, works as ").append(d.fallback()).append(' ');
                if (d.porous()) special.append("porous <= ").append(d.porousMaxDamage()).append(' ');
                if (!d.perks().isEmpty()) special.append("compatible perks: ")
                        .append(d.perks().stream().map(p -> p.id()).toList()).append(' ');
                if (d.layered()) special.append("layers ").append(d.spill()).append(' ');
                if (d.maxRadius() > 0) special.append("radius <= ").append(d.maxRadius());
                s.append(String.format(Locale.ROOT, "| %s | %s | %s | %s | %.2f | %.2f | %.2f | %.2f | %.2f | %s | %s | %s |%n", d.id(),
                        d.ground() == null ? "-" : d.ground().id(), d.ship() == null ? "-" : d.ship().id(), d.coverage(), d.integrity(),
                        d.regen(), d.sustain(), d.heat(), d.spool(), d.resist(), d.weakZone() == null ? "-" : d.weakZone() + " x" + d.weakMul(), special));
            }
            java.nio.file.Files.writeString(dir.resolve("shield_types.md"), s.toString());
            StringBuilder dt = new StringBuilder("# Damage types loaded on this server\n\n| id | integrity x | coil heat per 10 | regen delay (ticks) |\n|---|---|---|---|\n");
            for (var e : new java.util.TreeMap<>(ProfileManager.types()).values()) {
                dt.append(String.format(Locale.ROOT, "| %s | %.2f | %.2f | %d |%n", e.id(), e.integrity(), e.heatPer10(), e.regenDelayTicks()));
            }
            java.nio.file.Files.writeString(dir.resolve("damage_types.md"), dt.toString());
        } catch (java.io.IOException e) {
            c.getSource().sendFailure(Component.literal("[Bulwark] Could not write " + dir + ": " + e.getMessage()));
            return 0;
        }
        say(c, "[Bulwark] Wrote the data formats and the loaded types to " + dir.toAbsolutePath());
        return 1;
    }

    private static int shapes(CommandContext<CommandSourceStack> c) {
        var all = com.en001.bulwark.shape.ShieldTypes.all();
        for (var def : all) {
            say(c, String.format(Locale.ROOT, "%s: ground %s, ship %s, cover %s, integrity x%.2f regen x%.2f sustain x%.2f heat x%.2f",
                    def.id(), def.ground() == null ? "none" : def.ground().id(), def.ship() == null ? "none" : def.ship().id(), def.coverage(), def.integrity(), def.regen(), def.sustain(), def.heat()));
        }
        say(c, "[Bulwark] " + all.size() + " shield type(s)");
        return all.size();
    }

    private static int shape(CommandContext<CommandSourceStack> c, String type) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        String id = "none".equals(type) ? "" : (type.contains(":") ? type : "create_bulwark:" + type);
        if (!id.isEmpty() && com.en001.bulwark.shape.ShieldTypes.get(id) == null) {
            c.getSource().sendFailure(Component.literal("[Bulwark] Unknown shield type " + id + " (see /bulwark shapes)"));
            return 0;
        }
        if (com.en001.bulwark.shape.ShieldTypes.disabled(id)) {
            c.getSource().sendFailure(Component.literal("[Bulwark] " + id + " is disabled for now (only Dome, Bubble and Hull Skin)"));
            return 0;
        }
        var lens = com.en001.bulwark.core.AssemblyScanner.scan(t.level, t.be.getBlockPos(), t.level.getGameTime(), 128, 24).lens();
        if (lens == null || !(t.level.getBlockEntity(lens) instanceof com.en001.bulwark.content.shape.ShapeSource be)) {
            c.getSource().sendFailure(Component.literal("[Bulwark] This field has no Shape Lens: connect one to the Field Bus first"));
            return 0;
        }
        be.setShapeType(id);
        t.assembly.forceRescan();
        say(c, "[Bulwark] Shape Lens set to " + (id.isEmpty() ? "none (default shape)" : id));
        return 1;
    }

    private static void say(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s), false);
    }

    private record Target(ServerLevel level, BlockEntity be, CoreAssembly assembly, Vec3 worldPos) {
    }

    private static Target nearest(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        ServerLevel level = s.getLevel();
        Vec3 from = s.getPosition();
        Target best = null;
        double bestD = 64 * 64;
        for (BlockEntity be : CoreRegistry.in(level)) {
            Vec3 wp = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()));
            double dist = wp.distanceToSqr(from);
            if (dist < bestD) {
                bestD = dist;
                best = new Target(level, be, ((BulwarkCoreHolder) be).bulwark$assembly(), wp);
            }
        }
        if (best == null) {
            s.sendFailure(Component.literal("[Bulwark] No shield generator within 64 blocks"));
        }
        return best;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        int n = 0;
        for (BlockEntity be : CoreRegistry.in(level)) {
            CoreAssembly a = ((BulwarkCoreHolder) be).bulwark$assembly();
            Vec3 wp = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos()));
            String line = String.format(Locale.ROOT, "%s @ %.0f %.0f %.0f: %s %.0f/%.0f", be.getBlockPos().toShortString(),
                    wp.x, wp.y, wp.z, a.state(), a.integrity(), a.maxIntegrity());
            c.getSource().sendSuccess(() -> Component.literal(line), false);
            n++;
        }
        int total = n;
        c.getSource().sendSuccess(() -> Component.literal("[Bulwark] " + total + " core(s) in this dimension"), false);
        return n;
    }

    private static int inspect(CommandContext<CommandSourceStack> c) {
        Target t = nearest(c);
        if (t == null) {
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("[Bulwark] " + t.be.getBlockPos().toShortString() + " " + t.assembly.summary()), false);
        int shown = 0;
        for (CoreAssembly.LogEntry e : t.assembly.log()) {
            if (shown++ >= 16) {
                break;
            }
            String line = String.format(Locale.ROOT, "  t=%d %s %.1f%s%s%s", e.tick(), e.type(), e.damage(), e.leaked() ? " LEAKED" : "",
                    e.sector() >= 0 ? " sector=" + com.en001.bulwark.core.SectorModel.IDS[e.sector()] : "",
                    e.source().isEmpty() ? "" : " from=" + e.source());
            c.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }
}
