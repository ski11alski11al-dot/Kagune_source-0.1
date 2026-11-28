package dev.kagune.common;

/** Четыре типа кагуне. Перезарядки в тиках (20 тиков = 1 с), ни одна не больше 30 с. */
public enum KaguneType {
    //            id         R     G     B     перезарядки способностей 1..5
    RINKAKU("rinkaku", 0.48f, 0.03f, 0.06f, new int[]{80, 200, 160, 500, 600}),     // 4 / 10 / 8 / 25 / 30 с
    UKAKU("ukaku", 0.60f, 0.07f, 0.30f, new int[]{100, 160, 360, 500, 600}),        // 5 /  8 / 18 / 25 / 30 с
    KOUKAKU("koukaku", 0.27f, 0.42f, 0.65f, new int[]{400, 300, 500, 360, 600}),    // 20 / 15 / 25 / 18 / 30 с
    NORO("noro", 0.30f, 0.08f, 0.45f, new int[]{80, 200, 400, 440, 600});           // 4 / 10 / 20 / 22 / 30 с

    public final String id;
    public final float r, g, b;
    public final int[] cooldown;

    KaguneType(String id, float r, float g, float b, int[] cooldown) {
        this.id = id; this.r = r; this.g = g; this.b = b; this.cooldown = cooldown;
    }

    public static KaguneType byIndex(int i) {
        KaguneType[] v = values();
        return i >= 0 && i < v.length ? v[i] : null;
    }
}
