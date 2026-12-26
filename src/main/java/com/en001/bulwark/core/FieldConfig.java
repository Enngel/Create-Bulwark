package com.en001.bulwark.core;

import com.en001.bulwark.content.shape.ShapeSource;
import net.minecraft.nbt.CompoundTag;

public final class FieldConfig {
    public static final int SCHEMA = 3;

    private static final int F_CONFIGURED = 1, F_GRANDFATHERED = 2, F_MIGRATED = 4;

    private String shapeType = "";
    private double shapeSize = 1.0;
    private String styleId = "";
    private int styleColor = -1;
    private float styleOpacity = 1f;
    private float styleSpeed = 1f;
    private float styleScale = 1f;
    private boolean configured;
    private boolean typeGrandfathered;
    private boolean migrated;
    private int loadedSchema;
    private byte sectors;
    private int[] offset = {0, 0, 0};

    public String shapeType() {
        return shapeType;
    }

    public double shapeSize() {
        return shapeSize;
    }

    public String styleId() {
        return styleId;
    }

    public int styleColor() {
        return styleColor;
    }

    public float styleOpacity() {
        return styleOpacity;
    }

    public float styleSpeed() {
        return styleSpeed;
    }

    public float styleScale() {
        return styleScale;
    }

    public boolean configured() {
        return configured;
    }

    public boolean typeGrandfathered() {
        return typeGrandfathered;
    }

    public boolean migrated() {
        return migrated;
    }

    public int loadedSchema() {
        return loadedSchema;
    }

    public boolean setShapeType(String id) {
        String v = cleanId(id);
        configured = true;
        if (v.equals(shapeType)) {
            return false;
        }
        shapeType = v;
        return true;
    }

    public boolean setShapeSize(double size) {
        double v = ShapeSource.clampSize(size);
        configured = true;
        if (Math.abs(v - shapeSize) < 1.0e-4) {
            return false;
        }
        shapeSize = v;
        return true;
    }

    public boolean setStyleId(String id) {
        String v = com.en001.bulwark.visual.StyleIds.canonical(cleanId(id));
        configured = true;
        if (v.equals(styleId)) {
            return false;
        }
        styleId = v;
        return true;
    }

    public boolean setLook(int color, float opacity, float speed, float scale) {
        int c = StyleLimits.color(color);
        float o = StyleLimits.opacity(opacity), sp = StyleLimits.speed(speed), sc = StyleLimits.scale(scale);
        configured = true;
        if (c == styleColor && Math.abs(o - styleOpacity) < 1.0e-4f && Math.abs(sp - styleSpeed) < 1.0e-4f
                && Math.abs(sc - styleScale) < 1.0e-4f) {
            return false;
        }
        styleColor = c;
        styleOpacity = o;
        styleSpeed = sp;
        styleScale = sc;
        return true;
    }

    public int[] offset() {
        return offset.clone();
    }

    public boolean setOffset(double x, double y, double z) {
        int[] v = {com.en001.bulwark.shape.ShieldOffset.clamp(x), com.en001.bulwark.shape.ShieldOffset.clamp(y),
                com.en001.bulwark.shape.ShieldOffset.clamp(z)};
        if (java.util.Arrays.equals(v, offset)) {
            return false;
        }
        offset = v;
        return true;
    }

    public boolean sectorsSet() {
        return sectors != 0;
    }

    public boolean sectorsEnabled(boolean serverDefault) {
        return sectors == 0 ? serverDefault : sectors == 2;
    }

    public boolean setSectors(boolean on) {
        byte v = on ? (byte) 2 : (byte) 1;
        if (v == sectors) {
            return false;
        }
        sectors = v;
        return true;
    }

    public void setTypeGrandfathered(boolean v) {
        typeGrandfathered = v;
    }

    public void setMigrated() {
        migrated = true;
    }

    public boolean hasLook() {
        return !styleId.isEmpty() || styleColor >= 0 || styleOpacity != 1f || styleSpeed != 1f || styleScale != 1f;
    }

