package de.questbook.commands;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import de.questbook.QuestManager;
import de.questbook.data.TeamStore;
import de.questbook.data.TeamStore.Team;
import de.questbook.i18n.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * /team - quest teams. Members share quest progress (counts, finished quests, stages).
 *   /team                       info
 *   /team create <name>         (German alias: erstellen)
 *   /team invite <player>       (einladen)
 *   /team accept                (annehmen)
 *   /team leave                 (verlassen)
 *   /team kick <player>         (entfernen, only the owner)
 */
public final class TeamCommand extends AbstractPlayerCommand {

    private static final String GREEN = "#7fd17f";
    private static final String RED = "#ff7070";
    private static final String GOLD = "#E8A93B";

    private final TeamStore teams;

    public TeamCommand(QuestManager quests, TeamStore teams) {
        super("team", "Quest team: share quest progress with friends");
        this.teams = teams;
        requireNoPermission();
        addSubCommand(new Create(teams));
        addSubCommand(new Invite(teams));
        addSubCommand(new Accept(quests, teams));
        addSubCommand(new Leave(teams));
        addSubCommand(new Kick(teams));
    }

    @Override
    protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
        Lang l = Lang.of(player);
        Team t = teams.teamOf(player.getUuid());
        if (t == null) {
            ctx.sendMessage(l.m("team.none").color(GOLD));
            ctx.sendMessage(l.m("team.usage"));
            Team invite = teams.pendingInvite(player.getUuid());
            if (invite != null) {
                ctx.sendMessage(l.m("team.pendingInvite", invite.name).color(GREEN));
            }
            return;
        }
        List<String> names = new ArrayList<>();
        for (UUID m : t.members) {
            String n = t.names.getOrDefault(m, m.toString().substring(0, 8));
            boolean online = Universe.get().getPlayer(m) != null;
            names.add(n + (m.equals(t.owner) ? l.t("team.ownerMark") : "") + (online ? "" : l.t("team.offlineMark")));
        }
        ctx.sendMessage(l.m("team.info", t.name, t.members.size(), TeamStore.MAX_MEMBERS).color(GOLD));
        ctx.sendMessage(l.m("team.members", String.join(", ", names)));
        ctx.sendMessage(l.m("team.explain"));
    }

    private static void tellTeam(Team t, String key, Object... args) {
        for (UUID m : t.members) {
            PlayerRef p = Universe.get().getPlayer(m);
            if (p != null) {
                p.sendMessage(Message.raw("[Team] ").color(GREEN).insert(Lang.of(p).m(key, args).color("#ffffff")));
            }
        }
    }

    private static final class Create extends AbstractPlayerCommand {
        private final TeamStore teams;
        private final RequiredArg<String> nameArg;

        Create(TeamStore teams) {
            super("create", "Creates a new team");
            this.teams = teams;
            this.nameArg = withRequiredArg("name", "Team name", ArgTypes.STRING);
            addAliases("erstellen");
            requireNoPermission();
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            Lang l = Lang.of(player);
            String name = ctx.get(nameArg).trim();
            if (teams.teamOf(player.getUuid()) != null) {
                ctx.sendMessage(l.m("team.alreadyInTeamLeave").color(RED));
                return;
            }
            if (!TeamStore.validName(name)) {
                ctx.sendMessage(l.m("team.badName").color(RED));
                return;
            }
            if (teams.byName(name) != null) {
                ctx.sendMessage(l.m("team.nameTaken").color(RED));
                return;
            }
            teams.create(name, player.getUuid(), player.getUsername());
            ctx.sendMessage(l.m("team.created", name).color(GREEN));
        }
    }

    private static final class Invite extends AbstractPlayerCommand {
        private final TeamStore teams;
        private final RequiredArg<PlayerRef> playerArg;

        Invite(TeamStore teams) {
            super("invite", "Invites a player to your team");
            this.teams = teams;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
            addAliases("einladen");
            requireNoPermission();
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            Lang l = Lang.of(player);
            Team t = teams.teamOf(player.getUuid());
            PlayerRef target = ctx.get(playerArg);
            if (t == null) {
                ctx.sendMessage(l.m("team.createFirst").color(RED));
                return;
            }
            if (!player.getUuid().equals(t.owner)) {
                ctx.sendMessage(l.m("team.ownerOnlyInvite").color(RED));
                return;
            }
            if (target.getUuid().equals(player.getUuid()) || t.members.contains(target.getUuid())) {
                ctx.sendMessage(l.m("team.alreadyMember", target.getUsername()).color(RED));
                return;
            }
            if (t.members.size() >= TeamStore.MAX_MEMBERS) {
                ctx.sendMessage(l.m("team.full", TeamStore.MAX_MEMBERS).color(RED));
                return;
            }
            if (teams.teamOf(target.getUuid()) != null) {
                ctx.sendMessage(l.m("team.inOtherTeam", target.getUsername()).color(RED));
                return;
            }
            teams.invite(target.getUuid(), t);
            target.sendMessage(Message.raw("[Team] ").color(GREEN)
                    .insert(Lang.of(target).m("team.invited", player.getUsername(), t.name).color("#ffffff")));
            ctx.sendMessage(l.m("team.inviteSent", target.getUsername()).color(GREEN));
        }
    }

    private static final class Accept extends AbstractPlayerCommand {
        private final QuestManager quests;
        private final TeamStore teams;

        Accept(QuestManager quests, TeamStore teams) {
            super("accept", "Accepts a team invitation");
            this.quests = quests;
            this.teams = teams;
            addAliases("annehmen");
            requireNoPermission();
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            Lang l = Lang.of(player);
            Team t = teams.pendingInvite(player.getUuid());
            if (t == null) {
                ctx.sendMessage(l.m("team.noInvite").color(RED));
                return;
            }
            if (teams.teamOf(player.getUuid()) != null) {
                ctx.sendMessage(l.m("team.alreadyInTeam").color(RED));
                return;
            }
            if (t.members.size() >= TeamStore.MAX_MEMBERS) {
                ctx.sendMessage(l.m("team.fullNow").color(RED));
                return;
            }
            teams.addMember(t, player.getUuid(), player.getUsername());
            // everybody keeps what they already did: the team gets the best progress of all members
            quests.mergeTeam(new ArrayList<>(t.members));
            tellTeam(t, "team.joined", player.getUsername());
        }
    }

    private static final class Leave extends AbstractPlayerCommand {
        private final TeamStore teams;

        Leave(TeamStore teams) {
            super("leave", "Leaves your team");
            this.teams = teams;
            addAliases("verlassen");
            requireNoPermission();
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            Lang l = Lang.of(player);
            Team t = teams.teamOf(player.getUuid());
            if (t == null) {
                ctx.sendMessage(l.m("team.none").color(RED));
                return;
            }
            teams.removeMember(t, player.getUuid());
            ctx.sendMessage(l.m("team.left", t.name).color(GREEN));
            tellTeam(t, "team.memberLeft", player.getUsername());
        }
    }

    private static final class Kick extends AbstractPlayerCommand {
        private final TeamStore teams;
        private final RequiredArg<PlayerRef> playerArg;

        Kick(TeamStore teams) {
            super("kick", "Removes a player from your team (owner only)");
            this.teams = teams;
            this.playerArg = withRequiredArg("player", "The player", ArgTypes.PLAYER_REF);
            addAliases("entfernen");
            requireNoPermission();
        }

        @Override
        protected void execute(CommandContext ctx, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef player, World world) {
            Lang l = Lang.of(player);
            Team t = teams.teamOf(player.getUuid());
            PlayerRef target = ctx.get(playerArg);
            if (t == null || !player.getUuid().equals(t.owner)) {
                ctx.sendMessage(l.m("team.ownerOnlyKick").color(RED));
                return;
            }
            if (!t.members.contains(target.getUuid()) || target.getUuid().equals(player.getUuid())) {
                ctx.sendMessage(l.m("team.notMember", target.getUsername()).color(RED));
                return;
            }
            teams.removeMember(t, target.getUuid());
            target.sendMessage(Message.raw("[Team] ").color(GREEN)
                    .insert(Lang.of(target).m("team.kicked", t.name).color("#ffffff")));
            tellTeam(t, "team.memberKicked", target.getUsername());
        }
    }
}
