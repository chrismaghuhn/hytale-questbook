package de.questbook.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.Anchor;
import com.hypixel.hytale.server.core.ui.Value;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.QuestManager.Status;
import de.questbook.api.QuestReward;
import de.questbook.api.QuestTask;
import de.questbook.api.RewardOption;
import de.questbook.api.TaskContext;
import de.questbook.data.PlayerProgress;
import de.questbook.i18n.Lang;
import de.questbook.model.Chapter;
import de.questbook.model.ChapterGroup;
import de.questbook.model.Quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The quest book: chapter list, a pannable/zoomable quest tree and the details of the selected quest.
 */
public final class QuestBookPage extends InteractiveCustomUIPage<QuestBookPage.Data> {

    private static final String DIR = "Pages/QuestBook/";

    /**
     * Window sizes for the "Größe" button: name, canvas width, canvas height.
     * The server cannot know the player's screen, so the player picks the biggest size that fits.
     * Window = canvas + side panels (WINDOW_EXTRA_W / WINDOW_EXTRA_H), matching QuestBook.ui.
     */
    static final Object[][] SIZES = {
            {"size.small", 610, 540},
            {"size.medium", 790, 620},
            {"size.large", 950, 700},
            {"size.huge", 1180, 830},
    };
    private static final int WINDOW_EXTRA_W = 654;
    private static final int WINDOW_EXTRA_H = 190;
    private static final int FIT_MARGIN = 30;
    private static final double FIT_MAX_SCALE = 1.5;
    private static final double MIN_SCALE = 0.4;
    private static final double MAX_SCALE = 2.0;
    private static final double ZOOM_STEP = 1.25;
    private static final int CELL = 72;
    private static final int NODE = 44;
    private static final int TASK_BAR_W = 160;

    private static final String GOLD = "#E8A93B";
    private static final String LINE_DONE = "#E8A93B(0.85)";
    private static final String LINE_OPEN = "#3d4a5c";

    private final QuestManager quests;

    String chapterId;
    String questId;
    int panX;
    int panY;
    private double scale = 1.0;
    /** Grid point shown in the middle of the canvas (set when a chapter is opened, so editing does not shift the view). */
    double viewCx;
    double viewCy;
    private boolean editMode;
    private final QuestEditor editor;
    private final IdPicker picker;
    private int sizeIndex;
    int canvasW;
    int canvasH;
    /** Reward index -> picked option, for "choice" rewards of the selected quest. */
    private final Map<Integer, Integer> choices = new HashMap<>();
    /** Current search text (lower case); empty = show the tree. */
    private String search = "";
    private static final int SEARCH_MIN = 2;
    private static final int SEARCH_MAX_RESULTS = 40;

    public QuestBookPage(PlayerRef player, QuestManager quests, String chapterId, String questId) {
        this(player, quests, chapterId, questId, false);
    }

    /** {@code editMode}: open the in-game editor (admins, via /questadmin edit). */
    public QuestBookPage(PlayerRef player, QuestManager quests, String chapterId, String questId, boolean editMode) {
        super(player, CustomPageLifetime.CanDismiss, Data.CODEC);
        this.quests = quests;
        this.chapterId = chapterId;
        this.questId = questId;
        this.editMode = editMode;
        this.editor = new QuestEditor(this, quests);
        this.picker = new IdPicker(quests, this::lang);
    }

