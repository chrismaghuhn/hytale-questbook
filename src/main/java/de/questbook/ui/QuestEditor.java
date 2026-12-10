package de.questbook.ui;

import com.google.gson.Gson;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import de.questbook.QuestManager;
import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;
import de.questbook.api.RewardTypes;
import de.questbook.api.TaskTypes;
import de.questbook.data.QuestRegistry;
import de.questbook.i18n.Lang;
import de.questbook.model.Chapter;
import de.questbook.model.ChapterGroup;
import de.questbook.model.Quest;
import de.questbook.tasks.CheckmarkTask;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * In-game quest editor (opened with /questadmin edit). Works on the quests in memory and saves
 * quests.json after every change (the previous file is kept as quests.json.bak).
 *
 * Forms work like Hytale's own: the fields are read when the player clicks "Übernehmen".
 */
final class QuestEditor {

    enum Mode { SELECT, MOVE, LINK }

    static final int TEXT_SLOTS = 16;
    static final int BOOL_SLOTS = 8;
    private static final int MAX_GRID_CELLS = 240;
    private static final String DIR = "Pages/QuestBook/";

    /** Language of the admin using the editor. */
    private Lang l() {
        return page.lang();
    }

    private String typeName(boolean task, String type) {
        String key = (task ? "editor.task." : "editor.reward.") + type;
        return l().has(key) ? l().t(key) : type;
    }

    private final QuestBookPage page;
    private final QuestManager quests;
    private final Gson gson = QuestRegistry.gson();

    Mode mode = Mode.SELECT;
    /** null = quest/chapter form, "task:i", "reward:i", "pickTask", "pickReward". */
    String target;
    private String pendingDelete;

    /** Fields of the task/reward form currently shown, in slot order. */
    private final List<Slot> slots = new ArrayList<>();

    private record Slot(Field field, boolean bool, int index) {
    }

    QuestEditor(QuestBookPage page, QuestManager quests) {
        this.page = page;
        this.quests = quests;
    }

    private PlayerRef player() {
        return page.player();
    }

    private void say(String text, String color) {
        player().sendMessage(Message.raw(text).color(color));
    }

    // ---------------------------------------------------------------- actions

    /** Handles an editor action. Returns true if it was one. */
    boolean handle(String action, String id, QuestBookPage.Data data) {
        Quest q = quests.registry().quest(page.questId);
        Chapter c = quests.registry().chapter(page.chapterId);
        switch (action) {
            case "ENewChapter" -> newChapter(c);
            case "ENewQuest" -> newQuest(c, q);
            case "EApplyChapter" -> {
                if (c != null) {
                    c.title = orDefault(data.f(0), c.id);
                    c.icon = blankToNull(data.f(1));
                    c.description = data.f(2) == null ? "" : data.f(2);
                    save(l().t("editor.msg.chapterSaved"));
                }
            }
            case "EDeleteChapter" -> deleteChapter(c);
            case "EApplyQuest" -> {
                if (q != null) {
                    applyQuest(q, data);
                }
            }
            case "EMove" -> mode = mode == Mode.MOVE ? Mode.SELECT : Mode.MOVE;
            case "ELink" -> mode = mode == Mode.LINK ? Mode.SELECT : Mode.LINK;
            case "EPlace" -> place(q, id);
            case "EDeleteQuest" -> deleteQuest(q);
            case "EPickTask" -> target = "pickTask";
            case "EPickReward" -> target = "pickReward";
            case "EAddTask" -> addTask(q, id);
            case "EAddReward" -> addReward(q, id);
            case "EEditTask" -> target = "task:" + id;
            case "EEditReward" -> target = "reward:" + id;
            case "EDelTask" -> removeAt(q, true, id);
            case "EDelReward" -> removeAt(q, false, id);
            case "EApplyItem" -> applyItem(q, data);
            case "EBack" -> target = null;
            default -> {
                return false;
            }
        }
        if (!"EDeleteQuest".equals(action) && !"EDeleteChapter".equals(action)) {
            pendingDelete = null;
        }
        return true;
    }

