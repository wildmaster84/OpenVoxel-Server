package particles;

import net.openvoxel.server.api.Plugin;
import net.openvoxel.server.api.Player;
import net.openvoxel.server.api.VoxelServer;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Particle-engine showcase and test harness. Exercises every axis of the
 * plugin particle API: exact positioning (orbits, spirals), velocity
 * (fountains, droplets), color (single, cycled rainbow), and size scaling.
 *
 * <p>Usage: {@code /particles <orbit|rainbow|cloud|spiral|fountain|off>}
 * — per-player, runs until turned off. {@code /particles} lists modes.
 */
public class ParticleShowcasePlugin extends Plugin {
    private final Map<String, String> mode = new HashMap<>();
    private final Map<String, Double> angle = new HashMap<>();
    private final Map<String, Integer> tick = new HashMap<>();
    private final Random rand = new Random();

    @Override
    public void onEnable() {
        VoxelServer.getCommandManager().register("particles",
                "Particle showcase: /particles <orbit|rainbow|cloud|spiral|fountain|off>",
                (sender, args) -> command(sender, args), this);
        VoxelServer.getScheduler().runTimer(this, this::tick, 1L, 1L);
        getLogger().info("loaded — /particles <orbit|rainbow|cloud|spiral|fountain|off>");
    }

    @Override
    public void onDisable() {
        VoxelServer.getScheduler().cancelAll(this);
    }

    private void command(Player sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("modes: orbit, rainbow, cloud, spiral, fountain, off (current: "
                    + mode.getOrDefault(sender.getName(), "off") + ")");
            return;
        }
        String m = args[0].toLowerCase();
        switch (m) {
            case "orbit": case "rainbow": case "cloud": case "spiral": case "fountain":
                mode.put(sender.getName(), m);
                angle.put(sender.getName(), 0.0);
                tick.put(sender.getName(), 0);
                sender.sendMessage("particle mode: " + m);
                break;
            case "off":
                mode.remove(sender.getName());
                sender.sendMessage("particle mode: off");
                break;
            default:
                sender.sendMessage("unknown mode '" + args[0] + "' — orbit|rainbow|cloud|spiral|fountain|off");
        }
    }

    private void tick() {
        for (Player p : VoxelServer.getOnlinePlayers()) {
            String m = mode.get(p.getName());
            if (m == null) continue;
            double a = angle.merge(p.getName(), 0.32, Double::sum); // ring rotation per tick
            int t = tick.merge(p.getName(), 1, Integer::sum);
            double x = p.getX(), y = p.getY(), z = p.getZ();
            switch (m) {
                case "orbit":   orbit(x, y, z, a); break;
                case "rainbow": orbit(x, y, z, a); fountain(x, y, z, hue(t * 0.02), 1); break;
                case "cloud":   cloud(x, y, z, t); break;
                case "spiral":  spiral(x, y, z, a, t); break;
                case "fountain":fountain(x, y, z, hue(t * 0.015), 2); break;
            }
        }
    }

    // ---- effects ----

    /** Two counter-rotating hue-cycled rings around the player's waist. */
    private void orbit(double x, double y, double z, double a) {
        for (int arm = 0; arm < 2; arm++) {
            double aa = a * (arm == 0 ? 1 : -1) + arm * Math.PI;
            VoxelServer.sendParticles("orbit_ring",
                    x + Math.cos(aa) * 1.3, y + 1.0, z + Math.sin(aa) * 1.3,
                    1, hue(a), 0, 0, 0, 1);
        }
    }

    /** Rainbow spiral rising around the player. */
    private void spiral(double x, double y, double z, double a, int t) {
        double h = (t % 40) * 0.06; // rises 2.4 blocks then wraps
        double aa = a * 2;
        VoxelServer.sendParticles("orbit_ring",
                x + Math.cos(aa) * 0.9, y + 0.2 + h, z + Math.sin(aa) * 0.9,
                1, hue(aa), 0, 0, 0, 1);
    }

    /** Fountain of hue-cycling particles from the feet. */
    private void fountain(double x, double y, double z, int color, int n) {
        for (int i = 0; i < n; i++) {
            VoxelServer.sendParticles("droplet",
                    x + (rand.nextDouble() - 0.5) * 0.4, y + 0.2, z + (rand.nextDouble() - 0.5) * 0.4,
                    1, color, (rand.nextDouble() - 0.5) * 1.5, 3.5 + rand.nextDouble(), (rand.nextDouble() - 0.5) * 1.5, 1);
        }
    }

    /** Cloud over the player's head with rain droplets falling out of it. */
    private void cloud(double x, double y, double z, int t) {
        for (int i = 0; i < 3; i++) {
            VoxelServer.sendParticles("cloud_puff",
                    x + (rand.nextDouble() - 0.5) * 1.6, y + 2.2 + (rand.nextDouble() - 0.5) * 0.3,
                    z + (rand.nextDouble() - 0.5) * 1.6,
                    1, -1, 0, 0, 0, 1.5);
        }
        if (t % 3 == 0) { // droplets fall from the cloud's footprint
            VoxelServer.sendParticles("droplet",
                    x + (rand.nextDouble() - 0.5) * 1.2, y + 2.1, z + (rand.nextDouble() - 0.5) * 1.2,
                    1, -1, 0, -0.5, 0, 1);
        }
    }

    /** HSV hue (0..1) to 0xRRGGBB — full-saturation rainbow cycle. */
    private static int hue(double h) {
        double f = h - Math.floor(h);
        int i = (int) (f * 6);
        float fr = (float) (f * 6 - i);
        float q = 1 - fr;
        switch (i % 6) {
            case 0:  return rgb(1, fr, 0);
            case 1:  return rgb(q, 1, 0);
            case 2:  return rgb(0, 1, fr);
            case 3:  return rgb(0, q, 1);
            case 4:  return rgb(fr, 0, 1);
            default: return rgb(1, 0, q);
        }
    }

    private static int rgb(float r, float g, float b) {
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }
}
