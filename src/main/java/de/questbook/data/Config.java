package de.questbook.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.logger.HytaleLogger;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;

/** config.json in the plugin's data folder. */
public final class Config {

    /** Default language for players who did not choose one, and for the example quests: "en" or "de". */
    public String language = "en";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Loads config.json. When it does not exist yet, it is written. Servers that already have a quests.json
     * (from versions before 1.6, which were German only) start with "de" so nothing changes for them.
     */
    public static Config load(Path dataDir, HytaleLogger logger) {
        Path file = dataDir.resolve("config.json");
        Config c = null;
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                c = GSON.fromJson(r, Config.class);
            } catch (Exception e) {
                logger.at(Level.WARNING).log("Questwright: could not read config.json: %s", e.getMessage());
            }
        }
        if (c == null) {
            c = new Config();
            if (Files.isRegularFile(dataDir.resolve("quests.json"))) {
                c.language = "de";
            }
            try {
                Files.createDirectories(dataDir);
                try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                    GSON.toJson(c, w);
                }
            } catch (Exception e) {
                logger.at(Level.WARNING).log("Questwright: could not write config.json: %s", e.getMessage());
            }
        }
        if (c.language == null) {
            c.language = "en";
        }
        return c;
    }
}
