package de.taschenhandy;

/** Sprache des Handys. */
public final class L {
    private L() {}

    public static String t(String de, String en) {
        return Net.english() ? en : de;
    }
}