    PlayerRef player() {
        return playerRef;
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    public void build(Ref<EntityStore> ref, UICommandBuilder cmd, UIEventBuilder events, Store<EntityStore> store) {
        quests.scan(new TaskContext(ref, store, playerRef));
        cmd.append(DIR + "QuestBook.ui");
        cmd.set("#PageTitle.Text", bookTitle());

        bind(events, "#CloseButton", "Close", "");
        bind(events, "#ClaimAllButton", "ClaimAll", "");
        bindSlider(events, "#ZoomSlider", "ZoomTo");
        bindSlider(events, "#PanXSlider", "PanX");
        bindSlider(events, "#PanYSlider", "PanY");
        bind(events, "#ZoomIn", "Zoom", "in");
        bind(events, "#ZoomOut", "Zoom", "out");
        bind(events, "#CenterView", "Center", "");
        bind(events, "#SubmitButton", "Submit", "");
        bind(events, "#ClaimButton", "Claim", "");
        bind(events, "#SizeButton", "Size", "");
        bind(events, "#PinButton", "Pin", "");
        bind(events, "#LangButton", "Lang", "");
        applyStaticTexts(cmd);
        bind(events, "#EdNewChapter", "ENewChapter", "");
        bind(events, "#EdNewQuest", "ENewQuest", "");
        bind(events, "#EdExit", "EExit", "");
        bind(events, "#PickerClose", "PickClose", "");
        events.addEventBinding(CustomUIEventBindingType.ValueChanged, "#PickerInput",
                EventData.of("Action", "PickSearch").append("@PickerQuery", "#PickerInput.Value"), false);
        events.addEventBinding(CustomUIEventBindingType.ValueChanged, "#SearchInput",
                EventData.of("@SearchQuery", "#SearchInput.Value"), false);

        PlayerProgress p = quests.progress(playerRef.getUuid());
        applySize(cmd, p.bookSize);
        if (chapter() == null || (!editMode && !quests.isChapterUnlocked(p, chapter()))) {
            chapterId = editMode && !quests.registry().chapters().isEmpty() && chapter() == null
                    ? quests.registry().chapters().get(0).id : pickStartChapter(p);
        }
        if (editMode) {
            cmd.set("#PageTitle.Text", quests.registry().data().title + " - " + lang().t("editor.titleSuffix"));
        }
        fitView();
        render(cmd, events, p, true);
        syncSliders(cmd, "");
    }

    @Override
    public void handleDataEvent(Ref<EntityStore> ref, Store<EntityStore> store, Data data) {
        TaskContext ctx = new TaskContext(ref, store, playerRef);
        String action = data.action == null ? "" : data.action;
        if (action.isEmpty() && data.searchQuery != null) {
            search = data.searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
            UICommandBuilder cmd = new UICommandBuilder();
            UIEventBuilder events = new UIEventBuilder();
            renderTree(cmd, events, quests.progress(playerRef.getUuid()));
            sendUpdate(cmd, events, false);
            return;
        }
        String id = data.id == null ? "" : data.id;
        if (action.startsWith("Pick") && editMode) {
            UICommandBuilder cmd = new UICommandBuilder();
            UIEventBuilder events = new UIEventBuilder();
            switch (action) {
                case "PickOpen" -> {
                    int cut = id.lastIndexOf(':');
                    if (cut > 0) {
                        try {
                            picker.open(cmd, events, id.substring(0, cut), Integer.parseInt(id.substring(cut + 1)),
                                    playerRef.getLanguage());
                        } catch (NumberFormatException ignored) {
                            return;
                        }
                    }
                }
                case "PickSearch" -> picker.search(cmd, events, data.pickerQuery);
                case "PickSelect" -> picker.select(cmd, id);
                default -> picker.close(cmd);
            }
            sendUpdate(cmd, events, false);
            return;
        }
        boolean all = false;

        switch (action) {
            case "Close" -> {
                close();
                return;
            }
            case "Chapter" -> {
                PlayerProgress p = quests.progress(playerRef.getUuid());
                Chapter c = quests.registry().chapter(id);
                if (c != null && (editMode || quests.isChapterUnlocked(p, c))) {
                    chapterId = id;
                    questId = null;
                    choices.clear();
                    editor.target = null;
                    editor.mode = QuestEditor.Mode.SELECT;
                    fitView();
                } else if (c != null) {
                    playerRef.sendMessage(lang().m("chapter.locked").color("#ff7070"));
                }
                all = true;
            }
            case "Quest" -> {
                if (editMode && editor.onQuestClicked(id)) {
                    all = true;
                    break;
                }
                if (!id.equals(questId)) {
                    choices.clear();
                }
                questId = id;
            }
            case "EExit" -> {
                editMode = false;
                editor.mode = QuestEditor.Mode.SELECT;
                cmd0Title = true;
                all = true;
            }
            case "Choice" -> {
                String[] parts = id.split(":");
                if (parts.length == 2) {
                    try {
                        choices.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                    } catch (NumberFormatException ignored) {
                        // bad data from the client: ignore
                    }
                }
            }
            case "Zoom" -> setScale("in".equals(id) ? scale * ZOOM_STEP : scale / ZOOM_STEP);
            case "ZoomTo" -> {
                if (data.value != null) {
                    setScale(data.value / 100.0);
                }
            }
            case "PanX" -> {
                if (data.value != null) {
                    panX = (int) Math.round(-data.value / 100.0 * panRange(true));
                }
            }
            case "PanY" -> {
                if (data.value != null) {
                    panY = (int) Math.round(-data.value / 100.0 * panRange(false));
                }
            }
            case "Focus" -> {
                Quest q = quests.registry().quest(id);
                if (q != null) {
                    questId = id;
                    choices.clear();
                    setScale(Math.max(scale, Math.min(MAX_SCALE, scale * 1.5)));
                    centerOn(q);
                }
            }
            case "CenterOn" -> {
                Quest q = quests.registry().quest(id);
                if (q != null) {
                    centerOn(q);
                }
            }
            case "Center" -> fitView();
            case "Lang" -> {
                PlayerProgress lp = quests.progress(playerRef.getUuid());
                lp.language = Lang.DE.equals(lang().code()) ? Lang.EN : Lang.DE;
                quests.store().save(playerRef.getUuid());
                quests.notifyChanged(playerRef);
                cmd0Title = true;
                all = true;
            }
            case "Goto" -> {
                Quest target = quests.registry().quest(id);
                if (target != null && target.chapter != null) {
                    chapterId = target.chapter.id;
                    questId = target.id;
                    choices.clear();
                    search = "";
                    fitView();
                }
                all = true;
            }
            case "Pin" -> {
                Quest q = quests.registry().quest(questId);
                if (q != null) {
                    boolean pinned = quests.togglePin(playerRef, q);
                    playerRef.sendMessage((pinned ? lang().m("pin.pinned", q.title, QuestManager.MAX_PINNED)
                            : lang().m("pin.unpinned", q.title)).color("#96a9be"));
                }
            }
            case "Size" -> {
                PlayerProgress p = quests.progress(playerRef.getUuid());
                p.bookSize = (sizeIndex + 1) % SIZES.length;
                quests.store().save(playerRef.getUuid());
                UICommandBuilder cmd = new UICommandBuilder();
                UIEventBuilder events = new UIEventBuilder();
                applySize(cmd, p.bookSize);
                fitView();
                render(cmd, events, p, false);
                syncSliders(cmd, "");
                sendUpdate(cmd, events, false);
                return;
            }
            case "Submit" -> {
                Quest q = quests.registry().quest(questId);
                if (q != null) {
                    quests.submit(ctx, q);
                }
                all = true;
            }
            case "Claim" -> {
                Quest q = quests.registry().quest(questId);
                if (q != null) {
                    String error = quests.claim(ctx, q, choices);
                    if (error == null) {
                        choices.clear();
                    }
                    if (error != null) {
                        playerRef.sendMessage(Message.raw(error).color("#ff7070"));
                    }
                }
                all = true;
            }
            case "ClaimAll" -> {
                int n = quests.claimAll(ctx);
                if (n == 0) {
                    playerRef.sendMessage(lang().m("claim.nothing").color("#96a9be"));
                }
                all = true;
            }
            default -> {
                if (editMode && action.startsWith("E") && editor.handle(action, id, data)) {
                    all = true;
                    break;
                }
                return;
            }
        }

        UICommandBuilder cmd = new UICommandBuilder();
        if (cmd0Title) {
            cmd.set("#PageTitle.Text", editMode ? quests.registry().data().title + " - " + lang().t("editor.titleSuffix") : bookTitle());
            applyStaticTexts(cmd);
            cmd0Title = false;
        }
        UIEventBuilder events = new UIEventBuilder();
        render(cmd, events, quests.progress(playerRef.getUuid()), all);
        syncSliders(cmd, action);
        if ("Goto".equals(action)) {
            cmd.set("#SearchInput.Value", "");
        }
        sendUpdate(cmd, events, false);
    }

    // ---------------------------------------------------------------- rendering

    private boolean cmd0Title;

    private void render(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p, boolean chapters) {
        if (picker.isOpen() || !editMode) {
            picker.close(cmd); // the form is rebuilt, so the row the list belonged to is gone
        }
        cmd.set("#ViewPanel.Visible", !editMode);
        cmd.set("#EditPanel.Visible", editMode);
        cmd.set("#EditTools.Visible", editMode);
        cmd.set("#ClaimAllButton.Visible", !editMode);
        if (chapters) {
            renderChapters(cmd, events, p);
        }
        renderTree(cmd, events, p);
        if (editMode) {
            editor.renderPanel(cmd, events);
        } else {
            cmd.clear("#EditPanel");
            renderDetails(cmd, events, p);
        }
    }

    private void renderChapters(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p) {
        cmd.clear("#ChapterList");
        int i = 0;
        for (ChapterGroup group : quests.registry().groups()) {
            if (group.chapters.isEmpty()) {
                continue;
            }
            if (group.title != null && !group.title.isBlank()) {
                cmd.append("#ChapterList", DIR + "GroupHeader.ui");
                cmd.set("#ChapterList[" + i + "].Text", group.title);
                i++;
            }
            for (Chapter c : group.chapters) {
                if (c.id == null) {
                    continue;
                }
                String sel = "#ChapterList[" + i + "]";
                cmd.append("#ChapterList", DIR + "ChapterButton.ui");
                boolean open = editMode || quests.isChapterUnlocked(p, c);
                int[] counts = quests.chapterCounts(p, c);
                cmd.set(sel + " #Name.TextSpans", Message.raw(c.title).color(open ? "#d3dee3" : "#5a6a7a"));
                String count = counts[2] > 0 ? "! " + counts[0] + "/" + counts[1] : counts[0] + "/" + counts[1];
                cmd.set(sel + " #Count.TextSpans", Message.raw(count).color(!open ? "#5a6a7a" : counts[2] > 0 ? GOLD : "#96a9be"));
                if (!open) {
                    cmd.set(sel + ".TooltipText", lang().t("status.locked"));
                }
                cmd.set(sel + " #Accent.Visible", c.id.equals(chapterId));
                if (c.icon != null && !c.icon.isBlank()) {
                    cmd.set(sel + " #Icon.ItemId", c.icon);
                } else {
                    cmd.set(sel + " #IconBox.Visible", false);
                }
                bind(events, sel, "Chapter", c.id);
                i++;
            }
        }
    }

    private void renderTree(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p) {
        renderTreeInner(cmd, events, p);
        if (editMode && search.length() < SEARCH_MIN) {
            editor.renderPlaceGrid(cmd, events, CELL * scale);
            cmd.set("#ChapterDescription.Text", editor.modeHint());
        } else {
            cmd.clear("#PlaceGrid");
        }
    }

    private void renderTreeInner(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p) {
        cmd.clear("#Lines");
        cmd.clear("#Nodes");
        cmd.clear("#SearchResults");
        boolean searching = search.length() >= SEARCH_MIN;
        cmd.set("#SearchResults.Visible", searching);
        if (searching) {
            renderSearch(cmd, events, p);
            return;
        }
        Chapter chapter = chapter();
        if (chapter == null) {
            cmd.set("#ChapterTitle.Text", "");
            cmd.set("#ChapterDescription.Text", "");
            cmd.set("#CanvasHint.Text", lang().t("tree.noQuests"));
            return;
        }
        cmd.set("#ChapterTitle.Text", chapter.title);
        cmd.set("#ChapterDescription.Text", chapter.description);
        cmd.set("#CanvasHint.Text", chapter.quests.isEmpty() ? lang().t("tree.emptyChapter") : "");

        double cell = CELL * scale;
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Quest q : chapter.quests) {
            minX = Math.min(minX, q.x);
            maxX = Math.max(maxX, q.x);
            minY = Math.min(minY, q.y);
            maxY = Math.max(maxY, q.y);
        }
        double cx = viewCx;
        double cy = viewCy;

        Map<String, int[]> centers = new HashMap<>();
        for (Quest q : chapter.quests) {
            int sx = (int) Math.round(canvasW / 2.0 + (q.x - cx) * cell + panX);
            int sy = (int) Math.round(canvasH / 2.0 + (q.y - cy) * cell + panY);
            centers.put(q.id, new int[] {sx, sy});
        }

        // Lines first, so the nodes are drawn on top.
        int thickness = Math.max(2, (int) Math.round(3 * scale));
        for (Quest q : chapter.quests) {
            int[] b = centers.get(q.id);
            for (String dep : q.requires) {
                int[] a = centers.get(dep);
                if (a == null) {
                    continue; // dependency in another chapter: shown in the details instead
                }
                String color = p.isCompleted(dep) ? LINE_DONE : LINE_OPEN;
                drawConnector(cmd, a, b, thickness, color);
            }
        }

        int n = 0;
        for (Quest q : chapter.quests) {
            int[] c = centers.get(q.id);
            int size = (int) Math.round(NODE * scale * Math.max(0.5, Math.min(3.0, q.size)));
            int left = c[0] - size / 2;
            int top = c[1] - size / 2;
            if (left < 0 || top < 0 || left + size > canvasW || top + size > canvasH) {
                continue; // outside the visible part of the canvas
            }
            String sel = "#Nodes[" + n + "]";
            cmd.append("#Nodes", DIR + "QuestNode.ui");
            cmd.setObject(sel + ".Anchor", anchor(left, top, size, size));
            Status st = quests.status(p, q);
            cmd.set(sel + " #FrameLocked.Visible", st == Status.LOCKED);
            cmd.set(sel + " #FrameAvailable.Visible", st == Status.AVAILABLE);
            cmd.set(sel + " #FrameProgress.Visible", st == Status.IN_PROGRESS);
            cmd.set(sel + " #FrameCompleted.Visible", st == Status.COMPLETED);
            cmd.set(sel + " #FrameClaimed.Visible", st == Status.CLAIMED);
            cmd.set(sel + " #LockShade.Visible", st == Status.LOCKED);
            cmd.set(sel + " #ClaimBadge.Visible", st == Status.COMPLETED);
            cmd.set(sel + " #Selected.Visible", q.id.equals(questId));
            String icon = questIcon(q);
            if (icon != null) {
                cmd.set(sel + " #Icon.ItemId", icon);
            } else {
                cmd.set(sel + " #Icon.Visible", false);
            }
            cmd.set(sel + ".TooltipText", q.title + " (" + statusText(lang(), st) + ")");
            bind(events, sel, "Quest", q.id);
            events.addEventBinding(CustomUIEventBindingType.DoubleClicking, sel,
                    EventData.of("Action", "Focus").append("Id", q.id), false);
            events.addEventBinding(CustomUIEventBindingType.RightClicking, sel,
                    EventData.of("Action", "CenterOn").append("Id", q.id), false);
            n++;
        }
    }

