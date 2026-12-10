package de.questbook;

import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import de.questbook.commands.QuestAdminCommand;
import de.questbook.commands.QuestsCommand;
import de.questbook.commands.TeamCommand;
import de.questbook.data.Config;
import de.questbook.data.ProgressStore;
import de.questbook.data.QuestRegistry;
import de.questbook.data.TeamStore;
import de.questbook.i18n.Lang;
import de.questbook.listeners.BreakBlockListener;
import de.questbook.listeners.CraftListener;
import de.questbook.listeners.KillListener;
import de.questbook.listeners.PlayerScanner;
import de.questbook.ui.HudService;

import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * QuestBook: a quest book with chapters, quest trees, tasks and rewards.
 *
 * Files (in the plugin's data folder):
 *   quests.json          - all chapters and quests (example written on first start)
 *   progress/<uuid>.json - progress of each player
 */
public final class QuestBookPlugin extends JavaPlugin {

    private static QuestBookPlugin instance;

    private QuestRegistry registry;
    private ProgressStore store;
    private QuestManager manager;
    private HudService hud;
    private TeamStore teams;

    public QuestBookPlugin(JavaPluginInit init) {
        super(init);
        instance = this;
    }

    public static QuestBookPlugin get() {
        return instance;
    }

    public QuestManager manager() {
        return manager;
    }

    public HudService hud() {
        return hud;
    }

    @Override
    protected void setup() {
        Config config = Config.load(getDataDirectory(), getLogger());
        Lang.setDefault(config.language);
        registry = new QuestRegistry(getDataDirectory().resolve("quests.json"), getLogger());
        store = new ProgressStore(getDataDirectory().resolve("progress"), getLogger());
        manager = new QuestManager(registry, store);
        registry.load();
        teams = new TeamStore(getDataDirectory().resolve("teams.json"), getLogger());
        teams.load();
        manager.setTeams(teams);
        hud = new HudService(manager);
        manager.setChangeListener(hud::refresh);

        getCommandRegistry().registerCommand(new QuestsCommand(manager));
        getCommandRegistry().registerCommand(new QuestAdminCommand(manager));
        getCommandRegistry().registerCommand(new TeamCommand(manager, teams));

        getEntityStoreRegistry().registerSystem(new BreakBlockListener(manager));
        getEntityStoreRegistry().registerSystem(new CraftListener(manager));
        getEntityStoreRegistry().registerSystem(new KillListener(manager));

        PlayerScanner scanner = new PlayerScanner(manager);
        getTaskRegistry().scheduleAtFixedRate(() -> {
            try {
                scanner.run();
            } catch (RuntimeException e) {
                getLogger().at(Level.WARNING).log("QuestBook: scan failed: %s", e.toString());
            }
        }, 1, 1, TimeUnit.SECONDS);

        getEventRegistry().register(PlayerDisconnectEvent.class, e -> store.unload(e.getPlayerRef().getUuid()));
        getEventRegistry().registerGlobal(PlayerReadyEvent.class, e -> {
            var ref = e.getPlayerRef();
            if (ref != null && ref.isValid()) {
                PlayerRef player = ref.getStore().getComponent(ref, PlayerRef.getComponentType());
                if (player != null) {
                    hud.refresh(player);
                }
            }
        });
    }

    @Override
    protected void shutdown() {
        if (store != null) {
            store.saveAll();
        }
    }
}
