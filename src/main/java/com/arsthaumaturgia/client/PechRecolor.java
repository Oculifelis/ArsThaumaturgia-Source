package com.arsthaumaturgia.client;

/**
 * The Pech familiar's colours: navy robe to lavender, red trim to gold, blue eyes to pink. Skin, wood and leather stay.
 * The same rule as tools/art/pech_familiar.py, step for step, so both give the same pixels.
 */
public final class PechRecolor {
    private PechRecolor() {}

    /** Recolors one 0xRRGGBB color; anything above those bits is dropped. */
    public static int recolor(int rgb) {
        double r = (rgb >> 16 & 255) / 255.0;
        double g = (rgb >> 8 & 255) / 255.0;
        double b = (rgb & 255) / 255.0;
        double v = Math.max(r, Math.max(g, b));
        double range = v - Math.min(r, Math.min(g, b));
        if (range == 0) return rgb & 0xFFFFFF;
        double s = range / v;
        if (s < 0.18) return rgb & 0xFFFFFF;
        double rc = (v - r) / range;
        double gc = (v - g) / range;
        double bc = (v - b) / range;
        double h = (r == v ? bc - gc : g == v ? 2.0 + rc - bc : 4.0 + gc - rc) / 6.0;
        if (h < 0) h += 1.0;
        double deg = h * 360;
        if (deg >= 200 && deg <= 290 && v < 0.75 && s > 0.25) {
            // navy and indigo cloth: lavender robe, lighter and warmer
            return rgb(275 / 360.0, Math.min(1.0, s * 0.75), Math.min(1.0, v * 1.55 + 0.08));
        }
        if (deg >= 180 && deg <= 215 && v >= 0.6) {
            // pale blue eyes: Ars pink
            return rgb(320 / 360.0, Math.min(1.0, s + 0.1), v);
        }
        if ((deg >= 335 || deg <= 12) && s > 0.4) {
            // crimson trim: gold
            return rgb(42 / 360.0, Math.min(1.0, s * 0.85), Math.min(1.0, v * 1.45 + 0.1));
        }
        return rgb & 0xFFFFFF;
    }

    private static int rgb(double h, double s, double v) {
        int sector = (int) (h * 6.0);
        double f = h * 6.0 - sector;
        double p = v * (1.0 - s);
        double q = v * (1.0 - s * f);
        double t = v * (1.0 - s * (1.0 - f));
        return switch (sector % 6) {
            case 0 -> pack(v, t, p);
            case 1 -> pack(q, v, p);
            case 2 -> pack(p, v, t);
            case 3 -> pack(p, q, v);
            case 4 -> pack(t, p, v);
            default -> pack(v, p, q);
        };
    }

    private static int pack(double r, double g, double b) {
        // rint rounds halves to even, as Python's round does
        return (int) Math.rint(r * 255) << 16 | (int) Math.rint(g * 255) << 8 | (int) Math.rint(b * 255);
    }
}