    /** Elbow line from a to b made of up to three straight pieces. */
    private void drawConnector(UICommandBuilder cmd, int[] a, int[] b, int t, String color) {
        int dx = b[0] - a[0];
        int dy = b[1] - a[1];
        if (Math.abs(dx) >= Math.abs(dy)) {
            int mx = a[0] + dx / 2;
            hLine(cmd, a[0], mx, a[1], t, color);
            vLine(cmd, mx, a[1], b[1], t, color);
            hLine(cmd, mx, b[0], b[1], t, color);
        } else {
            int my = a[1] + dy / 2;
            vLine(cmd, a[0], a[1], my, t, color);
            hLine(cmd, a[0], b[0], my, t, color);
            vLine(cmd, b[0], my, b[1], t, color);
        }
    }

    private void hLine(UICommandBuilder cmd, int x1, int x2, int y, int t, String color) {
        rect(cmd, Math.min(x1, x2), y - t / 2, Math.abs(x2 - x1) + t, t, color);
    }

    private void vLine(UICommandBuilder cmd, int x, int y1, int y2, int t, String color) {
        rect(cmd, x - t / 2, Math.min(y1, y2), t, Math.abs(y2 - y1) + t, color);
    }

    /** Adds a colored rectangle, cut to the canvas. */
    private void rect(UICommandBuilder cmd, int x, int y, int w, int h, String color) {
        int x1 = Math.max(0, x);
        int y1 = Math.max(0, y);
        int x2 = Math.min(canvasW, x + w);
        int y2 = Math.min(canvasH, y + h);
        if (x2 <= x1 || y2 <= y1) {
            return;
        }
        cmd.appendInline("#Lines", "Group { Anchor: (Left: " + x1 + ", Top: " + y1 + ", Width: " + (x2 - x1)
                + ", Height: " + (y2 - y1) + "); Background: " + color + "; }");
    }

