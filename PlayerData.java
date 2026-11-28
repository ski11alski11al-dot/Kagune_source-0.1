package dev.kagune.common;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Данные кагуне игрока хранятся в его persistent-NBT и переживают смерть и перезаход. */
public final class PlayerData {
    private static final String TYPE = "kagune_type", CRAWL = "kagune_crawl";
    private PlayerData() { }

    public static KaguneType getType(Player p) {
        CompoundTag t = p.getPersistentData();
        return t.contains(TYPE) ? KaguneType.byIndex(t.getInt(TYPE)) : null;
    }
    public static void setType(Player p, KaguneType type) { p.getPersistentData().putInt(TYPE, type.ordinal()); }
    public static boolean isCrawl(Player p) { return p.getPersistentData().getBoolean(CRAWL); }
    public static void setCrawl(Player p, boolean v) { p.getPersistentData().putBoolean(CRAWL, v); }

    /** При смерти тип сохраняется, режим передвижения — нет. */
    public static void copyOnDeath(Player from, Player to) {
        KaguneType t = getType(from);
        if (t != null) setType(to, t);
        setCrawl(to, false);
    }
}
