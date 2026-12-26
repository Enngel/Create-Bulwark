package com.en001.bulwark.core.io;

import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class ComputerRequests {
    static final int GAP = 200;
    static final int QUIET = 12000;
    static final int LIFE = 6000;
    private static final int MAX = 256;

    public enum Answer {ASKED, WAITING, REFUSED, NOBODY_HERE, BUSY}

    public record Request(int number, ResourceKey<Level> dimension, BlockPos core, int computer, long asked, boolean refused) {
    }

    private record Field(ResourceKey<Level> dimension, BlockPos core) {
    }

    private static final Map<Integer, Request> REQUESTS = new HashMap<>();
    private static final Map<Field, Long> LAST = new HashMap<>();
    private static int next = 1;

    private ComputerRequests() {
    }

    static Answer judge(Request before, Long fieldAsked, long now) {
        if (before != null && before.refused() && now - before.asked() < QUIET) {
            return Answer.REFUSED;
        }
        if (before != null && !before.refused() && now - before.asked() < LIFE) {
            return Answer.WAITING;
        }
        return fieldAsked != null && now - fieldAsked < GAP ? Answer.BUSY : Answer.ASKED;
    }

    public static Answer ask(ServerLevel level, BlockEntity core, BlockPos at, int computer) {
        long now = level.getGameTime();
        Request before = null;
        for (Iterator<Request> it = REQUESTS.values().iterator(); it.hasNext(); ) {
            Request r = it.next();
            if (r.dimension().equals(level.dimension()) && r.core().equals(core.getBlockPos()) && r.computer() == computer) {
                before = r;
            } else if (now - r.asked() > QUIET || now < r.asked()) {
                it.remove();
            }
        }
        Field field = new Field(level.dimension(), core.getBlockPos().immutable());
        Answer answer = judge(before, LAST.get(field), now);
        if (answer != Answer.ASKED || REQUESTS.size() >= MAX) {
            return answer == Answer.ASKED ? Answer.BUSY : answer;
        }
        int number = next++;
        boolean told = false;
        UUID owner = PassageStore.owner(core);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.getUUID().equals(owner) || PassageStore.trusted(core).contains(p.getUUID())) {
                p.sendSystemMessage(message(number, computer, at));
                told = true;
            }
        }
        if (!told) {
            return Answer.NOBODY_HERE;
        }
        LAST.put(field, now);
        if (before != null) {
            REQUESTS.remove(before.number());
        }
        REQUESTS.put(number, new Request(number, level.dimension(), field.core(), computer, now, false));
        return Answer.ASKED;
    }

    private static Component message(int number, int computer, BlockPos at) {
        MutableComponent yes = button("create_bulwark.computer.allow", ChatFormatting.GREEN, "/bulwark_access allow " + number);
        MutableComponent no = button("create_bulwark.computer.refuse", ChatFormatting.RED, "/bulwark_access refuse " + number);
        return Component.translatable("create_bulwark.computer.asks", computer, at.toShortString()).append(" ").append(yes).append(" ").append(no);
    }

    private static MutableComponent button(String key, ChatFormatting color, String command) {
        return Component.literal("[").append(Component.translatable(key)).append("]")
                .withStyle(s -> s.withColor(color).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    public static String answer(ServerPlayer player, int number, boolean allow) {
        Request r = REQUESTS.get(number);
        ServerLevel level = player.serverLevel();
        if (r == null || r.refused() || level.getGameTime() - r.asked() > LIFE) {
            return "create_bulwark.computer.gone";
        }
        BlockEntity core = level.dimension().equals(r.dimension()) ? FieldAccessService.loaded(level, r.core()) : null;
        if (core == null) {
            return "create_bulwark.computer.far";
        }
        if (!FieldAccessService.check(core, player).allowed()) {
            return "create_bulwark.access.denied";
        }
        if (!allow) {
            REQUESTS.put(number, new Request(number, r.dimension(), r.core(), r.computer(), level.getGameTime(), true));
            return "create_bulwark.computer.refused";
        }
        if (!ComputerAccess.approve(core, r.computer())) {
            return "create_bulwark.computer.full";
        }
        REQUESTS.remove(number);
        return "create_bulwark.computer.allowed";
    }

    public static void clear() {
        REQUESTS.clear();
        LAST.clear();
    }
}