    /** Search results instead of the tree: quests of open chapters whose text contains every search word. */
    private void renderSearch(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p) {
        cmd.set("#ChapterTitle.Text", lang().t("search.title", search));
        cmd.set("#ChapterDescription.Text", lang().t("search.hint"));
        String[] words = search.split("\\s+");
        int n = 0;
        int hidden = 0;
        for (Chapter c : quests.registry().chapters()) {
            boolean open = quests.isChapterUnlocked(p, c);
            for (Quest q : c.quests) {
                boolean hit = true;
                for (String w : words) {
                    if (!q.searchText.contains(w)) {
                        hit = false;
                        break;
                    }
                }
                if (!hit) {
                    continue;
                }
                if (!open) {
                    hidden++; // no spoilers from locked chapters
                    continue;
                }
                if (n >= SEARCH_MAX_RESULTS) {
                    continue;
                }
                String sel = "#SearchResults[" + n++ + "]";
                cmd.append("#SearchResults", DIR + "SearchRow.ui");
                Status st = quests.status(p, q);
                cmd.set(sel + " #Title.Text", q.title);
                cmd.set(sel + " #Sub.TextSpans", Message.raw(c.title + "  ·  ").color("#96a9be")
                        .insert(Message.raw(statusText(lang(), st)).color(statusColor(st))));
                String icon = questIcon(q);
                if (icon != null) {
                    cmd.set(sel + " #Icon.ItemId", icon);
                } else {
                    cmd.set(sel + " #IconBox.Visible", false);
                }
                bind(events, sel, "Goto", q.id);
            }
        }
        String hint = n == 0 ? lang().t("search.none") : "";
        if (hidden > 0) {
            hint = (hint.isEmpty() ? "" : hint + " ") + lang().t("search.hidden", hidden);
        }
        cmd.set("#CanvasHint.Text", n == 0 ? hint : "");
        if (n > 0 && hidden > 0) {
            cmd.set("#ChapterDescription.Text", hint);
        }
    }