    /** A quest node was clicked. Returns true if the editor used the click (link mode). */
    boolean onQuestClicked(String clickedId) {
        if (mode != Mode.LINK) {
            target = null;
            return false;
        }
        Quest q = quests.registry().quest(page.questId);
        Quest other = quests.registry().quest(clickedId);
        if (q == null || other == null || q == other) {
            return true;
        }
        if (q.requires.remove(other.id)) {
            save(l().t("editor.msg.unlinked", q.title, other.title));
            return true;
        }
        if (dependsOn(other, q.id)) {
            say(l().t("editor.msg.loop", other.title, q.title), "#ff7070");
            return true;
        }
        q.requires.add(other.id);
        save(l().t("editor.msg.linked", q.title, other.title));
        return true;
    }

    private boolean dependsOn(Quest start, String questId) {
        List<String> stack = new ArrayList<>(start.requires);
        Set<String> seen = new HashSet<>();
        while (!stack.isEmpty()) {
            String id = stack.remove(stack.size() - 1);
            if (id.equals(questId)) {
                return true;
            }
            if (seen.add(id)) {
                Quest q = quests.registry().quest(id);
                if (q != null) {
                    stack.addAll(q.requires);
                }
            }
        }
        return false;
    }

    private void newChapter(Chapter current) {
        List<ChapterGroup> groups = quests.registry().groups();
        ChapterGroup group = current != null && current.group != null ? current.group : null;
        if (group == null) {
            if (groups.isEmpty()) {
                group = new ChapterGroup();
                group.id = "haupt";
                group.title = l().t("editor.default.group");
                groups.add(group);
            } else {
                group = groups.get(0);
            }
        }
        Chapter c = new Chapter();
        c.id = uniqueChapterId();
        c.title = l().t("editor.default.chapter");
        c.icon = "Bench_WorkBench";
        group.chapters.add(c);
        if (save(l().t("editor.msg.chapterCreated"))) {
            page.chapterId = c.id;
            page.questId = null;
            target = null;
            mode = Mode.SELECT;
            page.fitView();
        }
    }

    private void newQuest(Chapter c, Quest selected) {
        if (c == null) {
            say(l().t("editor.msg.pickChapter"), "#ff7070");
            return;
        }
        Quest q = new Quest();
        q.id = uniqueQuestId(c.id);
        q.title = l().t("editor.default.quest");
        q.icon = "Bench_WorkBench";
        if (selected != null && selected.chapter == c) {
            q.x = Math.round(selected.x) + 2;
            q.y = Math.round(selected.y);
            q.requires.add(selected.id);
        } else {
            q.x = Math.round(page.viewCx);
            q.y = Math.round(page.viewCy);
        }
        CheckmarkTask task = new CheckmarkTask();
        q.tasks.add(task);
        c.quests.add(q);
        if (save(selected != null && selected.chapter == c ? l().t("editor.msg.questCreatedAfter", selected.title) : l().t("editor.msg.questCreated"))) {
            page.questId = q.id;
            target = null;
            mode = Mode.SELECT;
        }
    }

    private void deleteChapter(Chapter c) {
        if (c == null) {
            return;
        }
        if (!c.quests.isEmpty()) {
            say(l().t("editor.msg.chapterNotEmpty"), "#ff7070");
            return;
        }
        if (!("chapter:" + c.id).equals(pendingDelete)) {
            pendingDelete = "chapter:" + c.id;
            return;
        }
        for (ChapterGroup g : quests.registry().groups()) {
            g.chapters.remove(c);
        }
        pendingDelete = null;
        if (save(l().t("editor.msg.chapterDeleted"))) {
            page.chapterId = null;
            page.questId = null;
        }
    }

    private void deleteQuest(Quest q) {
        if (q == null) {
            return;
        }
        if (!("quest:" + q.id).equals(pendingDelete)) {
            pendingDelete = "quest:" + q.id;
            return;
        }
        q.chapter.quests.remove(q);
        for (Quest other : quests.registry().allQuests()) {
            other.requires.remove(q.id);
        }
        for (Chapter ch : quests.registry().chapters()) {
            ch.requires.remove(q.id);
        }
        pendingDelete = null;
        if (save(l().t("editor.msg.questDeleted", q.title))) {
            page.questId = null;
            target = null;
            mode = Mode.SELECT;
        }
    }

