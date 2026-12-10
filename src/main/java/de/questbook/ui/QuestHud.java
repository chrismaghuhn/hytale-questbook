package de.questbook.ui;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.hud.CustomUIHud;
import com.hypixel.hytale.server.core.ui.Anchor;
import com.hypixel.hytale.server.core.ui.Value;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import de.questbook.QuestManager;
import de.questbook.i18n.Lang;
import de.questbook.QuestManager.Status;
import de.questbook.api.QuestTask;
import de.questbook.data.PlayerProgress;
import de.questbook.model.Quest;

/** The pinned quests at the right edge of the screen, with live task progress. */
public final class QuestHud extends CustomUIHud {

    public static final String KEY = "Questwright_Pinned";

    private static final String FILE = "Hud/QuestBook/PinnedQuests.ui";
    private static final int WIDTH = 310;
    private static final int TOP = 220;
    private static final int RIGHT = 20;
    private static final int PADDING_V = 8;
    private static final int TITLE_H = 22;
    private static final int LINE_H = 18;
    private static final int GAP = 6;
    private static final int MAX_TASK_LINES = 4;

    private final QuestManager quests;

    public QuestHud(PlayerRef player, QuestManager quests) {
        super(player, KEY);
        this.quests = quests;
    }

    @Override
    protected void build(UICommandBuilder cmd) {
        cmd.append(FILE);
        fill(cmd);
    }

    /** Sends the current progress to the client. */
    public void refresh() {
        UICommandBuilder cmd = new UICommandBuilder();
        fill(cmd);
        update(false, cmd);
    }

    private void fill(UICommandBuilder cmd) {
        Lang l = Lang.of(getPlayerRef());
        cmd.clear("#HudList");
        PlayerProgress p = quests.progress(getPlayerRef().getUuid());
        int row = 0;
        int height = 2 * PADDING_V;
        boolean first = true;
        for (String id : p.pinned) {
            Quest q = quests.registry().quest(id);
            if (q == null) {
                continue;
            }
            Status st = quests.status(p, q);
            String sel = "#HudList[" + row++ + "]";
            cmd.append("#HudList", "Hud/QuestBook/HudTitle.ui");
            if (!first) {
                cmd.setObject(sel + ".Anchor", height(TITLE_H, GAP));
                height += GAP;
            }
            first = false;
            String color = st == Status.COMPLETED ? "#E8A93B" : st == Status.LOCKED ? "#878e9c" : "#ffffff";
            cmd.set(sel + ".TextSpans", Message.raw(q.title).color(color));
            height += TITLE_H;

            if (st == Status.COMPLETED) {
                row = line(cmd, row, l.m("hud.claim").color("#E8A93B"));
                height += LINE_H;
                continue;
            }
            if (st == Status.LOCKED) {
                row = line(cmd, row, l.m("hud.locked").color("#878e9c"));
                height += LINE_H;
                continue;
            }
            int shown = 0;
            for (int i = 0; i < q.tasks.size() && shown < MAX_TASK_LINES; i++, shown++) {
                QuestTask task = q.tasks.get(i);
                int have = quests.taskCount(p, q, i);
                int need = task.required();
                boolean done = have >= need;
                Message text = Message.raw(done ? "+ " : "- ").color(done ? "#5fbf6a" : "#96a9be")
                        .insert(task.describe(l).color(done ? "#5fbf6a" : "#d3dee3"))
                        .insert(Message.raw(need > 1 ? "  " + have + "/" + need : "").color(done ? "#5fbf6a" : "#96a9be"));
                row = line(cmd, row, text);
                height += LINE_H;
            }
            if (q.tasks.size() > MAX_TASK_LINES) {
                row = line(cmd, row, l.m("hud.more", q.tasks.size() - MAX_TASK_LINES).color("#878e9c"));
                height += LINE_H;
            }
        }
        Anchor a = new Anchor();
        a.setTop(Value.of(TOP));
        a.setRight(Value.of(RIGHT));
        a.setWidth(Value.of(WIDTH));
        a.setHeight(Value.of(height));
        cmd.setObject("#QuestHud.Anchor", a);
    }

    private static int line(UICommandBuilder cmd, int row, Message text) {
        cmd.append("#HudList", "Hud/QuestBook/HudLine.ui");
        cmd.set("#HudList[" + row + "].TextSpans", text);
        return row + 1;
    }

    private static Anchor height(int h, int top) {
        Anchor a = new Anchor();
        a.setHeight(Value.of(h));
        a.setTop(Value.of(top));
        return a;
    }
}
