package de.questbook;

import com.hypixel.hytale.protocol.packets.interface_.NotificationStyle;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.util.NotificationUtil;
import de.questbook.api.QuestEvent;
import de.questbook.i18n.Lang;
import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;
import de.questbook.data.PlayerProgress;
import de.questbook.data.PlayerProgress.QuestState;
import de.questbook.data.ProgressStore;
import de.questbook.data.QuestRegistry;
import de.questbook.data.TeamStore;
import de.questbook.model.Chapter;
import de.questbook.model.Quest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** All quest rules: unlocking, counting, handing in, finishing and rewards. */
public final class QuestManager {

    public enum Status { LOCKED, AVAILABLE, IN_PROGRESS, COMPLETED, CLAIMED }

    private static final String GOLD = "#E8A93B";

    private final QuestRegistry registry;
    private final ProgressStore store;

    public QuestManager(QuestRegistry registry, ProgressStore store) {
        this.registry = registry;
        this.store = store;
    }

    /** Max. quests a player can pin to the HUD. */
    public static final int MAX_PINNED = 3;

    private volatile Consumer<PlayerRef> changeListener = p -> { };

    /** Called (on the player's world thread) whenever a player's quest progress changed, e.g. to update the HUD. */
    public void setChangeListener(Consumer<PlayerRef> listener) {
        this.changeListener = listener == null ? p -> { } : listener;
    }

    public void notifyChanged(PlayerRef player) {
        changeListener.accept(player);
    }

    // ---------------------------------------------------------------- teams

    private volatile TeamStore teams;

    public void setTeams(TeamStore teams) {
        this.teams = teams;
    }

    public TeamStore teams() {
        return teams;
    }

    /** Saves the player's progress, shares it with the team and updates the HUDs. */
    private void changed(PlayerRef player) {
        store.save(player.getUuid());
        syncTeam(player);
        notifyChanged(player);
    }

    /**
     * Copies the shared part of the player's progress (task counts, finished quests, stages) to the teammates.
     * Rewards stay personal: every member claims for himself (except quests with "teamReward").
     */
    public void syncTeam(PlayerRef actor) {
        TeamStore t = teams;
        if (t == null) {
            return;
        }
        List<UUID> mates = t.teammates(actor.getUuid());
        if (mates.isEmpty()) {
            return;
        }
        PlayerProgress src = progress(actor.getUuid());
        for (UUID mate : mates) {
            PlayerProgress dst = progress(mate);
            List<Quest> newlyDone = new ArrayList<>();
            boolean changed = copyShared(src, dst, newlyDone);
            if (!changed) {
                continue;
            }
            store.save(mate);
            PlayerRef online = onlinePlayer(mate);
            if (online != null) {
                for (Quest q : newlyDone) {
                    online.sendMessage(Message.raw("[Team] ").color("#7fd17f")
                            .insert(Lang.of(online).m("team.questDone", q.title, actor.getUsername()).color("#ffffff")));
                }
                notifyChanged(online);
            }
        }
    }

    /** Merges the progress of all members (highest counts, all finished quests, all stages) and gives it to everyone. */
    public void mergeTeam(List<UUID> members) {
        PlayerProgress acc = new PlayerProgress();
        java.util.Set<String> allStages = new java.util.HashSet<>();
        for (UUID m : members) {
            PlayerProgress p = progress(m);
            copyShared(p, acc, new ArrayList<>());
            allStages.addAll(p.stages);
        }
        acc.stages = allStages;
        for (UUID m : members) {
            PlayerProgress p = progress(m);
            copyShared(acc, p, new ArrayList<>());
            store.save(m);
            PlayerRef online = onlinePlayer(m);
            if (online != null) {
                notifyChanged(online);
            }
        }
    }

