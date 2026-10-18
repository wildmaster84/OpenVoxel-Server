package net.openvoxel.server.plugin;

/**
 * A point in the world: block-space position + facing. The server has one
 * world, so a Location is world-implicit (Bukkit's getWorld() has nothing
 * to disambiguate here). Coordinates are f64 ? matching Bukkit and the
 * v7 wire (the world is effectively infinite; f32 quantized far out).
 */
public class Location {
    private double x, y, z;
    private float yaw, pitch;

    public Location(double x, double y, double z) {
        this(x, y, z, 0f, 0f);
    }

    public Location(double x, double y, double z, float yaw, float pitch) {
        this.x = x; this.y = y; this.z = z;
        this.yaw = yaw; this.pitch = pitch;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }

    public Location setX(double x) { this.x = x; return this; }
    public Location setY(double y) { this.y = y; return this; }
    public Location setZ(double z) { this.z = z; return this; }
    public Location setYaw(float yaw) { this.yaw = yaw; return this; }
    public Location setPitch(float pitch) { this.pitch = pitch; return this; }

    /** Block coordinates of the cell containing this point. */
    public int getBlockX() { return (int) Math.floor(x); }
    public int getBlockY() { return (int) Math.floor(y); }
    public int getBlockZ() { return (int) Math.floor(z); }

    public Location add(double dx, double dy, double dz) {
        this.x += dx; this.y += dy; this.z += dz;
        return this;
    }

    public Location copy() {
        return new Location(x, y, z, yaw, pitch);
    }

    public double distanceSquared(Location other) {
        double dx = x - other.x, dy = y - other.y, dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    public String toString() {
        return String.format("Location(%.1f, %.1f, %.1f)", x, y, z);
    }
}
