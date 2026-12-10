package de.questbook.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.logger.HytaleLogger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Loads and saves player progress as one JSON file per player. */
public final class ProgressStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path folder;
    private final HytaleLogger logger;
    private final Map<UUID, PlayerProgress> cache = new ConcurrentHashMap<>();

    public ProgressStore(Path folder, HytaleLogger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    public PlayerProgress get(UUID uuid) {
        return cache.computeIfAbsent(uuid, this::load);
    }

    private PlayerProgress load(UUID uuid) {
        Path file = file(uuid);
        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                PlayerProgress p = GSON.fromJson(reader, PlayerProgress.class);
                if (p != null) {
                    return p.fixNulls();
                }
            } catch (Exception e) {
                logger.at(Level.WARNING).log("Questwright: could not read progress of %s: %s", uuid, e.getMessage());
            }
        }
        return new PlayerProgress();
    }

    public synchronized void save(UUID uuid) {
        PlayerProgress p = cache.get(uuid);
        if (p == null) {
            return;
        }
        try {
            Files.createDirectories(folder);
            Path tmp = folder.resolve(uuid + ".json.tmp");
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(p, writer);
            }
            Files.move(tmp, file(uuid), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            logger.at(Level.WARNING).log("Questwright: could not save progress of %s: %s", uuid, e.getMessage());
        }
    }

    public void reset(UUID uuid) {
        cache.put(uuid, new PlayerProgress());
        save(uuid);
    }

    /** Saves and forgets a player who left. */
    public void unload(UUID uuid) {
        save(uuid);
        cache.remove(uuid);
    }

    public void saveAll() {
        for (UUID uuid : cache.keySet()) {
            save(uuid);
        }
    }

    private Path file(UUID uuid) {
        return folder.resolve(uuid + ".json");
    }
}
