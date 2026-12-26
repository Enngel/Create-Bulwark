package com.en001.bulwark.command;

import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.io.ComputerAccess;
import com.en001.bulwark.core.io.ComputerRequests;
import com.en001.bulwark.registry.GeneratorRegistry;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class AccessCommands {
    private AccessCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bulwark_access")
                .then(Commands.literal("allow").then(Commands.argument("request", IntegerArgumentType.integer(1)).executes(c -> answer(c, true))))
                .then(Commands.literal("refuse").then(Commands.argument("request", IntegerArgumentType.integer(1)).executes(c -> answer(c, false))))
                .then(Commands.literal("computers").executes(AccessCommands::list))
                .then(Commands.literal("revoke")
                        .then(Commands.literal("all").executes(c -> revoke(c, -1)))
                        .then(Commands.argument("computer", IntegerArgumentType.integer(0))
                                .executes(c -> revoke(c, IntegerArgumentType.getInteger(c, "computer"))))));
    }

    private static int answer(CommandContext<CommandSourceStack> c, boolean allow) throws CommandSyntaxException {
        String key = ComputerRequests.answer(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "request"), allow);
        c.getSource().sendSuccess(() -> Component.translatable(key), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        BlockEntity core = field(c.getSource());
        if (core == null) {
            return 0;
        }
        var approved = ComputerAccess.approved(core);
        c.getSource().sendSuccess(() -> approved.isEmpty() ? Component.translatable("create_bulwark.computer.none")
                : Component.translatable("create_bulwark.computer.list", approved.toString().replaceAll("[\\[\\]]", "")), false);
        return approved.size();
    }

    private static int revoke(CommandContext<CommandSourceStack> c, int computer) throws CommandSyntaxException {
        BlockEntity core = field(c.getSource());
        if (core == null) {
            return 0;
        }
        boolean had = computer < 0 ? !ComputerAccess.approved(core).isEmpty() : ComputerAccess.revoke(core, computer);
        if (computer < 0) {
            ComputerAccess.clear(core);
        }
        c.getSource().sendSuccess(() -> Component.translatable(had ? "create_bulwark.computer.revoked" : "create_bulwark.computer.none"), false);
        return had ? 1 : 0;
    }

    private static BlockEntity field(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        HitResult hit = player.pick(8, 1, false);
        BlockPos pos = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
        BlockEntity be = FieldAccessService.loaded(level, pos);
        BlockEntity core = be instanceof BulwarkModule m ? FieldAccessService.loaded(level, m.bulwark$core())
                : be instanceof BulwarkCoreHolder || pos == null ? be : GeneratorRegistry.mainEntity(level, pos);
        if (core == null) {
            source.sendFailure(Component.translatable("create_bulwark.computer.look"));
            return null;
        }
        if (!FieldAccessService.check(core, player).allowed()) {
            source.sendFailure(Component.translatable("create_bulwark.access.denied"));
            return null;
        }
        return core;
    }
}