    private void applyQuest(Quest q, QuestBookPage.Data data) {
        try {
            double size = parseDouble(data.f(3), q.size);
            double x = parseDouble(data.f(4), q.x);
            double y = parseDouble(data.f(5), q.y);
            q.title = orDefault(data.f(0), q.id);
            q.description = data.f(1) == null ? "" : data.f(1);
            q.icon = blankToNull(data.f(2));
            q.size = Math.max(0.5, Math.min(3.0, size));
            q.x = x;
            q.y = y;
            q.mode = data.b(0) ? "any" : "all";
            q.teamReward = data.b(1);
            save(l().t("editor.msg.questSaved"));
        } catch (NumberFormatException e) {
            say(l().t("editor.msg.numbers"), "#ff7070");
        }
    }

    private void place(Quest q, String id) {
        if (q == null) {
            return;
        }
        String[] p = id.split(":");
        try {
            q.x = Double.parseDouble(p[0]);
            q.y = Double.parseDouble(p[1]);
        } catch (RuntimeException e) {
            return;
        }
        mode = Mode.SELECT;
        save(null);
    }

    private void addTask(Quest q, String type) {
        if (q == null) {
            return;
        }
        QuestTask t = TaskTypes.REGISTRY.create(type);
        if (t == null) {
            return;
        }
        q.tasks.add(t);
        target = "task:" + (q.tasks.size() - 1);
        save(l().t("editor.msg.taskAdded"));
    }

    private void addReward(Quest q, String type) {
        if (q == null) {
            return;
        }
        QuestReward r = RewardTypes.REGISTRY.create(type);
        if (r == null) {
            return;
        }
        q.rewards.add(r);
        target = "reward:" + (q.rewards.size() - 1);
        save(l().t("editor.msg.rewardAdded"));
    }

    private void removeAt(Quest q, boolean task, String index) {
        if (q == null) {
            return;
        }
        try {
            int i = Integer.parseInt(index);
            if (task && i >= 0 && i < q.tasks.size()) {
                q.tasks.remove(i);
            } else if (!task && i >= 0 && i < q.rewards.size()) {
                q.rewards.remove(i);
            } else {
                return;
            }
        } catch (NumberFormatException e) {
            return;
        }
        target = null;
        save(l().t(task ? "editor.msg.taskDeleted" : "editor.msg.rewardDeleted"));
    }

    private Object targetObject(Quest q) {
        if (q == null || target == null) {
            return null;
        }
        try {
            if (target.startsWith("task:")) {
                return q.tasks.get(Integer.parseInt(target.substring(5)));
            }
            if (target.startsWith("reward:")) {
                return q.rewards.get(Integer.parseInt(target.substring(7)));
            }
        } catch (RuntimeException ignored) {
            // index out of range after a delete
        }
        return null;
    }

    private void applyItem(Quest q, QuestBookPage.Data data) {
        Object obj = targetObject(q);
        if (obj == null) {
            return;
        }
        List<Field> fields = editableFields(obj.getClass());
        // check everything first, then write, so a typo changes nothing
        Object[] values = new Object[fields.size()];
        for (Slot s : slots) {
            Field f = s.field();
            int pos = fields.indexOf(f);
            if (pos < 0) {
                continue;
            }
            try {
                values[pos] = s.bool() ? (Object) data.b(s.index()) : parse(f, data.f(s.index()));
            } catch (RuntimeException e) {
                say(l().t("editor.msg.badValue", label(f), e.getMessage()), "#ff7070");
                return;
            }
        }
        try {
            for (Slot s : slots) {
                int pos = fields.indexOf(s.field());
                if (pos >= 0) {
                    s.field().set(obj, values[pos]);
                }
            }
        } catch (IllegalAccessException e) {
            say(l().t("editor.msg.saveFailed", e.getMessage()), "#ff7070");
            return;
        }
        if (save(l().t("editor.msg.saved"))) {
            target = null;
        }
    }

