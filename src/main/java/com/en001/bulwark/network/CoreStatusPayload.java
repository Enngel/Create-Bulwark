package com.en001.bulwark.network;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                                float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                                short modules, short timer, String style, int styleColor, float opacityMul,
                                float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                                float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                                byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                                byte tuning, byte locks, int passExtras, String sectorStyles, float feStored, float feCapacity,
                                FieldReport report, float baseSize, float maxBaseSize, byte generatorClass, ClassInfo classInfo)
        implements CustomPacketPayload {
    public record ClassInfo(float strengthCap, float hardware, float surface, int hardwareForMax, int hardwareForSet,
                            int vehicleBlocks, float sizeX, float sizeY, float sizeZ, byte perk, float perkCharge) {
        public static final ClassInfo EMPTY = new ClassInfo(Float.NaN, 0f, 0f, 0, 0, -1, 0f, 0f, 0f, (byte) 0, 0f);

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeFloat(strengthCap);
            buf.writeFloat(hardware);
            buf.writeFloat(surface);
            buf.writeVarInt(hardwareForMax);
            buf.writeVarInt(hardwareForSet);
            buf.writeInt(vehicleBlocks);
            buf.writeFloat(sizeX);
            buf.writeFloat(sizeY);
            buf.writeFloat(sizeZ);
            buf.writeByte(perk);
            buf.writeFloat(perkCharge);
        }

        static ClassInfo read(RegistryFriendlyByteBuf buf) {
            return new ClassInfo(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(),
                    buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readFloat());
        }

        ClassInfo fromAfar() {
            return new ClassInfo(Float.NaN, 0f, 0f, 0, 0, -1, 0f, 0f, 0f, perk, perkCharge);
        }
    }

    public com.en001.bulwark.shape.PerkAbility perk() {
        return com.en001.bulwark.shape.PerkAbility.byOrdinal(classInfo.perk());
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks, int passExtras, String sectorStyles, float feStored, float feCapacity,
                             FieldReport report, float baseSize, float maxBaseSize, byte generatorClass) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, passExtras, sectorStyles,
                feStored, feCapacity, report, baseSize, maxBaseSize, generatorClass, ClassInfo.EMPTY);
    }
    public static final byte NO_CLASS = -1;

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks, int passExtras, String sectorStyles, float feStored, float feCapacity,
                             FieldReport report, float baseSize, float maxBaseSize) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, passExtras, sectorStyles,
                feStored, feCapacity, report, baseSize, maxBaseSize, NO_CLASS, ClassInfo.EMPTY);
    }

    public boolean bulwark() {
        return generatorClass >= 0 || modules > 0;
    }

    public com.en001.bulwark.core.GeneratorClass generatorClassOrNull() {
        return com.en001.bulwark.core.GeneratorClass.byOrdinal(generatorClass);
    }
    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks, int passExtras, String sectorStyles, float feStored, float feCapacity,
                             FieldReport report) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, passExtras, sectorStyles,
                feStored, feCapacity, report, 0f, 0f);
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks, int passExtras, String sectorStyles, float feStored, float feCapacity) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, passExtras, sectorStyles,
                feStored, feCapacity, FieldReport.EMPTY);
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks, int passExtras, String sectorStyles) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, passExtras, sectorStyles,
                0f, 0f);
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded,
                             byte tuning, byte locks) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, tuning, locks, 0, "");
    }

    public CoreStatusPayload fromAfar() {
        return new CoreStatusPayload(pos, state, integrity, maxIntegrity, 0f, 0f, 0f, temperature, band, resonance,
                (byte) (flags & (FLAG_POOL | FLAG_ON_SHIP)), (short) Math.min(1, modules), (short) 0, style, styleColor, opacityMul,
                speedMul, scaleMul, shapeType, shapeKind, shapeParams, 0f, shapeVersion, shapeSize, weakZone, typeFlags,
                sectorDown, sectorFill, power, 0f, 0f, 1f, (byte) 0, (byte) 0, passExtras, sectorStyles, 0f, 0f,
                FieldReport.EMPTY, 0f, 0f, generatorClass, classInfo.fromAfar());
    }

    public boolean hasExtra(int bit) {
        return (passExtras & bit) != 0;
    }

    public String sectorStyle(int sector) {
        if (sectorStyles == null || sectorStyles.isEmpty()) {
            return "";
        }
        String[] parts = sectorStyles.split(",", -1);
        return sector >= 0 && sector < parts.length ? parts[sector].trim() : "";
    }

    public boolean hasSectorStyles() {
        return sectorStyles != null && !sectorStyles.isEmpty();
    }
    public static final int LOCK_TYPE = 1, LOCK_SIZE = 2, LOCK_STYLE = 4, LOCK_POWER = 8;
    public static final int CARD_TYPE = 16, CARD_STYLE = 32;
    public static final int TYPE_NEEDS_LENS = 64;

    public boolean locked(int bit) {
        return (locks & bit) != 0;
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill, float power, float upkeepFe, float supplyFe, float energyFunded) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, power, upkeepFe, supplyFe, energyFunded, (byte) 0, (byte) 0, 0, "");
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags,
                             byte sectorDown, byte[] sectorFill) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, sectorDown, sectorFill, 1f, 0f, -1f, 1f, (byte) 0, (byte) 0, 0, "");
    }

    public CoreStatusPayload(BlockPos pos, byte state, float integrity, float maxIntegrity, float fc, float fcCapacity,
                             float fcNetPerSecond, float temperature, byte band, float resonance, byte flags,
                             short modules, short timer, String style, int styleColor, float opacityMul,
                             float speedMul, float scaleMul, String shapeType, byte shapeKind, float[] shapeParams,
                             float coverage, long shapeVersion, float shapeSize, byte weakZone, byte typeFlags) {
        this(pos, state, integrity, maxIntegrity, fc, fcCapacity, fcNetPerSecond, temperature, band, resonance, flags, modules, timer,
                style, styleColor, opacityMul, speedMul, scaleMul, shapeType, shapeKind, shapeParams, coverage, shapeVersion, shapeSize,
                weakZone, typeFlags, (byte) 0, new byte[0], 1f, 0f, -1f, 1f, (byte) 0, (byte) 0, 0, "");
    }

    public static final int TYPE_POROUS = 1;
    public static final int TYPE_REFLECT = 2;
    public static final int TYPE_LAYERED = 4;
    public static final int TYPE_OUTER_SPENT = 8;
    public static final int TYPE_FIZZLE = 16;
    public static final byte NO_SHAPE = -1;
    public static final int FLAG_POOL = 1;
    public static final int FLAG_OVER_CAPACITY = 2;
    public static final int FLAG_FEED_FC = 4;
    public static final int FLAG_FEED_FUEL = 8;
    public static final int FLAG_NO_SOURCE = 16;
    public static final int FLAG_NO_RADIATOR = 32;
    public static final int FLAG_SHAPE_INACTIVE = 64;
    public static final int FLAG_ON_SHIP = 128;

    public static final Type<CoreStatusPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "core_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CoreStatusPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos);
                buf.writeByte(p.state);
                buf.writeFloat(p.integrity);
                buf.writeFloat(p.maxIntegrity);
                buf.writeFloat(p.fc);
                buf.writeFloat(p.fcCapacity);
                buf.writeFloat(p.fcNetPerSecond);
                buf.writeFloat(p.temperature);
                buf.writeByte(p.band);
                buf.writeFloat(p.resonance);
                buf.writeByte(p.flags);
                buf.writeShort(p.modules);
                buf.writeShort(p.timer);
                WireText.write(buf, p.style, 128);
                buf.writeInt(p.styleColor);
                buf.writeFloat(p.opacityMul);
                buf.writeFloat(p.speedMul);
                buf.writeFloat(p.scaleMul);
                WireText.write(buf, p.shapeType, 128);
                buf.writeByte(p.shapeKind);
                buf.writeVarInt(p.shapeParams.length);
                for (float f : p.shapeParams) {
                    buf.writeFloat(f);
                }
                buf.writeFloat(p.coverage);
                buf.writeLong(p.shapeVersion);
                buf.writeFloat(p.shapeSize);
                buf.writeByte(p.weakZone);
                buf.writeByte(p.typeFlags);
                buf.writeByte(p.sectorDown);
                buf.writeByteArray(p.sectorFill);
                buf.writeFloat(p.power);
                buf.writeFloat(p.upkeepFe);
                buf.writeFloat(p.supplyFe);
                buf.writeFloat(p.energyFunded);
                buf.writeByte(p.tuning);
                buf.writeByte(p.locks);
                buf.writeVarInt(p.passExtras);
                WireText.write(buf, p.sectorStyles, 640);
                buf.writeFloat(p.feStored);
                buf.writeFloat(p.feCapacity);
                (p.report == null ? FieldReport.EMPTY : p.report).write(buf);
                buf.writeFloat(p.baseSize);
                buf.writeFloat(p.maxBaseSize);
                buf.writeByte(p.generatorClass);
                (p.classInfo == null ? ClassInfo.EMPTY : p.classInfo).write(buf);
            },
            buf -> new CoreStatusPayload(buf.readBlockPos(), buf.readByte(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readFloat(), buf.readByte(),
                    buf.readShort(), buf.readShort(), buf.readUtf(128), buf.readInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readUtf(128), buf.readByte(), readFloats(buf), buf.readFloat(), buf.readLong(), buf.readFloat(),
                    buf.readByte(), buf.readByte(), buf.readByte(), buf.readByteArray(6),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readByte(),
                    buf.readVarInt(), buf.readUtf(640), buf.readFloat(), buf.readFloat(), FieldReport.read(buf),
                    buf.readFloat(), buf.readFloat(), buf.readByte(), ClassInfo.read(buf)));

    private static float[] readFloats(RegistryFriendlyByteBuf buf) {
        int n = Math.min(64, Math.max(0, buf.readVarInt()));
        float[] f = new float[n];
        for (int i = 0; i < n; i++) {
            f[i] = buf.readFloat();
        }
        return f;
    }

    public boolean hasSectors() {
        return sectorFill != null && sectorFill.length == 6;
    }

    public float sectorFill(int i) {
        return hasSectors() ? (sectorFill[i] & 0xFF) / 255f : 1f;
    }

    public boolean sectorDown(int i) {
        return (sectorDown & (1 << i)) != 0;
    }

    public int sectorDownMask() {
        return sectorDown & 0x3F;
    }

    public int[] sectorFore() {
        return switch ((sectorDown >> 6) & 3) {
            case 1 -> new int[]{1, 0};
            case 2 -> new int[]{0, 1};
            case 3 -> new int[]{-1, 0};
            default -> new int[]{0, -1};
        };
    }

    public boolean hasType(int flag) {
        return (typeFlags & flag) != 0;
    }

    public String shapeInUse() {
        return generatorClass == NO_CLASS ? shapeType : com.en001.bulwark.shape.ShapeServer.typeInUse(shapeType, has(FLAG_ON_SHIP));
    }

    public boolean has(int flag) {
        return (flags & flag) != 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
