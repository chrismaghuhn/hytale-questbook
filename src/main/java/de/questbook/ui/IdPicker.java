package de.questbook.ui;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.modules.i18n.I18nModule;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.npc.NPCPlugin;
import de.questbook.QuestManager;
import de.questbook.i18n.Lang;
import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;
import de.questbook.model.Chapter;
import de.questbook.model.Quest;
import de.questbook.rewards.StageReward;
import de.questbook.tasks.StageTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Search list over the tree for picking ids in the editor (items, blocks, NPCs, loot tables, stages).
 * Picking writes the id into the form field without rebuilding the form, so other typed values stay.
 */
final class IdPicker {

    static final String ITEM = "item";
    static final String BLOCK = "block";
    static final String NPC = "npc";
    static final String LOOT = "loottable";
    static final String STAGE = "stage";

    private static final int MAX_RESULTS = 60;
    private static final String DIR = "Pages/QuestBook/";

    /** One choice: id, search text (lower case), icon item, translation key for the name. */
    private record Entry(String id, String search, String icon, String nameKey) {
    }

    /** Item and block lists per language (they do not change while the server runs). */
    private static final Map<String, List<Entry>> CACHE = new ConcurrentHashMap<>();

    private final QuestManager quests;
    private final java.util.function.Supplier<Lang> lang;
    private String kind;
    private int row = -1;
    private String language = "en-US";

    IdPicker(QuestManager quests, java.util.function.Supplier<Lang> lang) {
        this.quests = quests;
        this.lang = lang;
    }

    private Lang lang() {
        return lang.get();
    }

    boolean isOpen() {
        return kind != null;
    }

    /** Opens the list for form row {@code row}. */
    void open(UICommandBuilder cmd, UIEventBuilder events, String kind, int row, String language) {
        this.kind = kind;
        this.row = row;
        this.language = language == null ? "en-US" : language;
        cmd.set("#Picker.Visible", true);
        cmd.set("#PickerTitle.Text", lang().t("picker.title." + kind));
        cmd.set("#PickerInput.Value", "");
        search(cmd, events, "");
    }

    void close(UICommandBuilder cmd) {
        kind = null;
        row = -1;
        cmd.set("#Picker.Visible", false);
        cmd.clear("#PickerList");
    }

    /** A result was clicked: put the id into the form field. */
    void select(UICommandBuilder cmd, String id) {
        if (row >= 0) {
            cmd.set("#EditPanel[" + row + "] #Input.Value", id);
        }
        close(cmd);
    }

    void search(UICommandBuilder cmd, UIEventBuilder events, String query) {
        cmd.clear("#PickerList");
        if (kind == null) {
            return;
        }
        String[] words = query == null ? new String[0] : query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        int total = 0;
        int n = 0;
        for (Entry e : entries()) {
            boolean hit = true;
            for (String w : words) {
                if (!w.isEmpty() && !e.search().contains(w)) {
                    hit = false;
                    break;
                }
            }
            if (!hit) {
                continue;
            }
            total++;
            if (n >= MAX_RESULTS) {
                continue;
            }
            String sel = "#PickerList[" + n++ + "]";
            cmd.append("#PickerList", DIR + "PickerRow.ui");
            cmd.set(sel + " #Id.Text", e.id());
            if (e.nameKey() != null) {
                cmd.set(sel + " #Name.TextSpans", Message.translation(e.nameKey()));
            } else {
                cmd.set(sel + " #Name.Text", e.id());
            }
            if (e.icon() != null) {
                cmd.set(sel + " #Icon.ItemId", e.icon());
            } else {
                cmd.set(sel + " #IconBox.Visible", false);
            }
            QuestBookPage.bind(events, sel, "PickSelect", e.id());
        }
        cmd.set("#PickerHint.Text", total == 0 ? lang().t("picker.none")
                : total > MAX_RESULTS ? lang().t("picker.tooMany", total, MAX_RESULTS)
                : lang().t("picker.hits", total));
    }

    private List<Entry> entries() {
        return switch (kind) {
            case ITEM -> CACHE.computeIfAbsent("item:" + language, k -> items());
            case BLOCK -> CACHE.computeIfAbsent("block:" + language, k -> blocks());
            case NPC -> CACHE.computeIfAbsent("npc", k -> npcs());
            case LOOT -> simple(new TreeSet<>(quests.registry().data().lootTables.keySet()));
            case STAGE -> simple(stages());
            default -> List.of();
        };
    }

    private String translate(String key) {
        if (key == null) {
            return "";
        }
        try {
            I18nModule i18n = I18nModule.get();
            String text = i18n == null ? null : i18n.getMessage(language, key);
            return text == null ? "" : text;
        } catch (RuntimeException e) {
            return "";
        }
    }

    private List<Entry> items() {
        List<Entry> out = new ArrayList<>();
        for (var e : new java.util.TreeMap<>(Item.getAssetMap().getAssetMap()).entrySet()) {
            String id = e.getKey();
            Item item = e.getValue();
            String key = item == null ? null : item.getTranslationKey();
            out.add(new Entry(id, (id + " " + translate(key)).toLowerCase(Locale.ROOT), id, key));
        }
        return out;
    }

    private List<Entry> blocks() {
        List<Entry> out = new ArrayList<>();
        for (var e : new java.util.TreeMap<>(BlockType.getAssetMap().getAssetMap()).entrySet()) {
            String id = e.getKey();
            if (id == null || id.contains("|") || id.startsWith("*")) {
                continue; // state variants of a block
            }
            Item item = null;
            try {
                item = e.getValue() == null ? null : e.getValue().getItem();
            } catch (RuntimeException ignored) {
                // block without item
            }
            String key = item == null ? null : item.getTranslationKey();
            String icon = item == null ? null : item.getId();
            out.add(new Entry(id, (id + " " + translate(key)).toLowerCase(Locale.ROOT), icon, key));
        }
        return out;
    }

    private static List<Entry> npcs() {
        List<Entry> out = new ArrayList<>();
        try {
            for (String role : new TreeSet<>(NPCPlugin.get().getRoleTemplateNames(true))) {
                out.add(new Entry(role, role.toLowerCase(Locale.ROOT), null, null));
            }
        } catch (RuntimeException ignored) {
            // NPC module not ready
        }
        return out;
    }

    private TreeSet<String> stages() {
        TreeSet<String> out = new TreeSet<>();
        for (Chapter c : quests.registry().chapters()) {
            out.addAll(c.requiresStages);
        }
        for (Quest q : quests.registry().allQuests()) {
            for (QuestTask t : q.tasks) {
                if (t instanceof StageTask st && st.stage != null) {
                    out.add(st.stage);
                }
            }
            for (QuestReward r : q.rewards) {
                if (r instanceof StageReward sr && sr.stage != null) {
                    out.add(sr.stage);
                }
            }
        }
        return out;
    }

    private static List<Entry> simple(java.util.Collection<String> ids) {
        List<Entry> out = new ArrayList<>();
        for (String id : ids) {
            out.add(new Entry(id, id.toLowerCase(Locale.ROOT), null, null));
        }
        return out;
    }
}
