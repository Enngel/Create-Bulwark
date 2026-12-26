package com.en001.bulwark.compat.teams;

import com.en001.bulwark.field.ImpactHooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class Allies {
    private static final long CACHE_TICKS = 100;
    private static final Map<Long, Boolean> CACHE = new HashMap<>();
    private static final Map<Long, Long> CACHE_UNTIL = new HashMap<>();
    private static boolean ftbFailed, opacFailed;
    private static Method ftbApi, ftbLoaded, ftbManager, ftbSameTeam;
    private static Method opacGet, opacParties, opacByMember, opacPartyId, opacIsAlly;

    private Allies() {
    }

    public static UUID playerOf(Entity e) {
        if (e instanceof Player p) {
            return p.getUUID();
        }
        if (e instanceof OwnableEntity o) {
            return o.getOwnerUUID();
        }
        return null;
    }

    public static boolean isAlly(ServerLevel level, UUID owner, Entity e) {
        return sameSide(level, owner, playerOf(e));
    }

    public static boolean sameSide(ServerLevel level, UUID owner, UUID who) {
        if (owner == null || who == null) {
            return false;
        }
        if (owner.equals(who)) {
            return true;
        }
        long key = owner.getMostSignificantBits() * 31 + owner.getLeastSignificantBits() * 17 + who.getMostSignificantBits() * 7
                + who.getLeastSignificantBits();
        long now = level.getGameTime();
        Long until = CACHE_UNTIL.get(key);
        if (until != null && until > now) {
            return CACHE.get(key);
        }
        boolean a = vanilla(level.getServer(), owner, who) || ftb(owner, who) || opac(level.getServer(), owner, who);
        if (CACHE.size() > 512) {
            CACHE.clear();
            CACHE_UNTIL.clear();
        }
        CACHE.put(key, a);
        CACHE_UNTIL.put(key, now + CACHE_TICKS);
        return a;
    }

    private static boolean vanilla(MinecraftServer server, UUID owner, UUID who) {
        Player o = server.getPlayerList().getPlayer(owner);
        Player w = server.getPlayerList().getPlayer(who);
        if (o == null || w == null) {
            return false;
        }
        PlayerTeam t = o.getTeam();
        return t != null && t == w.getTeam();
    }

    private static boolean ftb(UUID owner, UUID who) {
        if (ftbFailed) {
            return false;
        }
        try {
            if (ftbApi == null) {
                Class<?> api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                ftbApi = api.getMethod("api");
                Class<?> inner = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
                ftbLoaded = inner.getMethod("isManagerLoaded");
                ftbManager = inner.getMethod("getManager");
                ftbSameTeam = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
            }
            Object api = ftbApi.invoke(null);
            if (!(boolean) ftbLoaded.invoke(api)) {
                return false;
            }
            return (boolean) ftbSameTeam.invoke(ftbManager.invoke(api), owner, who);
        } catch (ClassNotFoundException e) {
            ftbFailed = true;
            return false;
        } catch (Throwable t) {
            ftbFailed = true;
            warn("FTB Teams", t);
            return false;
        }
    }

    private static boolean opac(MinecraftServer server, UUID owner, UUID who) {
        if (opacFailed) {
            return false;
        }
        try {
            if (opacGet == null) {
                Class<?> api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI");
                opacGet = api.getMethod("get", MinecraftServer.class);
                opacParties = api.getMethod("getPartyManager");
                opacByMember = Class.forName("xaero.pac.common.server.parties.party.api.IPartyManagerAPI").getMethod("getPartyByMember", UUID.class);
                Class<?> party = Class.forName("xaero.pac.common.parties.party.api.IPartyAPI");
                opacPartyId = party.getMethod("getId");
                opacIsAlly = party.getMethod("isAlly", UUID.class);
            }
            Object parties = opacParties.invoke(opacGet.invoke(null, server));
            Object po = opacByMember.invoke(parties, owner);
            Object pw = opacByMember.invoke(parties, who);
            if (po == null || pw == null) {
                return false;
            }
            UUID idO = (UUID) opacPartyId.invoke(po);
            UUID idW = (UUID) opacPartyId.invoke(pw);
            return idO.equals(idW) || (boolean) opacIsAlly.invoke(po, idW);
        } catch (ClassNotFoundException e) {
            opacFailed = true;
            return false;
        } catch (Throwable t) {
            opacFailed = true;
            warn("Open Parties and Claims", t);
            return false;
        }
    }

    private static void warn(String mod, Throwable t) {
        ImpactHooks.warnOnce("allies-" + mod, mod + " could not be read for passage allies; that mod's teams are ignored", t);
    }
}
