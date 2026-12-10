package de.questbook.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.logger.HytaleLogger;
import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;
import de.questbook.api.RewardTypes;
import de.questbook.api.TaskTypes;
import de.questbook.rewards.LootTableReward;
import de.questbook.model.Chapter;
import de.questbook.model.ChapterGroup;
import de.questbook.model.LootTable;
import de.questbook.model.Quest;
import de.questbook.model.QuestBookData;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Reads quests.json from the plugin's data folder and keeps the quests in memory.
 * The example file is written on first start.
 */
public final class QuestRegistry {

    private final Path file;
    private final HytaleLogger logger;

    private volatile QuestBookData data = new QuestBookData();
    private volatile Map<String, Quest> questsById = Map.of();
    private volatile Map<String, Chapter> chaptersById = Map.of();
    private volatile List<Chapter> chapterOrder = List.of();

    public QuestRegistry(Path file, HytaleLogger logger) {
        this.file = file;
        this.logger = logger;
    }

    public static Gson gson() {
        return new GsonBuilder()
                .registerTypeAdapterFactory(TaskTypes.REGISTRY.adapterFactory())
                .registerTypeAdapterFactory(RewardTypes.REGISTRY.adapterFactory())
                .setPrettyPrinting()
                .disableHtmlEscaping()
                .create();
    }