    public void save(CompoundTag core) {
        CompoundTag f = new CompoundTag();
        f.putInt("Schema", SCHEMA);
        f.putString("Type", shapeType);
        f.putDouble("Size", shapeSize);
        f.putString("Style", styleId);
        f.putInt("Color", styleColor);
        f.putFloat("Opacity", styleOpacity);
        f.putFloat("Speed", styleSpeed);
        f.putFloat("Scale", styleScale);
        f.putInt("Flags", (configured ? F_CONFIGURED : 0) | (typeGrandfathered ? F_GRANDFATHERED : 0) | (migrated ? F_MIGRATED : 0));
        if (sectors != 0) {
            f.putByte("Sectors", sectors);
        }
        if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) {
            f.putIntArray("Offset", offset.clone());
        }
        core.put("Field", f);
        if (!shapeType.isEmpty()) {
            core.putString("SavedShapeType", shapeType);
        }
        core.putDouble("SavedShapeSize", shapeSize);
        if (!styleId.isEmpty()) {
            core.putString("SavedStyle", styleId);
        }
        core.putInt("SavedStyleColor", styleColor);
        core.putFloat("SavedStyleOpacity", styleOpacity);
        core.putFloat("SavedStyleSpeed", styleSpeed);
        core.putFloat("SavedStyleScale", styleScale);
    }

    public static FieldConfig load(CompoundTag core) {
        FieldConfig c = new FieldConfig();
        if (core == null) {
            return c;
        }
        if (core.contains("Field", 10)) {
            CompoundTag f = core.getCompound("Field");
            c.loadedSchema = Math.max(2, f.getInt("Schema"));
            c.shapeType = cleanId(f.getString("Type"));
            c.shapeSize = f.contains("Size") ? ShapeSource.clampSize(f.getDouble("Size")) : 1.0;
            c.styleId = com.en001.bulwark.visual.StyleIds.canonical(cleanId(f.getString("Style")));
            c.styleColor = f.contains("Color") ? StyleLimits.color(f.getInt("Color")) : -1;
            c.styleOpacity = f.contains("Opacity") ? StyleLimits.opacity(f.getFloat("Opacity")) : 1f;
            c.styleSpeed = f.contains("Speed") ? StyleLimits.speed(f.getFloat("Speed")) : 1f;
            c.styleScale = f.contains("Scale") ? StyleLimits.scale(f.getFloat("Scale")) : 1f;
            int flags = f.getInt("Flags");
            c.configured = (flags & F_CONFIGURED) != 0;
            c.typeGrandfathered = (flags & F_GRANDFATHERED) != 0;
            c.migrated = (flags & F_MIGRATED) != 0;
            byte sec = f.getByte("Sectors");
            c.sectors = sec == 1 || sec == 2 ? sec : 0;
            int[] o = f.getIntArray("Offset");
            if (o.length == 3) {
                c.setOffset(o[0], o[1], o[2]);
            }
            return c;
        }
        boolean legacy = core.contains("SavedShapeSize") || core.contains("SavedShapeType") || core.contains("SavedStyle")
                || core.contains("SavedStyleColor");
        if (!legacy) {
            c.loadedSchema = 0;
            return c;
        }
        c.loadedSchema = 1;
        c.configured = true;
        c.shapeType = cleanId(core.getString("SavedShapeType"));
        c.shapeSize = core.contains("SavedShapeSize") ? ShapeSource.clampSize(core.getDouble("SavedShapeSize")) : 1.0;
        c.styleId = com.en001.bulwark.visual.StyleIds.canonical(cleanId(core.getString("SavedStyle")));
        c.styleColor = core.contains("SavedStyleColor") ? StyleLimits.color(core.getInt("SavedStyleColor")) : -1;
        c.styleOpacity = core.contains("SavedStyleOpacity") ? StyleLimits.opacity(core.getFloat("SavedStyleOpacity")) : 1f;
        c.styleSpeed = core.contains("SavedStyleSpeed") ? StyleLimits.speed(core.getFloat("SavedStyleSpeed")) : 1f;
        c.styleScale = core.contains("SavedStyleScale") ? StyleLimits.scale(core.getFloat("SavedStyleScale")) : 1f;
        return c;
    }

    static String cleanId(String id) {
        if (id == null || id.length() > 120 || id.indexOf(' ') >= 0) {
            return "";
        }
        return id;
    }
}
