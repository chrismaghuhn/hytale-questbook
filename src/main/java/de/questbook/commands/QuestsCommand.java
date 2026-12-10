package de.questbook.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;

/** /quests - opens the quest book. Every player may use it. */
public final class QuestsCommand extends AbstractPlayerCommand {

    private final QuestManager quests;

    public QuestsCommand(QuestManager quests) {
        super("quests", "Opens the quest book");
        this.quests = quests;
        addAliases("questbook", "qb");
        requireNoPermission();
    }

    @Override
    protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
        QuestBookOpener.open(quests, ref, store, player, null, null);
    }
}