    private Object parse(Field f, String text) {
        Class<?> t = f.getType();
        String s = text == null ? "" : text.trim();
        if (t == String.class) {
            return s.isEmpty() ? null : s;
        }
        if (t == int.class || t == Integer.class) {
            if (s.isEmpty()) {
                return t == int.class ? 0 : null;
            }
            return Integer.parseInt(s);
        }
        if (t == double.class || t == Double.class) {
            if (s.isEmpty()) {
                return t == double.class ? 0.0 : null;
            }
            return Double.parseDouble(s.replace(',', '.'));
        }
        if (s.isEmpty()) {
            return null;
        }
        Object v = gson.fromJson(s, f.getGenericType());
        if (v == null) {
            throw new IllegalArgumentException("leer");
        }
        return v;
    }

    /** Writes quests.json. Returns false (and tells the player) if that failed. */
    private boolean save(String okMessage) {
        try {
            List<String> problems = quests.registry().commit();
            for (PlayerRef online : com.hypixel.hytale.server.core.universe.Universe.get().getPlayers()) {
                quests.notifyChanged(online);
            }
            if (okMessage != null) {
                say(okMessage, "#7fd17f");
            }
            if (!problems.isEmpty()) {
                say(l().t("editor.msg.problems", problems.size(), problems.get(0)), "#E8A93B");
            }
            return true;
        } catch (Exception e) {
            say(l().t("editor.msg.saveFailed", e.getMessage()), "#ff7070");
            return false;
        }
    }

    // ---------------------------------------------------------------- rendering

    /** Hint line under the tree for the current mode. */
    String modeHint() {
        return switch (mode) {
            case MOVE -> l().t("editor.hint.move");
            case LINK -> l().t("editor.hint.link");
            case SELECT -> l().t("editor.hint.select");
        };
    }

    /** Clickable grid cells on the tree (move mode). */
    void renderPlaceGrid(UICommandBuilder cmd, UIEventBuilder events, double cell) {
        cmd.clear("#PlaceGrid");
        if (mode != Mode.MOVE || quests.registry().quest(page.questId) == null) {
            return;
        }
        int size = (int) Math.max(12, Math.round(cell * 0.55));
        double half = size / 2.0;
        int gx0 = (int) Math.ceil(page.viewCx + (half - page.canvasW / 2.0 - page.panX) / cell);
        int gx1 = (int) Math.floor(page.viewCx + (page.canvasW - half - page.canvasW / 2.0 - page.panX) / cell);
        int gy0 = (int) Math.ceil(page.viewCy + (half - page.canvasH / 2.0 - page.panY) / cell);
        int gy1 = (int) Math.floor(page.viewCy + (page.canvasH - half - page.canvasH / 2.0 - page.panY) / cell);
        long count = (long) Math.max(0, gx1 - gx0 + 1) * Math.max(0, gy1 - gy0 + 1);
        if (count > MAX_GRID_CELLS) {
            say(l().t("editor.msg.zoomIn"), "#E8A93B");
            mode = Mode.SELECT;
            return;
        }
        int n = 0;
        for (int gy = gy0; gy <= gy1; gy++) {
            for (int gx = gx0; gx <= gx1; gx++) {
                int sx = (int) Math.round(page.canvasW / 2.0 + (gx - page.viewCx) * cell + page.panX);
                int sy = (int) Math.round(page.canvasH / 2.0 + (gy - page.viewCy) * cell + page.panY);
                String sel = "#PlaceGrid[" + n++ + "]";
                cmd.append("#PlaceGrid", DIR + "GridCell.ui");
                cmd.setObject(sel + ".Anchor", QuestBookPage.anchor(sx - size / 2, sy - size / 2, size, size));
                cmd.set(sel + ".TooltipText", l().t("editor.placeHere", gx, gy));
                QuestBookPage.bind(events, sel, "EPlace", gx + ":" + gy);
            }
        }
    }