    /**
     * Loads quests.json. Returns the problems found (empty = all fine).
     * If the file cannot be parsed at all, the quests loaded before stay active.
     */
    public synchronized List<String> load() {
        List<String> problems = new ArrayList<>();
        try {
            if (!Files.isRegularFile(file)) {
                writeDefault(de.questbook.i18n.Lang.defaultCode());
            } else if (isUntouchedOldDefault() && !java.util.Arrays.equals(Files.readAllBytes(file), defaultBytes("de"))) {
                writeDefault("de"); // all old examples were German: keep the language
            }
            writeExample();
            QuestBookData parsed;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                parsed = gson().fromJson(reader, QuestBookData.class);
            }
            if (parsed == null || parsed.groups == null) {
                problems.add("quests.json has no \"groups\".");
            } else {
                index(parsed, problems);
            }
        } catch (Exception e) {
            problems.add("quests.json could not be read: " + e.getMessage());
        }
        for (String p : problems) {
            logger.at(Level.WARNING).log("Questwright: %s", p);
        }
        logger.at(Level.INFO).log("Questwright: %d chapters, %d quests loaded.", chapterOrder.size(), questsById.size());
        return problems;
    }

    /**
     * After in-game edits: rebuilds the indexes and writes quests.json. Returns the problems found.
     * Must not run in parallel with load().
     */
    public synchronized List<String> commit() throws IOException {
        List<String> problems = new ArrayList<>();
        index(data, problems);
        save();
        return problems;
    }

    /** Writes the quests in memory back to quests.json (used by admin tools; keeps a .bak copy). */
    public void save() throws IOException {
        if (Files.isRegularFile(file)) {
            Files.copy(file, file.resolveSibling("quests.json.bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        Path tmp = file.resolveSibling("quests.json.tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            gson().toJson(data, w);
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private void index(QuestBookData parsed, List<String> problems) {
        if (parsed.lootTables == null) {
            parsed.lootTables = new LinkedHashMap<>();
        }
        for (var e : parsed.lootTables.entrySet()) {
            LootTable t = e.getValue();
            if (t == null || t.entries == null || t.entries.isEmpty()) {
                problems.add("Loot table " + e.getKey() + " has no \"entries\".");
                continue;
            }
            t.entries.removeIf(x -> x == null);
            for (LootTable.Entry entry : t.entries) {
                if (entry.item == null || entry.item.isBlank()) {
                    problems.add("Loot table " + e.getKey() + ": entry without \"item\".");
                }
            }
        }
        Map<String, Quest> quests = new LinkedHashMap<>();
        Map<String, Chapter> chapters = new LinkedHashMap<>();
        for (ChapterGroup group : parsed.groups) {
            if (group.title == null) {
                group.title = group.id == null ? "" : group.id;
            }
            if (group.chapters == null) {
                group.chapters = new ArrayList<>();
            }
            for (Chapter chapter : group.chapters) {
                if (chapter.id == null || chapter.id.isBlank()) {
                    problems.add("A chapter in group \"" + group.title + "\" has no \"id\".");
                    continue;
                }
                chapter.group = group;
                if (chapters.put(chapter.id, chapter) != null) {
                    problems.add("Chapter id used twice: " + chapter.id);
                }
                if (chapter.title == null) {
                    chapter.title = chapter.id;
                }
                if (chapter.description == null) {
                    chapter.description = "";
                }
                if (chapter.requires == null) {
                    chapter.requires = new ArrayList<>();
                }
                if (chapter.requiresStages == null) {
                    chapter.requiresStages = new ArrayList<>();
                }
                if (chapter.quests == null) {
                    chapter.quests = new ArrayList<>();
                }
                for (Quest quest : chapter.quests) {
                    indexQuest(chapter, quest, quests, problems);
                }
            }
        }
        Gson gson = gson();
        for (Quest quest : quests.values()) {
            quest.searchText = (quest.title + " " + quest.description + " " + quest.chapter.title + " "
                    + gson.toJson(quest.tasks) + " " + gson.toJson(quest.rewards)).toLowerCase(java.util.Locale.ROOT);
        }
        for (Quest quest : quests.values()) {
            for (String dep : quest.requires) {
                if (!quests.containsKey(dep)) {
                    problems.add("Quest " + quest.id + " requires unknown quest \"" + dep + "\".");
                }
            }
            if (dependsOnItself(quest, quests)) {
                problems.add("Quest " + quest.id + " is part of a dependency loop and can never be unlocked.");
            }
        }
        for (Quest quest : quests.values()) {
            for (QuestReward reward : quest.rewards) {
                if (reward instanceof LootTableReward ltr && ltr.table != null && !parsed.lootTables.containsKey(ltr.table)) {
                    problems.add("Quest " + quest.id + " uses unknown loot table \"" + ltr.table + "\".");
                }
            }
        }
        for (Chapter chapter : chapters.values()) {
            for (String dep : chapter.requires) {
                if (!quests.containsKey(dep)) {
                    problems.add("Chapter " + chapter.id + " requires unknown quest \"" + dep + "\".");
                }
            }
        }
        this.data = parsed;
        this.questsById = quests;
        this.chaptersById = chapters;
        this.chapterOrder = List.copyOf(chapters.values());
    }

    private static void indexQuest(Chapter chapter, Quest quest, Map<String, Quest> quests, List<String> problems) {
        if (quest.id == null || quest.id.isBlank()) {
            problems.add("A quest in chapter " + chapter.id + " has no \"id\".");
            return;
        }
        quest.chapter = chapter;
        if (quest.title == null) {
            quest.title = quest.id;
        }
        if (quest.description == null) {
            quest.description = "";
        }
        if (quest.requires == null) {
            quest.requires = new ArrayList<>();
        }
        if (quest.tasks == null) {
            quest.tasks = new ArrayList<>();
        }
        if (quest.rewards == null) {
            quest.rewards = new ArrayList<>();
        }
        quest.tasks.removeIf(t -> t == null);
        quest.rewards.removeIf(r -> r == null);
        if (quest.size <= 0) {
            quest.size = 1.0;
        }
        if (quests.put(quest.id, quest) != null) {
            problems.add("Quest id used twice: " + quest.id);
        }
        String where = "Quest " + quest.id;
        for (QuestTask task : quest.tasks) {
            task.validate(where, problems);
        }
        for (QuestReward reward : quest.rewards) {
            reward.validate(where, problems);
        }
    }

    private static boolean dependsOnItself(Quest start, Map<String, Quest> quests) {
        List<String> stack = new ArrayList<>(start.requires);
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (!stack.isEmpty()) {
            String id = stack.remove(stack.size() - 1);
            if (id.equals(start.id)) {
                return true;
            }
            if (!seen.add(id)) {
                continue;
            }
            Quest q = quests.get(id);
            if (q != null) {
                stack.addAll(q.requires);
            }
        }
        return false;
    }

    /** SHA-256 of example files shipped by older versions. Such a file was never edited, so it is safe to update. */
    private static final Set<String> OLD_DEFAULTS = Set.of(
            "b782d5e48c05cc95b1a68e744014250fecee3f862a5a34ce252f1c1beeae6a3e", // 1.0.0
            "634b9172e6686ea34d07cbc746f36a7eb6ccd0c91d7806c7c93bfac9493436eb", // 1.1.0
            "c9e32bf464c6d5bc2d2c76a556b9946f46ec5b35e27db157aa8282ea2721522f", // 1.1.1
            "443fb9082cee984d4bcbf91bf8c7078279ce7bfb805b5663af61f7a686457f26"  // 1.2.0 - 1.5.0
    );

    private boolean isUntouchedOldDefault() {
        try {
            return Files.isRegularFile(file) && OLD_DEFAULTS.contains(sha256(Files.readAllBytes(file)));
        } catch (IOException e) {
            return false;
        }
    }

    /** Example quests in English ("en") or German ("de"). */
    private static byte[] defaultBytes(String lang) throws IOException {
        String name = "de".equals(lang) ? "/default_quests_de.json" : "/default_quests.json";
        try (InputStream in = QuestRegistry.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IOException(name + " is missing in the jar");
            }
            return in.readAllBytes();
        }
    }

    private void writeDefault(String lang) throws IOException {
        Files.createDirectories(file.getParent());
        boolean update = Files.isRegularFile(file);
        if (update) {
            Files.copy(file, file.resolveSibling("quests.json.bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.write(file, defaultBytes(lang));
        logger.at(Level.INFO).log(update ? "Questwright: updated the unchanged example quests in %s" : "Questwright: wrote example quests to %s", file);
    }

    /** Always keeps the newest examples next to quests.json, to copy from. */
    private void writeExample() {
        try {
            Files.write(file.resolveSibling("quests.example.json"), defaultBytes(de.questbook.i18n.Lang.defaultCode()));
        } catch (IOException e) {
            logger.at(Level.WARNING).log("Questwright: could not write quests.example.json: %s", e.getMessage());
        }
    }

    private static String sha256(byte[] data) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(data));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public QuestBookData data() {
        return data;
    }

    public List<ChapterGroup> groups() {
        return data.groups;
    }

    public List<Chapter> chapters() {
        return chapterOrder;
    }

    public Quest quest(String id) {
        return id == null ? null : questsById.get(id);
    }

    public Chapter chapter(String id) {
        return id == null ? null : chaptersById.get(id);
    }

    public Collection<Quest> allQuests() {
        return questsById.values();
    }
}
