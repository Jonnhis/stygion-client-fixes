package local.stygionfix;

import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;
import net.neoforged.fml.common.Mod;

@Mod("stygionclientfixes")
public final class Settings {
    private static final Properties flags = new Properties();
    private static final String DEFAULTS = """
        # Client Fixes for STYGION Aeronautics. Restart the game after a change.
        # Every fix has its own switch: set it to false to get the original behaviour back.

        # Animated textures
        textureBatch=true
        cloudFX=true
        # Rendering
        arsSky=true
        crosshairDraw=true
        journeymapCache=true
        kubejsHighlight=true
        menuBatch=true
        # Work done every tick
        coasters=true
        crosshairTags=true
        curiosRing=true
        emiCraftables=true
        jadeHarvest=true
        nitor=true
        shop=true
        spellParticles=true
        # Startup and background work
        clientSort=true
        lightloadAsync=true
        moreCullingLazy=true

        # Fixes only load for the mod versions they were tested with. true = try them on any version (may crash).
        anyVersion=false

        # Profiling, off by default. Writes slow frames to logs/stygionclientfixes-frames.log
        frameLog=false
        # Turns textureBatch off and on every other minute, to compare. Needs frameLog.
        textureBatchTest=false
        """;
    static {
        try {
            flags.load(new java.io.StringReader(DEFAULTS));
            Path file = Path.of("config/stygionclientfixes.properties");
            if (Files.exists(file)) try (var in = Files.newInputStream(file)) { flags.load(in); }
            else { Files.createDirectories(file.getParent()); Files.writeString(file, DEFAULTS); }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[StygionClientFixes] Settings file unusable, using defaults: " + e);
        }
        System.out.println("[StygionClientFixes] 1.0.0 " + new java.util.TreeMap<>(flags));
    }
    public static boolean on(String key) {
        return Boolean.parseBoolean(flags.getProperty(key, "false").trim());
    }
}