    private boolean copyShared(PlayerProgress src, PlayerProgress dst, List<Quest> newlyDone) {
        boolean changed = false;
        for (var e : src.quests.entrySet()) {
            QuestState s = e.getValue();
            QuestState d = dst.state(e.getKey());
            for (var task : s.tasks.entrySet()) {
                if (task.getValue() > d.tasks.getOrDefault(task.getKey(), 0)) {
                    d.tasks.put(task.getKey(), task.getValue());
                    changed = true;
                }
            }
            if (s.completed && !d.completed) {
                d.completed = true;
                Quest q = registry.quest(e.getKey());
                if (q != null) {
                    if (q.rewards.isEmpty()) {
                        d.claimed = true;
                    }
                    newlyDone.add(q);
                }
                changed = true;
            }
        }
        if (!dst.stages.equals(src.stages)) {
            dst.stages = new java.util.HashSet<>(src.stages);
            changed = true;
        }
        return changed;
    }

    private static PlayerRef onlinePlayer(UUID uuid) {
        var universe = com.hypixel.hytale.server.core.universe.Universe.get();
        return universe == null ? null : universe.getPlayer(uuid);
    }

    /** Pins or unpins a quest for the HUD. Returns true if it is pinned now. The oldest pin goes when the list is full. */
    public boolean togglePin(PlayerRef player, Quest quest) {
        PlayerProgress p = progress(player.getUuid());
        boolean pinned;
        if (p.pinned.remove(quest.id)) {
            pinned = false;
        } else {
            p.pinned.add(quest.id);
            while (p.pinned.size() > MAX_PINNED) {
                p.pinned.remove(0);
            }
            pinned = true;
        }
        changed(player);
        return pinned;
    }

    public QuestRegistry registry() {
        return registry;
    }

    public ProgressStore store() {
        return store;
    }

    public PlayerProgress progress(UUID player) {
        return store.get(player);
    }

    // ---------------------------------------------------------------- state

    public boolean isChapterUnlocked(PlayerProgress p, Chapter chapter) {
        for (String stage : chapter.requiresStages) {
            if (!p.hasStage(stage)) {
                return false;
            }
        }
        for (String dep : chapter.requires) {
            if (!p.isCompleted(dep)) {
                return false;
            }
        }
        return true;
    }

    public boolean isUnlocked(PlayerProgress p, Quest quest) {
        if (quest.chapter != null && !isChapterUnlocked(p, quest.chapter)) {
            return false;
        }
        for (String dep : quest.requires) {
            if (!p.isCompleted(dep)) {
                return false;
            }
        }
        return true;
    }

    public Status status(PlayerProgress p, Quest quest) {
        if (p.isCompleted(quest.id)) {
            return p.isClaimed(quest.id) ? Status.CLAIMED : Status.COMPLETED;
        }
        if (!isUnlocked(p, quest)) {
            return Status.LOCKED;
        }
        QuestState s = p.peek(quest.id);
        boolean started = s != null && s.tasks.values().stream().anyMatch(v -> v > 0);
        return started ? Status.IN_PROGRESS : Status.AVAILABLE;
    }

    public int taskCount(PlayerProgress p, Quest quest, int index) {
        QuestTask task = quest.tasks.get(index);
        if (p.isCompleted(quest.id) && !quest.anyTask()) {
            return task.required();
        }
        return Math.min(task.required(), p.taskCount(quest.id, index));
    }

    public boolean taskDone(PlayerProgress p, Quest quest, int index) {
        return taskCount(p, quest, index) >= quest.tasks.get(index).required();
    }

    /** Label for the hand-in button, or null if nothing can be handed in right now. */
    public String submitLabel(PlayerProgress p, Quest quest) {
        String lang = p.language;
        if (p.isCompleted(quest.id) || !isUnlocked(p, quest)) {
            return null;
        }
        for (int i = 0; i < quest.tasks.size(); i++) {
            QuestTask t = quest.tasks.get(i);
            if (t.manual() && !taskDone(p, quest, i)) {
                return t.submitLabel(Lang.of(lang));
            }
        }
        return null;
    }