    /** The editor panel on the right. */
    void renderPanel(UICommandBuilder cmd, UIEventBuilder events) {
        cmd.clear("#EditPanel");
        slots.clear();
        Panel p = new Panel(cmd, events, l());
        Quest q = quests.registry().quest(page.questId);
        Chapter c = quests.registry().chapter(page.chapterId);
        if (q == null) {
            renderChapterForm(p, c);
        } else if ("pickTask".equals(target)) {
            p.header(l().t("editor.pickTask"));
            for (String type : sorted(TaskTypes.REGISTRY.names())) {
                p.button(typeName(true, type), "EAddTask", type);
            }
            p.button(l().t("editor.back"), "EBack", "");
        } else if ("pickReward".equals(target)) {
            p.header(l().t("editor.pickReward"));
            for (String type : sorted(RewardTypes.REGISTRY.names())) {
                p.button(typeName(false, type), "EAddReward", type);
            }
            p.button(l().t("editor.back"), "EBack", "");
        } else if (targetObject(q) != null) {
            renderItemForm(p, targetObject(q));
        } else {
            target = null;
            renderQuestForm(p, q);
        }
    }

    private void renderChapterForm(Panel p, Chapter c) {
        if (c == null) {
            p.header(l().t("editor.titleSuffix"));
            p.text(l().t("editor.noChapter"));
            return;
        }
        p.header(l().t("editor.chapter", c.id));
        int t = p.field(l().t("editor.field.title"), c.title, 0, false);
        int i = p.fieldPick(l().t("editor.field.iconItem"), c.icon, IdPicker.ITEM);
        int d = p.field(l().t("editor.field.description"), c.description, 2, true);
        p.apply(l().t("editor.applyChapter"), "EApplyChapter", new int[] {t, i, d}, new int[0]);
        p.text(l().t("editor.chapterInfo", c.quests.size()));
        if (c.quests.isEmpty()) {
            p.button(l().t(("chapter:" + c.id).equals(pendingDelete) ? "editor.reallyDelete" : "editor.deleteChapter"),
                    "EDeleteChapter", "");
        }
    }

    private void renderQuestForm(Panel p, Quest q) {
        p.header(l().t("editor.quest", q.id));
        int[] rows = new int[6];
        rows[0] = p.field(l().t("editor.field.title"), q.title, 0, false);
        rows[1] = p.field(l().t("editor.field.description"), q.description, 1, true);
        rows[2] = p.fieldPick(l().t("editor.field.questIcon"), q.icon, IdPicker.ITEM);
        rows[3] = p.field(l().t("editor.field.size"), num(q.size), 3, false);
        rows[4] = p.field(l().t("editor.field.x"), num(q.x), 4, false);
        rows[5] = p.field(l().t("editor.field.y"), num(q.y), 5, false);
        int any = p.check(l().t("editor.field.any"), q.anyTask(), 0);
        int team = p.check(l().t("editor.field.teamReward"), q.teamReward, 1);
        p.apply(l().t("editor.applyQuest"), "EApplyQuest", rows, new int[] {any, team});

        p.button(l().t(mode == Mode.MOVE ? "editor.moveCancel" : "editor.move"), "EMove", "");
        p.button(l().t(mode == Mode.LINK ? "editor.linkStop" : "editor.link"), "ELink", "");
        List<String> deps = new ArrayList<>();
        for (String dep : q.requires) {
            Quest dq = quests.registry().quest(dep);
            deps.add(dq == null ? dep : dq.title);
        }
        p.text(deps.isEmpty() ? l().t("editor.requiresNone") : l().t("editor.requires", String.join(", ", deps)));

        p.header(l().t("detail.tasks"));
        for (int i = 0; i < q.tasks.size(); i++) {
            p.itemRow(q.tasks.get(i).describe(l()), "EEditTask", "EDelTask", String.valueOf(i));
        }
        p.button(l().t("editor.addTask"), "EPickTask", "");

        p.header(l().t("detail.rewards"));
        for (int i = 0; i < q.rewards.size(); i++) {
            p.itemRow(q.rewards.get(i).describe(l()), "EEditReward", "EDelReward", String.valueOf(i));
        }
        p.button(l().t("editor.addReward"), "EPickReward", "");

        p.header(l().t("editor.danger"));
        p.button(l().t(("quest:" + q.id).equals(pendingDelete) ? "editor.reallyDelete" : "editor.deleteQuest"),
                "EDeleteQuest", "");
    }

