package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;

/** What this player has set for themselves, kept beside the game's other settings. */
final class Settings {

    static final int MOST = 150;

    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve(BandExample.NS + ".properties");
    private static int late;
    private static boolean read;

    private Settings() {}

    /** By how many milliseconds one hears the song later than the game thinks, as with headphones that are not wired. */
    static int late() {
        if (!read) {
            read = true;
            Properties kept = new Properties();
            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    kept.load(reader);
                    late = Math.clamp(Integer.parseInt(kept.getProperty("late", "0").trim()), -MOST, MOST);
                } catch (IOException | IllegalArgumentException e) {
                    ESExamples.LOGGER.warn("The band's settings cannot be read", e);
                }
            }
        }
        return late;
    }

    static void late(int milliseconds) {
        late();
        int to = Math.clamp(milliseconds, -MOST, MOST);
        if (to == late) {
            return;
        }
        late = to;
        Properties kept = new Properties();
        kept.setProperty("late", Integer.toString(late));
        try (Writer writer = Files.newBufferedWriter(FILE)) {
            kept.store(writer, "Croak & Roll");
        } catch (IOException e) {
            ESExamples.LOGGER.warn("The band's settings cannot be written", e);
        }
    }
}