    public int[] chapterCounts(PlayerProgress p, Chapter chapter) {
        int done = 0;
        int claimable = 0;
        for (Quest q : chapter.quests) {
            if (p.isCompleted(q.id)) {
                done++;
                if (!p.isClaimed(q.id)) {
                    claimable++;
                }
            }
        }
        return new int[] {done, chapter.quests.size(), claimable};
    }

    // ---------------------------------------------------------------- progress

    /** Detection tasks (e.g. items carried). Call when the book opens and after clicks. */
    public void scan(TaskContext ctx) {
        PlayerProgress p = progress(ctx.player().getUuid());
        boolean changed = false;
        for (Quest quest : registry.allQuests()) {
            if (p.isCompleted(quest.id) || !isUnlocked(p, quest)) {
                continue;
            }
            for (int i = 0; i < quest.tasks.size(); i++) {
                QuestTask task = quest.tasks.get(i);
                int have = task.scan(ctx);
                if (have < 0) {
                    continue;
                }
                have = Math.min(task.required(), have);
                QuestState state = p.state(quest.id);
                if (have > state.tasks.getOrDefault(i, 0)) {
                    state.tasks.put(i, have);
                    changed = true;
                }
            }
            changed |= checkComplete(ctx.player(), p, quest);
        }
        if (changed) {
            changed(ctx.player());
        }
    }

    /** A game event (block broken, item crafted, ...) for one player. */
    public void onEvent(PlayerRef player, QuestEvent event) {
        if (event.id() == null || event.amount() <= 0) {
            return;
        }
        PlayerProgress p = progress(player.getUuid());
        boolean changed = false;
        for (Quest quest : registry.allQuests()) {
            if (p.isCompleted(quest.id) || !isUnlocked(p, quest)) {
                continue;
            }
            for (int i = 0; i < quest.tasks.size(); i++) {
                QuestTask task = quest.tasks.get(i);
                int add = task.onEvent(event);
                if (add <= 0) {
                    continue;
                }
                QuestState state = p.state(quest.id);
                int before = state.tasks.getOrDefault(i, 0);
                if (before < task.required()) {
                    state.tasks.put(i, Math.min(task.required(), before + add));
                    changed = true;
                }
            }
            changed |= checkComplete(player, p, quest);
        }
        if (changed) {
            changed(player);
        }
    }

    /** Button "Abgeben"/"Abhaken". */
    public void submit(TaskContext ctx, Quest quest) {
        PlayerProgress p = progress(ctx.player().getUuid());
        if (p.isCompleted(quest.id) || !isUnlocked(p, quest)) {
            return;
        }
        QuestState state = p.state(quest.id);
        for (int i = 0; i < quest.tasks.size(); i++) {
            QuestTask task = quest.tasks.get(i);
            int current = state.tasks.getOrDefault(i, 0);
            if (!task.manual() || current >= task.required()) {
                continue;
            }
            int added = task.submit(ctx, task.required() - current);
            if (added > 0) {
                state.tasks.put(i, Math.min(task.required(), current + added));
            }
        }
        checkComplete(ctx.player(), p, quest);
        changed(ctx.player());
        scan(ctx);
    }

    /** Admin: finish a quest right away (rewards still have to be claimed). */
    public boolean forceComplete(PlayerRef player, Quest quest) {
        PlayerProgress p = progress(player.getUuid());
        if (p.isCompleted(quest.id)) {
            return false;
        }
        QuestState state = p.state(quest.id);
        for (int i = 0; i < quest.tasks.size(); i++) {
            state.tasks.put(i, quest.tasks.get(i).required());
        }
        markComplete(player, p, quest);
        changed(player);
        return true;
    }

