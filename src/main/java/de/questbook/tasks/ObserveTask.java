package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.util.TargetUtil;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;
import org.joml.Vector3i;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * "observe": look directly at a block ("block") or an NPC ("npc") within "distance" blocks.
 * With "seconds" the player has to keep looking that long. "*" and "," work in the names.
 * Checked every second by the scanner.
 */
public class ObserveTask extends QuestTask {

    public String block;
    public String npc;
    public double distance = 8;
    public double seconds = 0;
    /** Name shown in the book, e.g. "einen Kweebec". */
    public String name;

    /** Player -> time they started looking (per task, not saved). */
    private final transient Map<UUID, Long> lookingSince = new ConcurrentHashMap<>();

    @Override
    public String type() {
        return "observe";
    }

    @Override
    public int required() {
        return 1;
    }

    @Override
    public boolean hasAmount() {
        return false;
    }

    @Override
    public Message describe(Lang l) {
        if (!blank(title)) {
            return Message.raw(title);
        }
        String what = !blank(name) ? name : !blank(npc) ? npc : block;
        Message target = Texts.isPlainId(what) && blank(name) && blank(npc) ? Texts.itemName(what) : Message.raw(what);
        String time = seconds > 0 ? l.t("task.observe.seconds", Math.round(seconds)) : "";
        return l.m("task.observe.prefix").insert(target).insert(Message.raw(time));
    }

    @Override
    public String iconItem() {
        String i = super.iconItem();
        if (i != null) {
            return i;
        }
        return blank(npc) && Texts.isPlainId(block) ? block : null;
    }

    @Override
    public int scan(TaskContext ctx) {
        UUID uuid = ctx.player().getUuid();
        if (!isLooking(ctx)) {
            lookingSince.remove(uuid);
            return 0;
        }
        if (seconds <= 0) {
            return 1;
        }
        long now = System.currentTimeMillis();
        long since = lookingSince.computeIfAbsent(uuid, k -> now);
        if (now - since >= seconds * 1000) {
            lookingSince.remove(uuid);
            return 1;
        }
        return 0;
    }

    private boolean isLooking(TaskContext ctx) {
        if (!blank(npc)) {
            Ref<EntityStore> target = TargetUtil.getTargetEntity(ctx.ref(), (float) distance, ctx.accessor());
            if (target == null || !target.isValid()) {
                return false;
            }
            NPCComponent n = ctx.accessor().getComponent(target, NPCComponent.getComponentType());
            if (n == null) {
                return false;
            }
            return Texts.matches(npc, n.getNPCTypeId()) || Texts.matches(npc, n.getRoleName());
        }
        if (!blank(block)) {
            Vector3i pos = TargetUtil.getTargetBlock(ctx.ref(), distance, ctx.accessor());
            if (pos == null) {
                return false;
            }
            String id = blockId(ctx.world(), pos.x, pos.y, pos.z);
            return id != null && Texts.matches(block, id);
        }
        return false;
    }

    /** Id of the block at a position, or null if that chunk is not loaded. */
    static String blockId(World world, int x, int y, int z) {
        if (world == null) {
            return null;
        }
        ChunkStore chunks = world.getChunkStore();
        Ref<ChunkStore> section = chunks.getChunkSectionReferenceAtBlock(x, y, z);
        if (section == null || !section.isValid()) {
            return null;
        }
        Store<ChunkStore> store = chunks.getStore();
        BlockSection blocks = store.getComponent(section, BlockSection.getComponentType());
        if (blocks == null) {
            return null;
        }
        BlockType type = BlockType.getAssetMap().getAsset(blocks.get(ChunkUtil.indexBlock(x, y, z)));
        return type == null ? null : type.getId();
    }

    @Override
    public void validate(String where, List<String> problems) {
        if (blank(block) && blank(npc)) {
            problems.add(where + ": observe task needs \"block\" or \"npc\".");
        }
    }
}