    private void renderItemForm(Panel p, Object obj) {
        boolean task = obj instanceof QuestTask;
        String type = task ? ((QuestTask) obj).type() : ((QuestReward) obj).type();
        p.header(l().t(task ? "editor.taskHeader" : "editor.rewardHeader", typeName(task, type)));
        List<Integer> textRows = new ArrayList<>();
        List<Integer> boolRows = new ArrayList<>();
        int textSlot = 0;
        int boolSlot = 0;
        for (Field f : editableFields(obj.getClass())) {
            if (f.getName().equals("amount") && obj instanceof QuestTask qt && !qt.hasAmount()) {
                continue;
            }
            Object value;
            try {
                value = f.get(obj);
            } catch (IllegalAccessException e) {
                continue;
            }
            Class<?> t = f.getType();
            if (t == boolean.class || t == Boolean.class) {
                if (boolSlot >= BOOL_SLOTS) {
                    continue;
                }
                boolRows.add(p.check(label(f), Boolean.TRUE.equals(value), boolSlot));
                slots.add(new Slot(f, true, boolSlot++));
            } else {
                if (textSlot >= TEXT_SLOTS) {
                    continue;
                }
                boolean simple = t == String.class || t == int.class || t == Integer.class || t == double.class || t == Double.class;
                String text = value == null ? "" : simple ? (value instanceof Double d ? num(d) : String.valueOf(value)) : gson.toJson(value);
                String kind = simple ? pickKind(obj, f.getName()) : null;
                textRows.add(kind != null ? p.fieldPick(label(f), text, kind) : p.field(label(f), text, textSlot, !simple));
                slots.add(new Slot(f, false, textSlot++));
            }
        }
        p.apply(l().t("editor.apply"), "EApplyItem", toArray(textRows), toArray(boolRows));
        p.button(l().t("editor.backToQuest"), "EBack", "");
    }

    // ---------------------------------------------------------------- helpers

    /** Which search list fits a field, or null. */
    static String pickKind(Object obj, String field) {
        return switch (field) {
            case "item", "icon" -> IdPicker.ITEM;
            case "block" -> IdPicker.BLOCK;
            case "npc" -> IdPicker.NPC;
            case "table" -> IdPicker.LOOT;
            case "stage" -> IdPicker.STAGE;
            case "target" -> obj instanceof de.questbook.tasks.BreakBlockTask ? IdPicker.BLOCK
                    : obj instanceof de.questbook.tasks.CraftTask ? IdPicker.ITEM
                    : obj instanceof de.questbook.tasks.KillTask ? IdPicker.NPC : null;
            default -> null;
        };
    }