    private boolean checkComplete(PlayerRef player, PlayerProgress p, Quest quest) {
        if (p.isCompleted(quest.id) || !isUnlocked(p, quest)) {
            return false;
        }
        boolean any = false;
        boolean all = true;
        for (int i = 0; i < quest.tasks.size(); i++) {
            if (p.taskCount(quest.id, i) >= quest.tasks.get(i).required()) {
                any = true;
            } else {
                all = false;
            }
        }
        boolean done = quest.anyTask() ? any : all;
        if (!done) {
            return false;
        }
        markComplete(player, p, quest);
        return true;
    }

    private void markComplete(PlayerRef player, PlayerProgress p, Quest quest) {
        QuestState state = p.state(quest.id);
        state.completed = true;
        if (quest.rewards.isEmpty()) {
            state.claimed = true;
        }
        Lang l = Lang.of(player);
        Message sub = Message.raw(quest.rewards.isEmpty() ? quest.title : l.t("quest.doneClaimHint", quest.title));
        NotificationUtil.sendNotification(player.getPacketHandler(),
                l.m("quest.doneTitle").color(GOLD), sub, NotificationStyle.Success);
        player.sendMessage(Message.raw("[Quest] ").color(GOLD).insert(l.m("quest.done", quest.title).color("#ffffff")));
        for (Quest next : registry.allQuests()) {
            if (next.requires.contains(quest.id) && !p.isCompleted(next.id) && isUnlocked(p, next)) {
                player.sendMessage(Message.raw("[Quest] ").color(GOLD)
                        .insert(l.m("quest.unlocked", next.title).color("#96b8e0")));
            }
        }
        for (Chapter c : registry.chapters()) {
            if (c.requires.contains(quest.id) && isChapterUnlocked(p, c)) {
                player.sendMessage(Message.raw("[Quest] ").color(GOLD)
                        .insert(l.m("chapter.unlocked", c.title).color("#96b8e0")));
            }
        }
    }

    // ---------------------------------------------------------------- stages

    /** Sets or removes a stage. Use on the player's world thread. Opens chapters and finishes stage tasks. */
    public void setStage(TaskContext ctx, String stage, boolean on) {
        PlayerProgress p = progress(ctx.player().getUuid());
        List<Chapter> lockedBefore = new ArrayList<>();
        for (Chapter c : registry.chapters()) {
            if (!isChapterUnlocked(p, c)) {
                lockedBefore.add(c);
            }
        }
        boolean changed = on ? p.stages.add(stage) : p.stages.remove(stage);
        if (!changed) {
            return;
        }
        changed(ctx.player());
        for (Chapter c : lockedBefore) {
            if (isChapterUnlocked(p, c)) {
                ctx.player().sendMessage(Message.raw("[Quest] ").color(GOLD)
                        .insert(Lang.of(ctx.player()).m("chapter.unlocked", c.title).color("#96b8e0")));
            }
        }
        scan(ctx);
    }

    // ---------------------------------------------------------------- rewards

