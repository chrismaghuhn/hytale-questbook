package de.questbook.api;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Small text and matching helpers. */
public final class Texts {

    private static final Map<String, Pattern> GLOBS = new ConcurrentHashMap<>();

    private Texts() {
    }

    /** The item's display name (translated on the client), or the raw id if it is unknown. */
    public static Message itemName(String itemId) {
        if (itemId == null) {
            return Message.raw("?");
        }
        try {
            Message name = new ItemStack(itemId, 1).getDisplayName();
            if (name != null) {
                return name;
            }
        } catch (RuntimeException ignored) {
            // unknown item id
        }
        return Message.raw(itemId);
    }

    /** True if {@code s} is a single id (no "*" and no ","), so it can be shown as an item. */
    public static boolean isPlainId(String s) {
        return s != null && !s.isBlank() && !s.contains("*") && !s.contains(",");
    }

    /** "*" matches any text, "," separates alternatives ("Wolf_*,Bear_*"). Case is ignored. */
    public static boolean matches(String pattern, String id) {
        if (pattern == null || id == null) {
            return false;
        }
        if (pattern.contains(",")) {
            for (String part : pattern.split(",")) {
                if (matches(part.trim(), id)) {
                    return true;
                }
            }
            return false;
        }
        if (!pattern.contains("*")) {
            return pattern.equalsIgnoreCase(id);
        }
        return GLOBS.computeIfAbsent(pattern, Texts::glob).matcher(id).matches();
    }

    private static Pattern glob(String glob) {
        StringBuilder sb = new StringBuilder();
        String[] parts = glob.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(".*");
            }
            sb.append(Pattern.quote(parts[i]));
        }
        return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE);
    }
}
