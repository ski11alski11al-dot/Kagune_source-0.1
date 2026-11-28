package dev.kagune.client;

import dev.kagune.common.KaguneType;
import dev.kagune.net.AnimPacket;
import dev.kagune.net.CooldownPacket;
import dev.kagune.net.SyncPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class ClientData {
    public static class Anim { public int code, dur, limb; public double start; public Vec3 target; }
    public static class Info {
        public int type = -1; public boolean crawl; public int surface; public float blend;
        public final List<Anim> anims = new ArrayList<>();
    }

    private static final Map<Integer, Info> MAP = new HashMap<>();
    public static int selected = 0;
    public static boolean localCrawl = false;
    public static int localSurface = 0;
    public static final long[] END = new long[5];
    public static final int[] TOTAL = {80, 200, 160, 500, 600};

    public static Info get(int id) { return MAP.get(id); }

    public static KaguneType localType() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        Info i = MAP.get(mc.player.getId());
        return i == null ? null : KaguneType.byIndex(i.type);
    }

    public static void onSync(SyncPacket p) {
        Info i = MAP.computeIfAbsent(p.entityId, k -> new Info());
        i.type = p.type; i.crawl = p.crawl; i.surface = p.surface;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == p.entityId) { localCrawl = p.crawl; if (!p.crawl) localSurface = 0; }
    }

    public static void onAnim(AnimPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Info i = MAP.computeIfAbsent(p.entityId, k -> new Info());
        Anim a = new Anim();
        a.code = p.code; a.dur = Math.max(1, p.dur); a.limb = p.limb; a.target = p.target;
        a.start = mc.level.getGameTime();
        i.anims.add(a);
    }

    public static void onCooldown(CooldownPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || p.slot < 0 || p.slot > 4) return;
        END[p.slot] = mc.level.getGameTime() + p.ticks;
        TOTAL[p.slot] = p.ticks;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { MAP.clear(); return; }
        long now = mc.level.getGameTime();
        Iterator<Map.Entry<Integer, Info>> it = MAP.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Info> en = it.next();
            Info i = en.getValue();
            float target = i.crawl ? 1f : 0f;
            i.blend += Math.max(-0.12f, Math.min(0.12f, target - i.blend));
            i.anims.removeIf(a -> now - a.start >= a.dur);
        }
        // Ринкаку при здоровье < 50%: перезарядка втрое быстрее (визуально совпадает с сервером)
        if (mc.player != null && localType() == KaguneType.RINKAKU && mc.player.getHealth() < mc.player.getMaxHealth() * 0.5f) {
            for (int s = 0; s < 5; s++) if (END[s] > now) END[s] -= 2;
        }
    }
}
