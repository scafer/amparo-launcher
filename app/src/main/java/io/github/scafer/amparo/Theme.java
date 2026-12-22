package io.github.scafer.amparo;

import android.content.Context;

/** Colours and text size of the screens the person uses, chosen by the family in settings. */
final class Theme {
    static final String[] KEYS = {"light", "dark", "contrast", "warm"};
    static final float[] SCALES = {1f, 1.2f, 1.4f};

    final int bg, text, sub, card, stroke, neutral, neutralText, danger, ok, warn;
    /** Home screen buttons and the text on them. No red: red means SOS and warnings. */
    final int[] tiles;
    final int tileText;
    final boolean dark;
    final float scale;

    private Theme(int bg, int text, int sub, int card, int stroke, int neutral, int neutralText,
                  int danger, int ok, int warn, int[] tiles, int tileText, boolean dark, float scale) {
        this.bg = bg;
        this.text = text;
        this.sub = sub;
        this.card = card;
        this.stroke = stroke;
        this.neutral = neutral;
        this.neutralText = neutralText;
        this.danger = danger;
        this.ok = ok;
        this.warn = warn;
        this.tiles = tiles;
        this.tileText = tileText;
        this.dark = dark;
        this.scale = scale;
    }

    static Theme of(Context c) {
        int size = Math.max(0, Math.min(SCALES.length - 1, Prefs.getInt(c, "textSize", 0)));
        return byKey(Prefs.get(c, "theme", "light"), SCALES[size]);
    }

    static Theme byKey(String key, float s) {
        switch (key) {
            case "dark":
                return new Theme(0xFF121212, 0xFFFFFFFF, 0xFFCFD8DC, 0xFF263238, 0xFF455A64,
                        0xFF455A64, 0xFFFFFFFF, 0xFFD32F2F, 0xFF66BB6A, 0xFFE65100,
                        new int[]{0xFF1565C0, 0xFF2E7D32, 0xFF6A1B9A, 0xFF00838F, 0xFF6D4C41, 0xFF283593},
                        0xFFFFFFFF, true, s);
            case "contrast":
                // Black and yellow: the strongest contrast, for low vision.
                return new Theme(0xFF000000, 0xFFFFFF00, 0xFFFFFFFF, 0xFF000000, 0xFFFFFF00,
                        0xFFFFFFFF, 0xFF000000, 0xFFFF1744, 0xFF00E676, 0xFFFFAB00,
                        new int[]{0xFFFFEB3B, 0xFFFFFFFF, 0xFFFFEB3B, 0xFFFFFFFF, 0xFFFFEB3B, 0xFFFFFFFF},
                        0xFF000000, true, s);
            case "warm":
                return new Theme(0xFFFFF8E7, 0xFF3E2723, 0xFF5D4037, 0xFFFFFFFF, 0xFFD7CCC8,
                        0xFF5D4037, 0xFFFFFFFF, 0xFFB71C1C, 0xFF33691E, 0xFFBF360C,
                        new int[]{0xFF00695C, 0xFFAD1457, 0xFF283593, 0xFF558B2F, 0xFF6D4C41, 0xFF0277BD},
                        0xFFFFFFFF, false, s);
            default:
                return new Theme(0xFFF5F5F5, 0xFF212121, 0xFF455A64, 0xFFFFFFFF, 0xFFCFD8DC,
                        0xFF37474F, 0xFFFFFFFF, 0xFFC62828, 0xFF2E7D32, 0xFFE65100,
                        new int[]{0xFF1565C0, 0xFF2E7D32, 0xFF6A1B9A, 0xFF00838F, 0xFF6D4C41, 0xFF283593},
                        0xFFFFFFFF, false, s);
        }
    }

    /** Text size scaled by the chosen size. */
    float sp(float base) {
        return base * scale;
    }

    /** Text colour readable on a filled button of this colour. */
    static int on(int fill) {
        // Relative luminance (sRGB approximation): light fills get black text.
        double r = ((fill >> 16) & 0xFF) / 255.0, g = ((fill >> 8) & 0xFF) / 255.0, b = (fill & 0xFF) / 255.0;
        return 0.2126 * r * r + 0.7152 * g * g + 0.0722 * b * b > 0.35 ? 0xFF000000 : 0xFFFFFFFF;
    }
}
