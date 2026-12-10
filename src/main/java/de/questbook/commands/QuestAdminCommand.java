package de.questbook.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.api.TaskContext;
import de.questbook.i18n.Lang;
import de.questbook.model.Quest;

import java.util.List;

/**
 * /questadmin reload | reset <player> | complete <player> <quest> | open <player> [chapter]
 *             | stage <player> <stage> [on|off] | where | edit
 * Needs the command permission (operators have it).
 */
public final class QuestAdminCommand extends CommandBase {

    public QuestAdminCommand(QuestManager quests) {
        super("questadmin", "Quest book administration");
        addSubCommand(new Reload(quests));
        addSubCommand(new Reset(quests));
        addSubCommand(new Complete(quests));
        addSubCommand(new Open(quests));
        addSubCommand(new Stage(quests));
        addSubCommand(new Where());
        addSubCommand(new Edit(quests));
    }

    @Override
    protected void executeSync(CommandContext ctx) {
        ctx.sendMessage(lang(ctx).m("admin.usage"));
    }

    /** Language of whoever runs the command (console: server default). */
    static Lang lang(CommandContext ctx) {
        return ctx.sender() instanceof PlayerRef p ? Lang.of(p) : Lang.byDefault();
    }

    /** Runs on the player's world thread, where quest progress is changed. */
    private static void onPlayerThread(PlayerRef player, Runnable task) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) {
            task.run();
            return;
        }
        ref.getStore().getExternalData().getWorld().execute(task);
    }

    private static final class Reload extends CommandBase {
        private final QuestManager quests;

        Reload(QuestManager quests) {
            super("reload", "Reloads quests.json");
            this.quests = quests;
        }

        @Override
        protected void executeSync(CommandContext ctx) {
            List<String> problems = quests.registry().load();
            for (PlayerRef online : com.hypixel.hytale.server.core.universe.Universe.get().getPlayers()) {
                quests.notifyChanged(online);
            }
            ctx.sendMessage(lang(ctx).m("admin.reloaded", quests.registry().chapters().size(),
                    quests.registry().allQuests().size()).color("#7fd17f"));
            for (String p : problems) {
                ctx.sendMessage(Message.raw("- " + p).color("#ff9a5a"));
            }
        }
    }

    private static final class Reset extends CommandBase {
        private final QuestManager quests;
        private final RequiredArg<PlayerRef> playerArg;

        Reset(QuestManager quests) {
            super("reset", "Resets the quest progress of a player");
            this.quests = quests;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
        }

        @Override
        protected void executeSync(CommandContext ctx) {
            PlayerRef target = ctx.get(playerArg);
            onPlayerThread(target, () -> {
                quests.store().reset(target.getUuid());
                quests.notifyChanged(target);
            });
            ctx.sendMessage(lang(ctx).m("admin.reset", target.getUsername()).color("#7fd17f"));
        }
    }

    private static final class Complete extends CommandBase {
        private final QuestManager quests;
        private final RequiredArg<PlayerRef> playerArg;
        private final RequiredArg<String> questArg;

        Complete(QuestManager quests) {
            super("complete", "Completes a quest for a player");
            this.quests = quests;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
            this.questArg = withRequiredArg("quest", "Quest id", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext ctx) {
            PlayerRef target = ctx.get(playerArg);
            Quest quest = quests.registry().quest(ctx.get(questArg));
            if (quest == null) {
                ctx.sendMessage(lang(ctx).m("admin.unknownQuest", ctx.get(questArg)).color("#ff7070"));
                return;
            }
            onPlayerThread(target, () -> quests.forceComplete(target, quest));
            ctx.sendMessage(lang(ctx).m("admin.completed", quest.title, target.getUsername()).color("#7fd17f"));
        }
    }

    private static final class Open extends CommandBase {
        private final QuestManager quests;
        private final RequiredArg<PlayerRef> playerArg;
        private final OptionalArg<String> chapterArg;

        Open(QuestManager quests) {
            super("open", "Opens the quest book for a player");
            this.quests = quests;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
            this.chapterArg = withOptionalArg("chapter", "Chapter id", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext ctx) {
            PlayerRef target = ctx.get(playerArg);
            String chapter = ctx.provided(chapterArg) ? ctx.get(chapterArg) : null;
            QuestBookOpener.openFor(quests, target, chapter, null);
        }
    }

    private static final class Stage extends CommandBase {
        private final QuestManager quests;
        private final RequiredArg<PlayerRef> playerArg;
        private final RequiredArg<String> stageArg;
        private final OptionalArg<String> modeArg;

        Stage(QuestManager quests) {
            super("stage", "Sets or removes a stage (progress flag) of a player");
            this.quests = quests;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
            this.stageArg = withRequiredArg("stage", "Stage name", ArgTypes.STRING);
            this.modeArg = withOptionalArg("mode", "on (default) or off", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext ctx) {
            PlayerRef target = ctx.get(playerArg);
            String stage = ctx.get(stageArg);
            String mode = ctx.provided(modeArg) ? ctx.get(modeArg).toLowerCase(java.util.Locale.ROOT) : "on";
            boolean on = !(mode.equals("off") || mode.equals("aus") || mode.equals("false") || mode.equals("remove"));
            Ref<EntityStore> ref = target.getReference();
            if (ref == null || !ref.isValid()) {
                ctx.sendMessage(lang(ctx).m("admin.notInWorld", target.getUsername()).color("#ff7070"));
                return;
            }
            onPlayerThread(target, () -> quests.setStage(new TaskContext(ref, ref.getStore(), target), stage, on));
            ctx.sendMessage(lang(ctx).m(on ? "admin.stageSet" : "admin.stageRemoved", stage, target.getUsername()).color("#7fd17f"));
        }
    }

    /** Shows zone, biome, world and position of the player who runs it: handy for "location" tasks. */
    private static final class Where extends AbstractPlayerCommand {
        Where() {
            super("where", "Shows zone, biome, world and position (for location quests)");
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            var tracker = player.getWorldMapTracker();
            var zone = tracker == null ? null : tracker.getCurrentZone();
            String biome = tracker == null ? null : tracker.getCurrentBiomeName();
            var pos = player.getTransform().getPosition();
            Lang l = Lang.of(player);
            ctx.sendMessage(Message.raw(l.t("admin.where.zone", zone == null ? "-" : zone.zoneName())
                    + (zone == null || zone.regionName() == null ? "" : l.t("admin.where.region", zone.regionName()))));
            ctx.sendMessage(l.m("admin.where.biome", biome == null ? "-" : biome));
            ctx.sendMessage(l.m("admin.where.world", world.getName()));
            ctx.sendMessage(Message.raw(String.format(java.util.Locale.ROOT, "Position: x=%.0f y=%.0f z=%.0f", pos.x, pos.y, pos.z)));
        }
    }

    /** Opens the quest book in editor mode for the admin who runs it. */
    private static final class Edit extends AbstractPlayerCommand {
        private final QuestManager quests;

        Edit(QuestManager quests) {
            super("edit", "Opens the quest editor in the quest book");
            this.quests = quests;
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            var p = store.getComponent(ref, com.hypixel.hytale.server.core.entity.entities.Player.getComponentType());
            if (p != null) {
                p.getPageManager().openCustomPage(ref, store,
                        new de.questbook.ui.QuestBookPage(player, quests, null, null, true));
            }
        }
    }
}