    private void renderDetails(UICommandBuilder cmd, UIEventBuilder events, PlayerProgress p) {
        cmd.clear("#TaskList");
        cmd.clear("#RewardList");
        Quest q = quests.registry().quest(questId);
        if (q == null || q.chapter == null || !q.chapter.id.equals(chapterId)) {
            questId = null;
            cmd.set("#DetailTitle.Text", lang().t("detail.none"));
            cmd.set("#DetailStatus.TextSpans", lang().m("detail.noneHint").color("#96a9be"));
            cmd.set("#DetailDescription.Text", lang().t("detail.legend"));
            cmd.set("#DetailIconBox.Visible", false);
            cmd.set("#TasksHeader.Visible", false);
            cmd.set("#RewardsHeader.Visible", false);
            cmd.set("#SubmitButton.Visible", false);
            cmd.set("#PinButton.Visible", false);
            cmd.set("#ClaimButton.Visible", false);
            return;
        }
        Status st = quests.status(p, q);
        cmd.set("#DetailTitle.Text", q.title);
        cmd.set("#DetailStatus.TextSpans", Message.raw(statusText(lang(), st)).color(statusColor(st)));
        String icon = questIcon(q);
        cmd.set("#DetailIconBox.Visible", icon != null);
        if (icon != null) {
            cmd.set("#DetailIcon.ItemId", icon);
        }
        String description = q.description;
        if (st == Status.LOCKED) {
            description = (description.isBlank() ? "" : description + "\n\n") + lang().t("detail.requires", missingRequirements(p, q));
        }
        cmd.set("#DetailDescription.Text", description);

        cmd.set("#TasksHeader.Visible", !q.tasks.isEmpty());
        cmd.set("#TasksHeader.Text", lang().t(q.anyTask() && q.tasks.size() > 1 ? "detail.tasksAny" : "detail.tasks"));
        for (int i = 0; i < q.tasks.size(); i++) {
            QuestTask task = q.tasks.get(i);
            String sel = "#TaskList[" + i + "]";
            cmd.append("#TaskList", DIR + "TaskRow.ui");
            int have = quests.taskCount(p, q, i);
            int need = task.required();
            boolean done = have >= need;
            cmd.set(sel + " #Text.TextSpans", task.describe(lang()));
            cmd.set(sel + " #Count.TextSpans", Message.raw(have + " / " + need).color(done ? "#5fbf6a" : "#96a9be"));
            cmd.set(sel + " #BarDone.Visible", done);
            cmd.setObject(sel + " #BarFill.Anchor", anchor(0, 0, (int) Math.round(TASK_BAR_W * Math.min(1.0, have / (double) need)), 8));
            String ti = task.iconItem();
            if (ti != null) {
                cmd.set(sel + " #Icon.ItemId", ti);
            } else {
                cmd.set(sel + " #IconBox.Visible", false);
            }
        }

        cmd.set("#RewardsHeader.Visible", !q.rewards.isEmpty());
        cmd.set("#RewardsHeader.Text", lang().t(q.teamReward ? "detail.rewardsTeam" : "detail.rewards"));
        boolean claimable = st == Status.COMPLETED;
        boolean missingChoice = false;
        int row = 0;
        for (int i = 0; i < q.rewards.size(); i++) {
            QuestReward reward = q.rewards.get(i);
            String sel = "#RewardList[" + row++ + "]";
            cmd.append("#RewardList", DIR + "RewardRow.ui");
            cmd.set(sel + " #Text.TextSpans", reward.describe(lang()));
            String ri = reward.isChoice() ? null : reward.iconItem();
            if (ri != null) {
                cmd.set(sel + " #Icon.ItemId", ri);
            } else {
                cmd.set(sel + " #IconBox.Visible", false);
            }
            List<RewardOption> options = reward.options(lang());
            int picked = choices.getOrDefault(i, -1);
            if (reward.isChoice() && (picked < 0 || picked >= options.size())) {
                missingChoice = true;
            }
            for (int o = 0; o < options.size(); o++) {
                RewardOption option = options.get(o);
                String osel = "#RewardList[" + row++ + "]";
                cmd.append("#RewardList", DIR + "OptionRow.ui");
                cmd.set(osel + " #Text.TextSpans", option.text());
                if (option.iconItem() != null) {
                    cmd.set(osel + " #Icon.ItemId", option.iconItem());
                } else {
                    cmd.set(osel + " #IconBox.Visible", false);
                }
                boolean choice = reward.isChoice();
                cmd.set(osel + " #Radio.Visible", choice);
                cmd.set(osel + " #RadioOn.Visible", choice && o == picked);
                cmd.set(osel + " #Selected.Visible", choice && o == picked);
                if (choice) {
                    bind(events, osel, "Choice", i + ":" + o);
                }
            }
        }

        boolean pinned = p.pinned.contains(q.id);
        cmd.set("#PinButton.Visible", st != Status.CLAIMED);
        cmd.set("#PinButton.Text", lang().t(pinned ? "detail.unpin" : "detail.pin"));

        String submit = quests.submitLabel(p, q);
        cmd.set("#SubmitButton.Visible", submit != null);
        if (submit != null) {
            cmd.set("#SubmitButton.Text", submit);
        }
        cmd.set("#ClaimButton.Visible", claimable);
        cmd.set("#ClaimButton.Text", lang().t(missingChoice ? "detail.chooseFirst" : "detail.claim"));
    }

