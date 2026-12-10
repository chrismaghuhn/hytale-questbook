package de.questbook.tasks;

import de.questbook.i18n.Lang;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldMapTracker;
import de.questbook.api.QuestTask;
import de.questbook.api.TaskContext;
import de.questbook.api.Texts;
import org.joml.Vector3d;

import java.util.List;

/**
 * "location": be at a place. Every field that is set must match ("*" and "," allowed in the names):
 *   zone   - zone name, e.g. "Howling_Sands"
 *   region - region inside the zone, e.g. "Zone2_*Ocean*"
 *   biome  - biome name, e.g. "*Forest*"
 *   world  - world name
 *   x, z (and optional y) + radius - a point and a distance in blocks
 * Tip: /questadmin where shows the zone, biome, world and position you stand at.
 */
public class LocationTask extends QuestTask {

    public String zone;
    public String region;
    public String biome;
    public String world;
    public Double x;
    public Double y;
    public Double z;
    public double radius = 10;
    /** Name shown in the book, e.g. "die Wüste". */
    public String name;

    @Override
    public String type() {
        return "location";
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
        String where = !blank(name) ? name
                : !blank(zone) ? zone
                : !blank(region) ? region
                : !blank(biome) ? biome
                : x != null ? Math.round(x) + " / " + Math.round(z)
                : world;
        return l.m("task.location", where);
    }

    @Override
    public int scan(TaskContext ctx) {
        return isThere(ctx) ? 1 : 0;
    }

    private boolean isThere(TaskContext ctx) {
        var player = ctx.player();
        if (!blank(zone) || !blank(region) || !blank(biome)) {
            WorldMapTracker tracker = player.getWorldMapTracker();
            if (tracker == null) {
                return false;
            }
            if (!blank(zone) || !blank(region)) {
                var current = tracker.getCurrentZone();
                if (current == null) {
                    return false;
                }
                if (!blank(zone) && !Texts.matches(zone, current.zoneName())) {
                    return false;
                }
                if (!blank(region) && !Texts.matches(region, current.regionName())) {
                    return false;
                }
            }
            if (!blank(biome) && !Texts.matches(biome, tracker.getCurrentBiomeName())) {
                return false;
            }
        }
        if (!blank(world)) {
            World w = ctx.world();
            if (w == null || !Texts.matches(world, w.getName())) {
                return false;
            }
        }
        if (x != null && z != null) {
            Transform t = player.getTransform();
            if (t == null) {
                return false;
            }
            Vector3d pos = t.getPosition();
            double dx = pos.x - x;
            double dz = pos.z - z;
            double dy = y == null ? 0 : pos.y - y;
            if (dx * dx + dy * dy + dz * dz > radius * radius) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void validate(String where, List<String> problems) {
        boolean any = !blank(zone) || !blank(region) || !blank(biome) || !blank(world) || (x != null && z != null);
        if (!any) {
            problems.add(where + ": location task needs \"zone\", \"region\", \"biome\", \"world\" or \"x\" + \"z\".");
        }
        if ((x == null) != (z == null)) {
            problems.add(where + ": location task needs both \"x\" and \"z\".");
        }
    }
}
