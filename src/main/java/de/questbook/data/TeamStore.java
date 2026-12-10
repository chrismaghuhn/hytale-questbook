package de.questbook.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.hypixel.hytale.logger.HytaleLogger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Teams of players (teams.json). Hytale has no party system, so Questwright keeps its own. */
public final class TeamStore {

    /** One team. The owner can invite and kick. */
    public static final class Team {
        public String id;
        public String name;
        public UUID owner;
        public List<UUID> members = new ArrayList<>();
        /** Last known names, only for display. */
        public Map<UUID, String> names = new ConcurrentHashMap<>();
    }

    public static final int MAX_MEMBERS = 8;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final HytaleLogger logger;
    private final List<Team> teams = new ArrayList<>();
    /** Invited player -> team id (not saved). */
    private final Map<UUID, String> invites = new ConcurrentHashMap<>();

    public TeamStore(Path file, HytaleLogger logger) {
        this.file = file;
        this.logger = logger;
    }

    public synchronized void load() {
        teams.clear();
        if (!Files.isRegularFile(file)) {
            return;
        }
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<Team> loaded = GSON.fromJson(r, new TypeToken<List<Team>>() { }.getType());
            if (loaded != null) {
                for (Team t : loaded) {
                    if (t != null && t.id != null && t.members != null && !t.members.isEmpty()) {
                        if (t.names == null) {
                            t.names = new ConcurrentHashMap<>();
                        }
                        teams.add(t);
                    }
                }
            }
        } catch (Exception e) {
            logger.at(Level.WARNING).log("Questwright: could not read teams.json: %s", e.getMessage());
        }
    }

    public synchronized void save() {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("teams.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(teams, w);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            logger.at(Level.WARNING).log("Questwright: could not save teams.json: %s", e.getMessage());
        }
    }

    public synchronized Team teamOf(UUID player) {
        for (Team t : teams) {
            if (t.members.contains(player)) {
                return t;
            }
        }
        return null;
    }

    public synchronized Team byName(String name) {
        for (Team t : teams) {
            if (t.name.equalsIgnoreCase(name)) {
                return t;
            }
        }
        return null;
    }

    public synchronized Team byId(String id) {
        for (Team t : teams) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }

    /** Other members of the player's team (empty if no team). */
    public synchronized List<UUID> teammates(UUID player) {
        Team t = teamOf(player);
        List<UUID> out = new ArrayList<>();
        if (t != null) {
            for (UUID m : t.members) {
                if (!m.equals(player)) {
                    out.add(m);
                }
            }
        }
        return out;
    }

    public synchronized Team create(String name, UUID owner, String ownerName) {
        Team t = new Team();
        t.id = UUID.randomUUID().toString();
        t.name = name;
        t.owner = owner;
        t.members.add(owner);
        t.names.put(owner, ownerName);
        teams.add(t);
        save();
        return t;
    }

    public synchronized void addMember(Team t, UUID player, String name) {
        if (!t.members.contains(player)) {
            t.members.add(player);
        }
        t.names.put(player, name);
        invites.remove(player);
        save();
    }

    /** Removes a player. A new owner is picked if needed; an empty team is deleted. */
    public synchronized void removeMember(Team t, UUID player) {
        t.members.remove(player);
        t.names.remove(player);
        if (t.members.isEmpty()) {
            teams.remove(t);
        } else if (player.equals(t.owner)) {
            t.owner = t.members.get(0);
        }
        save();
    }

    public void invite(UUID player, Team t) {
        invites.put(player, t.id);
    }

    public Team pendingInvite(UUID player) {
        String id = invites.get(player);
        return id == null ? null : byId(id);
    }

    public static boolean validName(String name) {
        return name != null && name.length() >= 2 && name.length() <= 24
                && name.toLowerCase(Locale.ROOT).matches("[a-z0-9äöüß _-]+");
    }
}
