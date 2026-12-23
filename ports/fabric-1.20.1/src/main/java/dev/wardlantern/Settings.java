package dev.wardlantern;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;

final class Settings {
    enum Recharge { AUTO, MANUAL }
    static Recharge recharge = Recharge.AUTO;

    static Properties read(String side, String defaults) {
        var path = FabricLoader.getInstance().getConfigDir().resolve("wardlantern-" + side + ".properties");
        var props = new Properties();
        try {
            if (Files.notExists(path)) Files.writeString(path, defaults);
            try (var reader = Files.newBufferedReader(path)) { props.load(reader); }
        } catch (IOException | IllegalArgumentException e) {
            System.getLogger("wardlantern").log(System.Logger.Level.WARNING, "Cannot read " + path, e);
        }
        return props;
    }

    static Zone.Shape shape = Zone.Shape.DOME;
    static int regenDelay = 160, regenInterval = 40;

    private static String options(Recharge mode, Zone.Shape zone, int delay, int interval) {
        return "# AUTO uses loose shards on depletion. MANUAL requires a click.\nrecharge=" + mode
                + "\n# DOME or CUBE, shared by every ward.\nshape=" + zone
                + "\n# Active repair credits to first point and each subsequent point (20 credits/sec active; 40 inactive)."
                + "\nregenDelayTicks=" + delay + "\nregenIntervalTicks=" + interval + "\n";
    }

    static void save(Recharge mode, Zone.Shape zone) {
        try {
            var path = FabricLoader.getInstance().getConfigDir().resolve("wardlantern-server.properties");
            Files.writeString(path, options(mode, zone, regenDelay, regenInterval));
            recharge = mode;
            shape = zone;
        } catch (IOException e) {
            System.getLogger("wardlantern").log(System.Logger.Level.WARNING, "Could not save server settings", e);
        }
    }

    private static int ticks(Properties props, String key, int fallback) {
        if (!props.containsKey(key)) return fallback;
        try {
            int value = Integer.parseInt(props.getProperty(key).strip());
            if (value > 0) return value;
        } catch (NumberFormatException ignored) {}
        System.getLogger("wardlantern").log(System.Logger.Level.WARNING, "Invalid " + key + ", using " + fallback);
        return fallback;
    }

    static void loadServer() {
        var props = read("server", options(Recharge.AUTO, Zone.Shape.DOME, 160, 40));
        try { recharge = Recharge.valueOf(props.getProperty("recharge", "MANUAL").strip()); }
        catch (IllegalArgumentException e) { recharge = Recharge.MANUAL; }
        try { shape = Zone.Shape.valueOf(props.getProperty("shape", "DOME").strip()); }
        catch (IllegalArgumentException e) { shape = Zone.Shape.DOME; }
        regenDelay = ticks(props, "regenDelayTicks", 160);
        regenInterval = ticks(props, "regenIntervalTicks", 40);
        System.getLogger("wardlantern").log(System.Logger.Level.INFO,
                "Ward Lantern recharge = " + recharge + ", shape = " + shape
                + ", regeneration ticks = " + regenDelay + "/" + regenInterval);
    }
}
