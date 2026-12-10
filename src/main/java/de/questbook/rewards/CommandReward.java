package de.questbook.rewards;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.command.system.CommandSender;
import com.hypixel.hytale.server.core.console.ConsoleSender;
import de.questbook.QuestBookPlugin;
import de.questbook.api.QuestReward;
import de.questbook.api.TaskContext;

import java.util.List;
import java.util.logging.Level;

/**
 * "command": runs {@code command}. {player} becomes the player's name.
 * as = "console" (default, full rights) or "player" (runs with the player's own rights).
 */
public class CommandReward extends QuestReward {

    public String command;
    public String as = "console";

    @Override
    public String type() {
        return "command";
    }

    @Override
    public Message describe(Lang l) {
        return Message.raw(blank(title) ? l.t("reward.command") : title);
    }

    @Override
    public void grant(TaskContext ctx) {
        String cmd = command.replace("{player}", ctx.player().getUsername()).trim();
        if (cmd.startsWith("/")) {
            cmd = cmd.substring(1);
        }
        CommandSender sender = "player".equalsIgnoreCase(as) ? ctx.player() : ConsoleSender.INSTANCE;
        final String run = cmd;
        CommandManager.get().handleCommand(sender, run).exceptionally(e -> {
            QuestBookPlugin.get().getLogger().at(Level.WARNING).log("QuestBook: reward command failed (%s): %s", run, e.getMessage());
            return null;
        });
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(command)) {
            problems.add(where + ": command reward without \"command\".");
        }
    }
}