    // ---------------------------------------------------------------- helpers

    /** Sets window, middle column and canvas to size preset {@code index}. */
    private void applySize(UICommandBuilder cmd, int index) {
        sizeIndex = Math.floorMod(index, SIZES.length);
        canvasW = (int) SIZES[sizeIndex][1];
        canvasH = (int) SIZES[sizeIndex][2];
        cmd.setObject("#Window.Anchor", size(canvasW + WINDOW_EXTRA_W, canvasH + WINDOW_EXTRA_H));
        Anchor middle = new Anchor();
        middle.setWidth(Value.of(canvasW));
        middle.setRight(Value.of(10));
        cmd.setObject("#MiddleColumn.Anchor", middle);
        cmd.setObject("#Canvas.Anchor", size(canvasW, canvasH));
        cmd.set("#SizeButton.Text", lang().t("size.button", lang().t((String) SIZES[sizeIndex][0])));
    }

    /** Bounds of the current chapter: minX, maxX, minY, maxY, biggest node size; null if empty. */
    private double[] bounds() {
        Chapter chapter = chapter();
        if (chapter == null || chapter.quests.isEmpty()) {
            return null;
        }
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        double maxSize = 1.0;
        for (Quest q : chapter.quests) {
            minX = Math.min(minX, q.x);
            maxX = Math.max(maxX, q.x);
            minY = Math.min(minY, q.y);
            maxY = Math.max(maxY, q.y);
            maxSize = Math.max(maxSize, Math.min(3.0, q.size));
        }
        return new double[] {minX, maxX, minY, maxY, maxSize};
    }

