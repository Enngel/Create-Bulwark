package com.en001.bwprobe;

import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.network.ArchitectApplyPayload;
import com.en001.bulwark.network.CoreStatusRequestPayload;
import com.en001.bulwark.network.FieldInfoPayloads;
import com.en001.bulwark.network.FieldTrustPayloads;
import com.en001.bulwark.network.PassagePayloads;
import com.en001.bulwark.network.SectorDistributorPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.Random;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class PacketRules {
    private static final List<Class<?>> SERVERBOUND = List.of(ArchitectApplyPayload.class, SectorDistributorPayload.class,
            CoreStatusRequestPayload.class, FieldTrustPayloads.Request.class, PassagePayloads.Request.class, PassagePayloads.Apply.class,
            PassagePayloads.Filter.class, FieldInfoPayloads.Request.class, FieldInfoPayloads.SetGates.class,
            com.en001.bulwark.network.AnalyzerPayloads.Request.class, com.en001.bulwark.network.AnchorRadiusPayload.class);

    private static ArchitectApplyPayload edit(BlockPos table, float number, int b) {
        return new ArchitectApplyPayload(table, true, "create_bulwark:deflector_screen", 0x123456, number, number, number, true, "create_bulwark:bubble",
                number, number, (byte) b, (byte) 1, true, (byte) b, (byte) b, (byte) b, (byte) 2, (byte) 2, true, number);
    }

    private static List<CustomPacketPayload> edits(BlockPos table, BlockPos distributor) {
        return List.of(edit(table, 1.5f, 1),
                new SectorDistributorPayload(distributor, new int[]{100, 0, 0, 0, 0, 0}, List.of("a", "b")),
                new FieldTrustPayloads.Request(table, (byte) 1, "Stranger"), new PassagePayloads.Apply(table, "projectiles=open;repel=3;allies=off"),
                new PassagePayloads.Filter(table, false), new FieldInfoPayloads.SetGates(table, (byte) 0x3F));
    }

    private static String settings(Rig r, BlockPos distributor) {
        CompoundTag core = r.core.save();
        for (String k : List.of("Integrity", "Fc", "FeStored", "Temp", "Resonance", "ColdStart", "Lockout", "SectorFill", "EnergyShortTicks")) {
            core.remove(k);
        }
        return core + " | " + PassageStore.owner(r.be) + PassageStore.trusted(r.be) + (PassageStore.get(r.be) == null ? "no rules" : PassageStore.get(r.be).encode()) + PassageStore.filter(r.be) + " | "
                + r.level.getBlockEntity(distributor).saveWithoutMetadata(r.level.registryAccess());
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void onlyThoseWhoMayChangeAField(GameTestHelper test) {
        Rig r = Rig.small(test);
        BlockPos table = r.pos.east(), distributor = r.pos.north();
        r.put(table, "field_architect_table");
        r.put(distributor, "sector_distributor");
        test.onEachTick(r::fill);
        test.runAtTickTime(60, () -> {
            Vec3 near = Vec3.atCenterOf(r.pos.offset(1, 1, 1)), far = near.add(0, 9, 0);
            ServerPlayer owner = r.player("EditOwner", GameType.SURVIVAL, near), stranger = r.player("Stranger", GameType.SURVIVAL, near);
            PassageStore.setOwner(r.be, owner.getUUID());
            r.check(table.equals(r.core.tablePos()), "the table is connected");
            owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            stranger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
            String before = settings(r, distributor);
            attack(r, stranger, "a stranger", table, distributor, before);
            owner.setPos(far);
            attack(r, owner, "the owner from 9 blocks", table, distributor, before);
            owner.setPos(near);
            owner.setGameMode(GameType.SPECTATOR);
            attack(r, owner, "the owner as a spectator", table, distributor, before);
            owner.setGameMode(GameType.ADVENTURE);
            attack(r, owner, "the owner in adventure mode", table, distributor, before);
            owner.setGameMode(GameType.SURVIVAL);
            ServerLevel nether = r.level.getServer().getLevel(Level.NETHER);
            ServerPlayer elsewhere = FakePlayerFactory.get(nether, owner.getGameProfile());
            elsewhere.setPos(near);
            attack(r, elsewhere, "the owner from the Nether", table, distributor, before);
        });
        for (int i = 0; i < 6; i++) {
            int n = i;
            test.runAtTickTime(80 + 10 * i, () -> {
                ServerPlayer owner = r.player("EditOwner", GameType.SURVIVAL, Vec3.atCenterOf(r.pos.offset(1, 1, 1)));
                r.player("Stranger", GameType.SURVIVAL, owner.position());
                String before = settings(r, distributor);
                CustomPacketPayload p = edits(table, distributor).get(n);
                Rig.send(owner, p);
                boolean changed = !before.equals(settings(r, distributor));
                r.check(changed || p instanceof FieldTrustPayloads.Request, "the owner's %s works", p.type().id().getPath());
            });
        }
        test.runAtTickTime(160, test::succeed);
    }

    private static void attack(Rig r, ServerPlayer who, String name, BlockPos table, BlockPos distributor, String before) {
        for (CustomPacketPayload p : edits(table, distributor)) {
            Rig.send(who, p);
            String now = settings(r, distributor);
            r.check(before.equals(now), "%s: %s changes nothing%s", name, p.type().id().getPath(), before.equals(now) ? "" : ": " + before + " -> " + now);
        }
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void brokenNumbersFromAnOwner(GameTestHelper test) {
        Rig r = Rig.small(test);
        BlockPos table = r.pos.east(), distributor = r.pos.north();
        r.put(table, "field_architect_table");
        r.put(distributor, "sector_distributor");
        test.onEachTick(r::fill);
        float[] bad = {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.MAX_VALUE, -Float.MAX_VALUE, -0f, Float.MIN_VALUE};
        for (int i = 0; i < bad.length; i++) {
            int n = i;
            test.runAtTickTime(60 + 20 * i, () -> {
                ServerPlayer owner = r.player("Owner", GameType.SURVIVAL, Vec3.atCenterOf(r.pos.offset(1, 1, 1)));
                PassageStore.setOwner(r.be, owner.getUUID());
                Rig.send(owner, edit(table, bad[n], n % 2 == 0 ? -128 : 127));
                Rig.send(owner, new SectorDistributorPayload(distributor, new int[]{Integer.MAX_VALUE, Integer.MIN_VALUE, -1}, List.of("§k\n", "x".repeat(200))));
                Rig.send(owner, new PassagePayloads.Apply(table, "repel=" + bad[n] + ";walk=" + bad[n] + ";extras=zzz;=;;,projectiles"));
                Rig.send(owner, new FieldTrustPayloads.Request(table, (byte) -1, "\u0000"));
            });
            test.runAtTickTime(75 + 20 * i, () -> {
                String text = settings(r, distributor);
                r.check(!text.contains("NaN") && !text.contains("Infinity"), "after %s: %s", bad[n], text.contains("NaN") || text.contains("Infinity") ? text : "all finite");
                r.check(Double.isFinite(r.core.maxIntegrity()) && r.core.maxIntegrity() > 0 && Double.isFinite(r.core.integrity())
                        && Double.isFinite(r.number("lastUpkeep")) && r.core.power() >= 0.1 && r.core.power() <= 20, "power %.2f, integrity %.0f/%.0f, upkeep %.1f",
                        r.core.power(), r.core.integrity(), r.core.maxIntegrity(), r.number("lastUpkeep"));
            });
        }
        test.runAtTickTime(220, test::succeed);
    }

    @GameTest(template = "room", timeoutTicks = 100)
    public static void randomBytesAreRefused(GameTestHelper test) throws ReflectiveOperationException {
        Random random = new Random(12);
        for (Class<?> type : SERVERBOUND) {
            @SuppressWarnings("unchecked")
            StreamCodec<RegistryFriendlyByteBuf, ?> codec = (StreamCodec<RegistryFriendlyByteBuf, ?>) type.getField("STREAM_CODEC").get(null);
            int read = 0, refused = 0;
            long t0 = System.nanoTime();
            for (int i = 0; i < 3000; i++) {
                byte[] bytes = new byte[random.nextInt(i % 10 == 0 ? 4000 : 80)];
                random.nextBytes(bytes);
                if (i % 3 == 0 && bytes.length > 14) {
                    int at = random.nextInt(6) + 8;
                    for (int k = 0; k < 4 && at + k < bytes.length; k++) {
                        bytes[at + k] = (byte) 0xFF;
                    }
                }
                try {
                    codec.decode(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), test.getLevel().registryAccess(), ConnectionType.NEOFORGE));
                    read++;
                } catch (RuntimeException e) {
                    refused++;
                }
            }
            double ms = (System.nanoTime() - t0) / 1.0e6;
            System.out.printf(java.util.Locale.ROOT, "PROBE fuzz %s: read %d, refused %d, %.0f ms%n", type.getSimpleName(), read, refused, ms);
            test.assertTrue(ms < 5000, type + " took " + ms + " ms");
        }
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void everyPacketIsListed(GameTestHelper test) throws ReflectiveOperationException {
        var field = net.neoforged.neoforge.network.registration.NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
        field.setAccessible(true);
        var all = (java.util.Map<net.minecraft.network.ConnectionProtocol, java.util.Map<net.minecraft.resources.ResourceLocation,
                net.neoforged.neoforge.network.registration.PayloadRegistration<?>>>) field.get(null);
        java.util.Set<String> registered = new java.util.TreeSet<>(), listed = new java.util.TreeSet<>();
        all.get(net.minecraft.network.ConnectionProtocol.PLAY).forEach((id, p) -> {
            if (id.getNamespace().equals("create_bulwark") && p.matchesFlow(net.minecraft.network.protocol.PacketFlow.SERVERBOUND)) {
                registered.add(id.getPath());
            }
        });
        for (Class<?> type : SERVERBOUND) {
            listed.add(((CustomPacketPayload.Type<?>) type.getField("TYPE").get(null)).id().getPath());
        }
        test.assertTrue(registered.equals(listed), "from clients: " + registered + ", tested: " + listed);
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void onlyItsPeopleSizeAnAnchor(GameTestHelper test) {
        BlockPos at = test.absolutePos(new BlockPos(4, 2, 4));
        test.getLevel().setBlockAndUpdate(at, Rig.block("field_anchor"));
        Rig r = new Rig(test, (com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity) test.getLevel().getBlockEntity(at));
        ServerPlayer owner = r.player("SizeOwner", GameType.SURVIVAL, Vec3.atCenterOf(at.east(2))), stranger = r.player("SizeStranger", GameType.SURVIVAL, Vec3.atCenterOf(at.east(2)));
        PassageStore.setOwner(r.be, owner.getUUID());
        test.runAtTickTime(25, () -> {
            java.util.function.Supplier<Double> radius = () -> (double) r.be.bulwark$sizingSettings().size();
            double most = r.be.bulwark$sizingSettings().maximum(), was = radius.get();
            Rig.send(stranger, new com.en001.bulwark.network.AnchorRadiusPayload(at, (float) most));
            r.check(radius.get() == was, "a stranger: %.2f to %.2f", was, radius.get());
            owner.setPos(Vec3.atCenterOf(at.east(40)));
            Rig.send(owner, new com.en001.bulwark.network.AnchorRadiusPayload(at, 2));
            r.check(radius.get() == was, "the owner from far away: %.2f to %.2f", was, radius.get());
            owner.setPos(Vec3.atCenterOf(at.east(2)));
            Rig.send(owner, new com.en001.bulwark.network.AnchorRadiusPayload(at, 2));
            r.check(radius.get() == 2, "the owner sets 2: %.2f", radius.get());
            for (float bad : new float[]{Float.NaN, Float.POSITIVE_INFINITY, -5, 1.0e9f}) {
                Rig.send(owner, new com.en001.bulwark.network.AnchorRadiusPayload(at, bad));
                r.check(radius.get() >= 1 && radius.get() <= most, "%s gives %.2f of at most %.2f", bad, radius.get(), most);
            }
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void floodsStayCheap(GameTestHelper test) {
        Rig r = Rig.small(test);
        BlockPos table = r.pos.east(), distributor = r.pos.north();
        r.put(table, "field_architect_table");
        r.put(distributor, "sector_distributor");
        test.onEachTick(r::fill);
        test.runAtTickTime(80, () -> {
            ServerPlayer owner = r.player("Owner", GameType.SURVIVAL, Vec3.atCenterOf(r.pos.offset(1, 1, 1)));
            PassageStore.setOwner(r.be, owner.getUUID());
            List<CustomPacketPayload> all = new java.util.ArrayList<>(edits(table, distributor));
            all.add(new CoreStatusRequestPayload(r.pos));
            all.add(new PassagePayloads.Request(table));
            all.add(new FieldInfoPayloads.Request(table));
            for (CustomPacketPayload p : all) {
                double us = Double.MAX_VALUE;
                for (int series = 0; series < 10; series++) {
                    long t0 = System.nanoTime();
                    for (int i = 0; i < 50; i++) {
                        Rig.send(owner, p);
                    }
                    us = Math.min(us, (System.nanoTime() - t0) / 1.0e3 / 50);
                }
                r.say(String.format(java.util.Locale.ROOT, "%s: %.1f us each", p.type().id().getPath(), us));
                test.assertTrue(us < 400, p.type().id() + " costs " + us + " us");
            }
        });
        test.runAtTickTime(90, test::succeed);
    }
}
