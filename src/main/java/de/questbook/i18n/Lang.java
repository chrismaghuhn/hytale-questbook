package de.questbook.i18n;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import de.questbook.QuestBookPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Texts of the mod in English and German (resources lang/en.properties and lang/de.properties).
 * Hytale itself has no German, so the language is a Questwright setting: per player (button in the book)
 * with the server default from config.json.
 */
public final class Lang {

    public static final String EN = "en";
    public static final String DE = "de";

    private static volatile String defaultCode = EN;
    private static final Lang ENGLISH = new Lang(EN);
    private static final Lang GERMAN = new Lang(DE);

    private final String code;
    private final Map<String, String> table;

    private Lang(String code) {
        this.code = code;
        this.table = load(code);
    }

    private static Map<String, String> load(String code) {
        Map<String, String> map = new HashMap<>();
        try (InputStream in = Lang.class.getResourceAsStream("/lang/" + code + ".properties")) {
            if (in != null) {
                Properties p = new Properties();
                p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String k : p.stringPropertyNames()) {
                    map.put(k, p.getProperty(k));
                }
            }
        } catch (IOException ignored) {
            // missing file: keys are shown
        }
        return map;
    }

    /** "de", "de-DE", "deutsch" -> German, anything else -> English. */
    public static Lang of(String code) {
        if (code == null || code.isBlank()) {
            return of(defaultCode);
        }
        return code.toLowerCase(Locale.ROOT).startsWith("de") ? GERMAN : ENGLISH;
    }

    /** The player's language (chosen in the book), else the server default. */
    public static Lang of(PlayerRef player) {
        if (player == null) {
            return byDefault();
        }
        QuestBookPlugin plugin = QuestBookPlugin.get();
        String chosen = plugin == null || plugin.manager() == null ? null
                : plugin.manager().progress(player.getUuid()).language;
        return of(chosen);
    }

    public static Lang byDefault() {
        return of(defaultCode);
    }

    public static void setDefault(String code) {
        defaultCode = of(code).code;
    }

    public static String defaultCode() {
        return defaultCode;
    }

    public String code() {
        return code;
    }

    /** Text for {@code key}; {0}, {1}, ... are replaced by the arguments. Falls back to English, then the key. */
    public String t(String key, Object... args) {
        String s = table.get(key);
        if (s == null) {
            s = ENGLISH.table.getOrDefault(key, key);
        }
        for (int i = 0; i < args.length; i++) {
            s = s.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return s;
    }

    /** True if a text exists for {@code key} (in this language or English). */
    public boolean has(String key) {
        return table.containsKey(key) || ENGLISH.table.containsKey(key);
    }

    public Message m(String key, Object... args) {
        return Message.raw(t(key, args));
    }
}
