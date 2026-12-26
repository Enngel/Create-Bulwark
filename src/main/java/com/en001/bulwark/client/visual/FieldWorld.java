package com.en001.bulwark.client.visual;

public interface FieldWorld {
    void particle(String id, double x, double y, double z, double vx, double vy, double vz);

    void sound(String sound, String styleId, double x, double y, double z, float volume, float pitch);

    void cameraShake(double intensity, double duration);

    double[] cameraLocal();

    boolean solid(double x, double y, double z);

    boolean onShip();

    long seed();

    FieldWorld NONE = new FieldWorld() {
        @Override
        public void particle(String id, double x, double y, double z, double vx, double vy, double vz) {
        }

        @Override
        public void sound(String sound, String styleId, double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void cameraShake(double intensity, double duration) {
        }

        @Override
        public double[] cameraLocal() {
            return null;
        }

        @Override
        public boolean solid(double x, double y, double z) {
            return y < 0;
        }

        @Override
        public boolean onShip() {
            return false;
        }

        @Override
        public long seed() {
            return 0;
        }
    };
}