    /**
     * Button "Belohnung abholen". {@code choices} maps reward index -> picked option (for "choice" rewards).
     * Returns an error text for the player, or null on success.
     */
    public String claim(TaskContext ctx, Quest quest, Map<Integer, Integer> choices) {
        PlayerProgress p = progress(ctx.player().getUuid());
        if (!p.isCompleted(quest.id)) {
            return Lang.of(ctx.player()).t("claim.notDone");
        }
        if (p.isClaimed(quest.id)) {
            return Lang.of(ctx.player()).t("claim.already");
        }
        QuestState state = p.state(quest.id);
        List<ItemStack> items = new ArrayList<>();
        boolean rolledNow = false;
        for (int i = 0; i < quest.rewards.size(); i++) {
            QuestReward r = quest.rewards.get(i);
            int choice = choices == null ? -1 : choices.getOrDefault(i, -1);
            if (r.isChoice() && (choice < 0 || choice >= r.options(Lang.byDefault()).size())) {
                return Lang.of(ctx.player()).t("claim.chooseFirst", quest.title);
            }
            if (r.random()) {
                List<String> saved = state.rolled.get(i);
                if (saved == null) {
                    saved = encode(r.items(ctx, choice));
                    state.rolled.put(i, saved);
                    rolledNow = true;
                }
                items.addAll(decode(saved));
            } else {
                items.addAll(r.items(ctx, choice));
            }
        }
        if (rolledNow) {
            store.save(ctx.player().getUuid()); // a full inventory must not allow re-rolling
        }
        if (!items.isEmpty()) {
            CombinedItemContainer inv = ctx.inventory();
            if (inv == null || !inv.canAddItemStacks(items)) {
                return Lang.of(ctx.player()).t("claim.noSpace");
            }
        }
        // Mark and save first, so a double click or crash can never pay out twice.
        state.claimed = true;
        state.rolled.clear();
        p.pinned.remove(quest.id);
        changed(ctx.player());
        if (quest.teamReward && teams != null) {
            for (UUID mate : teams.teammates(ctx.player().getUuid())) {
                PlayerProgress mp = progress(mate);
                QuestState ms = mp.state(quest.id);
                if (!ms.claimed) {
                    ms.claimed = true;
                    ms.rolled.clear();
                    mp.pinned.remove(quest.id);
                    store.save(mate);
                    PlayerRef online = onlinePlayer(mate);
                    if (online != null) {
                        online.sendMessage(Message.raw("[Team] ").color("#7fd17f").insert(Lang.of(online)
                                .m("team.rewardClaimed", ctx.player().getUsername(), quest.title).color("#ffffff")));
                        notifyChanged(online);
                    }
                }
            }
        }
        for (ItemStack stack : items) {
            Player.giveItem(stack, ctx.ref(), ctx.accessor());
        }
        for (QuestReward r : quest.rewards) {
            r.grant(ctx);
        }
        Message msg = Message.raw("[Quest] ").color(GOLD).insert(Lang.of(ctx.player()).m("claim.received").color("#7fd17f"));
        for (int i = 0; i < items.size(); i++) {
            ItemStack it = items.get(i);
            msg = msg.insert(Message.raw((i > 0 ? ", " : "") + it.getQuantity() + "x ").color("#7fd17f"))
                    .insert(Texts.itemName(it.getItemId()).color("#7fd17f"));
        }
        if (items.isEmpty()) {
            msg = msg.insert(Message.raw(quest.title).color("#7fd17f"));
        }
        ctx.player().sendMessage(msg);
        return null;
    }

    /** Claims every finished quest without a choice. Stops at the first problem (e.g. full inventory). */
    public int claimAll(TaskContext ctx) {
        PlayerProgress p = progress(ctx.player().getUuid());
        int n = 0;
        int skipped = 0;
        for (Quest q : registry.allQuests()) {
            if (!p.isCompleted(q.id) || p.isClaimed(q.id)) {
                continue;
            }
            if (q.rewards.stream().anyMatch(QuestReward::isChoice)) {
                skipped++;
                continue;
            }
            String error = claim(ctx, q, Map.of());
            if (error != null) {
                ctx.player().sendMessage(Message.raw(error).color("#ff7070"));
                break;
            }
            n++;
        }
        if (skipped > 0) {
            ctx.player().sendMessage(Lang.of(ctx.player()).m("claim.skippedChoices", skipped).color(GOLD));
        }
        return n;
    }

    private static List<String> encode(List<ItemStack> items) {
        List<String> out = new ArrayList<>();
        for (ItemStack it : items) {
            out.add(it.getItemId() + ":" + it.getQuantity());
        }
        return out;
    }

    private static List<ItemStack> decode(List<String> saved) {
        List<ItemStack> out = new ArrayList<>();
        for (String s : saved) {
            int cut = s.lastIndexOf(':');
            if (cut <= 0) {
                continue;
            }
            try {
                out.add(new ItemStack(s.substring(0, cut), Integer.parseInt(s.substring(cut + 1))));
            } catch (RuntimeException ignored) {
                // broken entry: skip
            }
        }
        return out;
    }
}
