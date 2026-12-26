package com.en001.bulwark.command;

import com.en001.bulwark.field.PassageHooks;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageRules.Category;
import com.en001.bulwark.core.PassageRules.Gate;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.util.WorldPos;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

public final class PassageCommand {
    private PassageCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("passage")
                .executes(PassageCommand::show)
                .then(Commands.literal("reset").executes(c -> edit(c, null, "reset")))
                .then(Commands.literal("gate")
                        .then(Commands.argument("category", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    for (Category cat : Category.values()) {
                                        b.suggest(cat.id());
                                    }
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("gate", StringArgumentType.word())
                                        .suggests((c, b) -> {
                                            for (Gate g : Gate.values()) {
                                                b.suggest(g.id());
                                            }
                                            return b.buildFuture();
                                        })
                                        .executes(PassageCommand::gate))))
                .then(Commands.literal("speed")
                        .then(Commands.argument("which", StringArgumentType.word())
                                .suggests((c, b) -> {
                                    b.suggest("walk");
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0, PassageRules.MAX_SPEED))
                                        .executes(PassageCommand::speed))));
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        BlockEntity core = nearest(c);
        if (core == null) {
            return 0;
        }
        PassageRules own = PassageStore.get(core);
        PassageRules r = own != null ? own : PassageStore.baseRules();
        StringBuilder sb = new StringBuilder("[Bulwark] Passage at ").append(core.getBlockPos().toShortString())
                .append(own == null ? " (default rules)" : " (own rules)");
        if (!PassageHooks.ready()) {
            sb.append(" — passage is OFF (config or self-check)");
        }
        say(c, sb.toString());
        for (Category cat : Category.values()) {
            say(c, "  " + cat.id() + ": " + r.gate(cat).id());
        }
        say(c, String.format(Locale.ROOT, "  walk-through %.3f blocks/tick (players and mobs only)", r.walkSpeed()));
        return 1;
    }

    private static int gate(CommandContext<CommandSourceStack> c) {
        Category cat = Category.byId(StringArgumentType.getString(c, "category").toLowerCase(Locale.ROOT));
        Gate g = Gate.byId(StringArgumentType.getString(c, "gate").toLowerCase(Locale.ROOT));
        if (cat == null || g == null) {
            c.getSource().sendFailure(Component.literal("[Bulwark] Unknown category or gate (use tab to see them)"));
            return 0;
        }
        return edit(c, r -> r.setGate(cat, g), cat.id() + " = " + g.id());
    }

    private static int speed(CommandContext<CommandSourceStack> c) {
        String which = StringArgumentType.getString(c, "which").toLowerCase(Locale.ROOT);
        double v = DoubleArgumentType.getDouble(c, "value");
        return switch (which) {
            case "walk" -> edit(c, r -> r.setWalkSpeed(v), "walk-through = " + v);
            default -> {
                c.getSource().sendFailure(Component.literal("[Bulwark] Use walk: shots have no speed threshold"));
                yield 0;
            }
        };
    }

    private static int edit(CommandContext<CommandSourceStack> c, java.util.function.Consumer<PassageRules> change, String what) {
        BlockEntity core = nearest(c);
        if (core == null) {
            return 0;
        }
        PassageRules r = null;
        if (change != null) {
            PassageRules own = PassageStore.get(core);
            r = own != null ? own.copy() : PassageStore.baseRules();
            change.accept(r);
        }
        PassageStore.set(core, r);
        say(c, "[Bulwark] Passage at " + core.getBlockPos().toShortString() + ": " + what);
        return 1;
    }

    private static BlockEntity nearest(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        ServerLevel level = s.getLevel();
        Vec3 from = s.getPosition();
        BlockEntity best = null;
        double bestD = 64 * 64;
        for (BlockEntity be : CoreRegistry.in(level)) {
            double d = WorldPos.of(level, Vec3.atCenterOf(be.getBlockPos())).distanceToSqr(from);
            if (d < bestD && be instanceof BulwarkCoreHolder) {
                bestD = d;
                best = be;
            }
        }
        if (best == null) {
            s.sendFailure(Component.literal("[Bulwark] No shield generator within 64 blocks"));
        }
        return best;
    }

    private static void say(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s), false);
    }
}
