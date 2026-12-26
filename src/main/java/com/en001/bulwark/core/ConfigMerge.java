package com.en001.bulwark.core;

public final class ConfigMerge {
    public enum TypeLock {
        CARD,
        NEEDS_LENS,
        NEEDS_CARD
    }

    public record Look(String style, int color, float opacity, float speed, float scale) {
        public static final Look DEFAULT = new Look("", -1, 1f, 1f, 1f);

        public boolean isDefault() {
            return (style == null || style.isEmpty()) && color < 0 && opacity == 1f && speed == 1f && scale == 1f;
        }
    }

    public record Modules(boolean lens, String lensType, double lensSize, boolean projector, String projectorCardStyle,
                          Look projectorLook, boolean table, String tableLegacyType, double tableLegacySize, Look tableLook) {
        public static Modules none() {
            return new Modules(false, "", 1.0, false, "", Look.DEFAULT, false, "", 1.0, Look.DEFAULT);
        }
    }

    public record Result(String type, TypeLock typeLock, String styleId, boolean changed, boolean clearTableLegacy) {
    }

    private ConfigMerge() {
    }

    public static Result scan(FieldConfig cfg, Modules m) {
        boolean changed = false;
        boolean clearLegacy = false;
        if (!cfg.migrated()) {
            if (!cfg.configured()) {
                if (m.lens() && !m.lensType().isEmpty()) {
                    cfg.setShapeType(m.lensType());
                } else if (m.table() && !m.tableLegacyType().isEmpty()) {
                    cfg.setShapeType(m.tableLegacyType());
                }
                if (m.lens() && m.lensSize() != 1.0) {
                    cfg.setShapeSize(m.lensSize());
                } else if (m.table() && m.tableLegacySize() != 1.0) {
                    cfg.setShapeSize(m.tableLegacySize());
                }
                Look look = m.projector() && !m.projectorLook().isDefault() ? m.projectorLook()
                        : m.table() && !m.tableLook().isDefault() ? m.tableLook() : null;
                if (look != null) {
                    cfg.setStyleId(look.style());
                    cfg.setLook(look.color(), look.opacity(), look.speed(), look.scale());
                }
            } else if (!m.lens() && cfg.shapeType().isEmpty() && m.table() && !m.tableLegacyType().isEmpty()) {
                cfg.setShapeType(m.tableLegacyType());
            }
            if (!(m.lens() && !m.lensType().isEmpty()) && !cfg.shapeType().isEmpty()) {
                cfg.setTypeGrandfathered(true);
            }
            cfg.setMigrated();
            changed = true;
            clearLegacy = m.table() && (!m.tableLegacyType().isEmpty() || m.tableLegacySize() != 1.0);
        }

        String type;
        TypeLock lock;
        if (m.lens() && !m.lensType().isEmpty()) {
            changed |= cfg.setShapeType(m.lensType());
            if (cfg.typeGrandfathered()) {
                cfg.setTypeGrandfathered(false);
                changed = true;
            }
            type = m.lensType();
            lock = TypeLock.CARD;
        } else {
            type = cfg.typeGrandfathered() ? cfg.shapeType() : "";
            lock = m.lens() ? TypeLock.NEEDS_CARD : TypeLock.NEEDS_LENS;
        }

        if (m.projector() && m.projectorCardStyle() != null && !m.projectorCardStyle().isEmpty()) {
            changed |= cfg.setStyleId(m.projectorCardStyle());
        }
        return new Result(type, lock, cfg.styleId(), changed, clearLegacy);
    }
}
