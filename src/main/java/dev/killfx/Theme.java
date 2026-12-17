package dev.killfx;

import java.util.List;

/** The 10 themes. Each has a panel backdrop (Kind, drawn by FX) and its own 25 kill effects. Colours are ARGB. */
public record Theme(String id, String name, String sub, int bg, int card, int line, int accent, int accent2, Kind kind) {

    public enum Kind { NONE, STARS, VOID, RAIN, SNOW, PETAL, EMBER, BUBBLES, LEAF, DIGITAL, GOLD, FOG, FIREFLY, GRID, RIPPLE, SCAN }

    public static final List<Theme> ALL = List.of(
            new Theme("void",   "Void",   "Drifting deep space",  0xFF07060C, 0xFF13111C, 0xFF221E30, 0xFF9B5CFF, 0xFF5CE1FF, Kind.VOID),
            new Theme("ember",  "Ember",  "Warm coal glow",       0xFF1A1210, 0xFF2A1E1A, 0xFF3D2C26, 0xFFF2762B, 0xFFFFD23F, Kind.EMBER),
            new Theme("frost",  "Frost",  "Gentle snowfall",      0xFF121A22, 0xFF1E2A36, 0xFF2F3F50, 0xFF8FD3FF, 0xFFFFFFFF, Kind.SNOW),
            new Theme("ocean",  "Ocean",  "Rising bubbles",       0xFF081A1E, 0xFF10282E, 0xFF1C3D45, 0xFF1BC9B0, 0xFF5CE1FF, Kind.BUBBLES),
            new Theme("storm",  "Storm",  "Rain and lightning",   0xFF10161C, 0xFF1B242D, 0xFF2B3744, 0xFF4FB3E8, 0xFFFDE047, Kind.RAIN),
            new Theme("sakura", "Sakura", "Falling petals",       0xFF1E1418, 0xFF2E1F25, 0xFF473039, 0xFFFF8FB8, 0xFFFFD1E0, Kind.PETAL),
            new Theme("forest", "Forest", "Drifting leaves",      0xFF0F1810, 0xFF1A271B, 0xFF2B3D2C, 0xFF58D26F, 0xFFC6E86B, Kind.LEAF),
            new Theme("neon",   "Neon",   "Synthwave grid",       0xFF0E0618, 0xFF1A0E2E, 0xFF35185A, 0xFFFF3DDC, 0xFF3DF2FF, Kind.GRID),
            new Theme("royal",  "Royal",  "Gold sparkle on navy", 0xFF0D1024, 0xFF171B3A, 0xFF2A3066, 0xFFFFC83D, 0xFFFFE9A6, Kind.GOLD),
            new Theme("sculk",  "Sculk",  "Warden glow",          0xFF0C161B, 0xFF0D2026, 0xFF10363F, 0xFF21B5C9, 0xFF7DF9E6, Kind.RIPPLE),
            new Theme("warden", "Warden", "Sonic beams",          0xFF081416, 0xFF0F2426, 0xFF17403F, 0xFF29E0C8, 0xFFD8F7E8, Kind.RIPPLE),
            // Placeholder: byId swaps in colours from the player's custom effect.
            new Theme("custom", "My Theme", "Make a custom effect first", 0xFF111114, 0xFF1C1C21, 0xFF2E2E36, 0xFF8A8A96, 0xFFC8C8D0, Kind.NONE)
    );

    public static int indexOf(String id) {
        if (id != null) for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).id.equalsIgnoreCase(id.trim())) return i;
        return 0;
    }

    public static Theme byId(String id) {
        Theme t = ALL.get(indexOf(id));
        return t.id.equals("custom") ? custom() : t;
    }

    public static boolean unlocked() {
        return !Config.customs.isEmpty();
    }

    /** The custom effect the player's own theme is built from. Only call when unlocked(). */
    public static Custom base() {
        return Config.customs.get(Math.max(0, Math.min(Config.customs.size() - 1, Config.themeBase)));
    }

    public static Theme custom() {
        Theme t = ALL.get(ALL.size() - 1);
        if (!unlocked()) return t;
        Custom u = base();
        int c1 = Custom.PCOL[u.a], c2 = Custom.PCOL[u.b > 0 ? u.b : u.a];
        return new Theme(t.id, t.name, u.name(), t.bg, t.card, t.line, c1, c2, Kind.FIREFLY);
    }
}