    /** Public, non-static, non-transient fields; the type's own fields first, then the base class. */
    static List<Field> editableFields(Class<?> cls) {
        List<Class<?>> chain = new ArrayList<>();
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            chain.add(c);
        }
        List<Field> out = new ArrayList<>();
        for (Class<?> c : chain) {
            for (Field f : c.getDeclaredFields()) {
                int m = f.getModifiers();
                if (Modifier.isPublic(m) && !Modifier.isStatic(m) && !Modifier.isTransient(m) && !Modifier.isFinal(m)) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    private String label(Field f) {
        String key = "editor.field." + f.getName();
        if (l().has(key)) {
            return l().t(key);
        }
        return f.getName().length() == 1 ? f.getName().toUpperCase(Locale.ROOT) : f.getName();
    }

    private static List<String> sorted(Set<String> names) {
        List<String> list = new ArrayList<>(names);
        list.sort(null);
        return list;
    }

    private static int[] toArray(List<Integer> list) {
        int[] a = new int[list.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = list.get(i);
        }
        return a;
    }

    private static String num(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private static double parseDouble(String s, double fallback) {
        if (s == null || s.isBlank()) {
            return fallback;
        }
        return Double.parseDouble(s.trim().replace(',', '.'));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String orDefault(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.trim();
    }

    private String uniqueChapterId() {
        int n = 1;
        while (quests.registry().chapter("kapitel_" + n) != null) {
            n++;
        }
        return "kapitel_" + n;
    }

    private String uniqueQuestId(String chapterId) {
        int n = 1;
        while (quests.registry().quest(chapterId + "_" + n) != null) {
            n++;
        }
        return chapterId + "_" + n;
    }

    /** Builds the rows of the editor panel and remembers their index. */
    private static final class Panel {
        private final UICommandBuilder cmd;
        private final UIEventBuilder events;
        private final Lang lang;
        private int row;

        Panel(UICommandBuilder cmd, UIEventBuilder events, Lang lang) {
            this.cmd = cmd;
            this.events = events;
            this.lang = lang;
        }

        private String sel(int r) {
            return "#EditPanel[" + r + "]";
        }

        void header(String text) {
            cmd.append("#EditPanel", DIR + "EditHeader.ui");
            cmd.set(sel(row++) + ".Text", text);
        }

        void text(String text) {
            cmd.append("#EditPanel", DIR + "EditText.ui");
            cmd.set(sel(row++) + ".Text", text);
        }

        int field(String label, String value, int slot, boolean multiline) {
            cmd.append("#EditPanel", DIR + (multiline ? "EditMultiline.ui" : "EditField.ui"));
            cmd.set(sel(row) + " #Label.Text", label);
            cmd.set(sel(row) + " #Input.Value", value == null ? "" : value);
            return row++;
        }

        /** Text field with a "Suchen" button that opens the search list for {@code kind}. */
        int fieldPick(String label, String value, String kind) {
            cmd.append("#EditPanel", DIR + "EditFieldPick.ui");
            cmd.set(sel(row) + " #Label.Text", label);
            cmd.set(sel(row) + " #Input.Value", value == null ? "" : value);
            cmd.set(sel(row) + " #Pick.Text", lang.t("editor.search"));
            QuestBookPage.bind(events, sel(row) + " #Pick", "PickOpen", kind + ":" + row);
            return row++;
        }

        int check(String label, boolean value, int slot) {
            cmd.append("#EditPanel", DIR + "EditCheck.ui");
            cmd.set(sel(row) + " #Label.Text", label);
            cmd.set(sel(row) + " #CheckBox.Value", value);
            return row++;
        }

        void button(String text, String action, String id) {
            cmd.append("#EditPanel", DIR + "EditButton.ui");
            cmd.set(sel(row) + ".Text", text);
            QuestBookPage.bind(events, sel(row), action, id);
            row++;
        }

        void itemRow(Message text, String editAction, String deleteAction, String id) {
            cmd.append("#EditPanel", DIR + "EditItemRow.ui");
            cmd.set(sel(row) + " #Text.TextSpans", text);
            cmd.set(sel(row) + " #Edit.Text", lang.t("editor.edit"));
            QuestBookPage.bind(events, sel(row) + " #Edit", editAction, id);
            QuestBookPage.bind(events, sel(row) + " #Delete", deleteAction, id);
            row++;
        }

        /** "Übernehmen" button that sends the values of the given text rows (slot = position) and check rows. */
        void apply(String text, String action, int[] textRows, int[] boolRows) {
            cmd.append("#EditPanel", DIR + "EditButton.ui");
            cmd.set(sel(row) + ".Text", text);
            EventData data = EventData.of("Action", action).append("Id", "");
            for (int i = 0; i < textRows.length; i++) {
                data = data.append("@F" + i, sel(textRows[i]) + " #Input.Value");
            }
            for (int i = 0; i < boolRows.length; i++) {
                data = data.append("@B" + i, sel(boolRows[i]) + " #CheckBox.Value");
            }
            events.addEventBinding(CustomUIEventBindingType.Activating, sel(row), data, false);
            row++;
        }
    }
}