    /** Centers the chapter and picks the biggest zoom (up to 150 %) at which the whole tree fits. */
    void fitView() {
        panX = 0;
        panY = 0;
        double[] b = bounds();
        if (b == null) {
            scale = 1.0;
            viewCx = 0;
            viewCy = 0;
            return;
        }
        viewCx = (b[0] + b[1]) / 2.0;
        viewCy = (b[2] + b[3]) / 2.0;
        double sw = (canvasW - 2.0 * FIT_MARGIN) / ((b[1] - b[0]) * CELL + NODE * b[4]);
        double sh = (canvasH - 2.0 * FIT_MARGIN) / ((b[3] - b[2]) * CELL + NODE * b[4]);
        scale = Math.max(MIN_SCALE, Math.min(FIT_MAX_SCALE, Math.min(sw, sh)));
    }

    /** Changes the zoom and keeps the point in the middle of the canvas where it is. */
    private void setScale(double newScale) {
        newScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, newScale));
        double f = newScale / scale;
        scale = newScale;
        panX = (int) Math.round(panX * f);
        panY = (int) Math.round(panY * f);
    }

    /** Moves the view so that quest {@code q} is in the middle of the canvas. */
    private void centerOn(Quest q) {
        double[] b = bounds();
        if (b == null || q.chapter == null || !q.chapter.id.equals(chapterId)) {
            return;
        }
        panX = (int) Math.round(-(q.x - viewCx) * CELL * scale);
        panY = (int) Math.round(-(q.y - viewCy) * CELL * scale);
    }

    /** How far the view can be moved (pixels) for slider value 100: half the tree plus half the canvas. */
    private double panRange(boolean horizontal) {
        double[] b = bounds();
        double tree = b == null ? 0 : (horizontal ? b[1] - b[0] : b[3] - b[2]) * CELL * scale;
        double canvas = horizontal ? canvasW : canvasH;
        return Math.max(100, tree / 2 + canvas / 2 - 40);
    }

    /** Puts the sliders where the view is. The slider the player is dragging is left alone. */
    private void syncSliders(UICommandBuilder cmd, String action) {
        if (!"ZoomTo".equals(action)) {
            cmd.set("#ZoomSlider.Value", (int) Math.round(scale * 100));
        }
        if (!"PanX".equals(action)) {
            cmd.set("#PanXSlider.Value", clampSlider(-panX / panRange(true) * 100));
        }
        if (!"PanY".equals(action)) {
            cmd.set("#PanYSlider.Value", clampSlider(-panY / panRange(false) * 100));
        }
        cmd.set("#ZoomValue.Text", Math.round(scale * 100) + " %");
    }

    private static int clampSlider(double v) {
        return (int) Math.max(-100, Math.min(100, Math.round(v)));
    }

    private static void bindSlider(UIEventBuilder events, String selector, String action) {
        events.addEventBinding(CustomUIEventBindingType.ValueChanged, selector,
                EventData.of("Action", action).append("@Value", selector + ".Value"), false);
    }

    private static Anchor size(int width, int height) {
        Anchor a = new Anchor();
        a.setWidth(Value.of(width));
        a.setHeight(Value.of(height));
        return a;
    }

    private String bookTitle() {
        String title = quests.registry().data().title;
        var teams = quests.teams();
        var team = teams == null ? null : teams.teamOf(playerRef.getUuid());
        return team == null ? title : title + " - " + lang().t("team.word") + " " + team.name;
    }

    private Chapter chapter() {
        return quests.registry().chapter(chapterId);
    }

    /** First open chapter that still has something to do, else the first open chapter. */
    private String pickStartChapter(PlayerProgress p) {
        String firstOpen = null;
        for (Chapter c : quests.registry().chapters()) {
            if (!quests.isChapterUnlocked(p, c)) {
                continue;
            }
            if (firstOpen == null) {
                firstOpen = c.id;
            }
            for (Quest q : c.quests) {
                if (!p.isClaimed(q.id) && quests.isUnlocked(p, q)) {
                    return c.id;
                }
            }
        }
        return firstOpen;
    }

    private String missingRequirements(PlayerProgress p, Quest q) {
        List<String> names = new ArrayList<>();
        if (q.chapter != null) {
            for (String dep : q.chapter.requires) {
                if (!p.isCompleted(dep)) {
                    names.add(title(dep));
                }
            }
        }
        for (String dep : q.requires) {
            if (!p.isCompleted(dep)) {
                names.add(title(dep));
            }
        }
        return String.join(", ", names);
    }

    private String title(String questId) {
        Quest q = quests.registry().quest(questId);
        if (q == null) {
            return questId;
        }
        boolean otherChapter = q.chapter != null && !q.chapter.id.equals(chapterId);
        return otherChapter ? q.title + " (" + q.chapter.title + ")" : q.title;
    }

    private static String questIcon(Quest q) {
        if (q.icon != null && !q.icon.isBlank()) {
            return q.icon;
        }
        for (QuestTask t : q.tasks) {
            if (t.iconItem() != null) {
                return t.iconItem();
            }
        }
        return null;
    }

    static String statusText(Lang l, Status st) {
        return switch (st) {
            case LOCKED -> l.t("status.locked");
            case AVAILABLE -> l.t("status.available");
            case IN_PROGRESS -> l.t("status.inProgress");
            case COMPLETED -> l.t("status.completed");
            case CLAIMED -> l.t("status.claimed");
        };
    }

    Lang lang() {
        return Lang.of(playerRef);
    }

    /** Texts that are fixed in QuestBook.ui, set in the player's language. */
    private void applyStaticTexts(UICommandBuilder cmd) {
        Lang l = lang();
        cmd.set("#ClaimAllButton.Text", l.t("book.claimAll"));
        cmd.set("#EdNewChapter.Text", l.t("editor.newChapter"));
        cmd.set("#EdNewQuest.Text", l.t("editor.newQuest"));
        cmd.set("#EdExit.Text", l.t("editor.exit"));
        cmd.set("#CenterView.Text", l.t("book.center"));
        cmd.set("#LblZoom.Text", l.t("book.zoom"));
        cmd.set("#LblPanX.Text", l.t("book.panX"));
        cmd.set("#LblPanY.Text", l.t("book.panY"));
        cmd.set("#PickerClose.Text", l.t("picker.close"));
        cmd.set("#TasksHeader.Text", l.t("detail.tasks"));
        cmd.set("#RewardsHeader.Text", l.t("detail.rewards"));
        cmd.set("#LangButton.Text", l.t("book.langButton"));
        cmd.set("#SizeButton.Text", l.t("size.button", l.t((String) SIZES[sizeIndex][0])));
    }

    private static String statusColor(Status st) {
        return switch (st) {
            case LOCKED -> "#878e9c";
            case AVAILABLE -> "#7a9cc6";
            case IN_PROGRESS -> "#4fc3d9";
            case COMPLETED -> GOLD;
            case CLAIMED -> "#5fbf6a";
        };
    }

    static Anchor anchor(int left, int top, int width, int height) {
        Anchor a = new Anchor();
        a.setLeft(Value.of(left));
        a.setTop(Value.of(top));
        a.setWidth(Value.of(width));
        a.setHeight(Value.of(height));
        return a;
    }

    static void bind(UIEventBuilder events, String selector, String action, String id) {
        events.addEventBinding(CustomUIEventBindingType.Activating, selector,
                EventData.of("Action", action).append("Id", id), false);
    }

    // ---------------------------------------------------------------- event data

    /** What the client sends back on a click. */
    public static final class Data {
        public static final BuilderCodec<Data> CODEC = buildCodec();

        String action;
        String id;
        String searchQuery;
        String pickerQuery;
        Float value;
        /** Editor form values: text fields @F0.. and check boxes @B0.. */
        final String[] f = new String[QuestEditor.TEXT_SLOTS];
        final Boolean[] b = new Boolean[QuestEditor.BOOL_SLOTS];

        String f(int i) {
            return i >= 0 && i < f.length ? f[i] : null;
        }

        boolean b(int i) {
            return i >= 0 && i < b.length && Boolean.TRUE.equals(b[i]);
        }

        private static BuilderCodec<Data> buildCodec() {
            BuilderCodec.Builder<Data> builder = BuilderCodec.builder(Data.class, Data::new);
            builder.append(new KeyedCodec<>("Action", Codec.STRING), (d, v) -> d.action = v, d -> d.action).add();
            builder.append(new KeyedCodec<>("Id", Codec.STRING), (d, v) -> d.id = v, d -> d.id).add();
            builder.append(new KeyedCodec<>("@SearchQuery", Codec.STRING), (d, v) -> d.searchQuery = v, d -> d.searchQuery).add();
            builder.append(new KeyedCodec<>("@Value", Codec.FLOAT), (d, v) -> d.value = v, d -> d.value).add();
            builder.append(new KeyedCodec<>("@PickerQuery", Codec.STRING), (d, v) -> d.pickerQuery = v, d -> d.pickerQuery).add();
            for (int i = 0; i < QuestEditor.TEXT_SLOTS; i++) {
                final int k = i;
                builder.append(new KeyedCodec<>("@F" + k, Codec.STRING), (d, v) -> d.f[k] = v, d -> d.f[k]).add();
            }
            for (int i = 0; i < QuestEditor.BOOL_SLOTS; i++) {
                final int k = i;
                builder.append(new KeyedCodec<>("@B" + k, Codec.BOOLEAN), (d, v) -> d.b[k] = v, d -> d.b[k]).add();
            }
            return builder.build();
        }
    }
}
