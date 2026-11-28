package dev.kagune.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kagune.KaguneMod;
import dev.kagune.client.ClientData;
import dev.kagune.common.KaguneType;
import dev.kagune.net.AnimPacket;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Процедурные модели и анимации четырёх кагуне.
 * Система координат: x — вправо, y — вверх, z — назад (спина), начало — у шеи игрока.
 */
final class KaguneRenderer {
    private static final ResourceLocation[] TEX = new ResourceLocation[4];
    private static final ResourceLocation TEETH = new ResourceLocation(KaguneMod.MODID, "textures/entity/teeth.png");
    static {
        for (KaguneType t : KaguneType.values()) TEX[t.ordinal()] = new ResourceLocation(KaguneMod.MODID, "textures/entity/" + t.id + ".png");
    }

    // корни щупалец на спине и их «спокойные» положения: дуга вокруг головы, кончики чуть выше неё
    private static final Vec3[] ROOT = {V(-0.17, -0.04, 0.15), V(0.17, -0.04, 0.15), V(-0.27, -0.32, 0.15), V(0.27, -0.32, 0.15)};
    private static final Vec3[] REST = {V(-0.45, 1.0, 0.5), V(0.45, 1.0, 0.5), V(-0.95, 0.5, 0.2), V(0.95, 0.5, 0.2)};
    private static final Vec3[] SLAM_END = {V(-1.5, -1.45, -1.2), V(1.5, -1.45, -1.2), V(-1.7, -1.45, 1.0), V(1.7, -1.45, 1.0)};

    private static final class Act { int code, limb; Vec3 target; float prog, env, hold; }

    private static final class Ctx {
        float t, swing, swingAmt; boolean sprint, air, climbing;
        ClientData.Info info; List<Act> acts = new ArrayList<>(); AbstractClientPlayer p; float pt;
        List<Vec3[]> teeth = new ArrayList<>();
    }

    private KaguneRenderer() { }

    private static Vec3 V(double x, double y, double z) { return new Vec3(x, y, z); }
    private static Vec3 lerp(Vec3 a, Vec3 b, double t) { return a.add(b.subtract(a).scale(t)); }
    private static float smooth(float x) { x = Mth.clamp(x, 0f, 1f); return x * x * (3 - 2 * x); }
    private static float env(float p) { return smooth(p / 0.25f) * (1 - smooth((p - 0.65f) / 0.35f)); }
    private static float hold(float p) { return smooth(p / 0.1f) * (1 - smooth((p - 0.9f) / 0.1f)); }

    static void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, ClientData.Info info,
                       float swing, float swingAmt, float pt, float age) {
        KaguneType type = KaguneType.byIndex(info.type);
        if (type == null) return;
        Ctx c = new Ctx();
        c.t = age; c.swing = swing; c.swingAmt = swingAmt; c.info = info; c.p = p; c.pt = pt;
        c.sprint = p.isSprinting(); c.air = !p.onGround() && info.surface == 0;
        c.climbing = info.surface == 1 && Math.abs(p.getY() - p.yo) > 0.02;
        double now = p.level().getGameTime() + pt;
        for (ClientData.Anim a : info.anims) {
            float prog = (float) ((now - a.start) / a.dur);
            if (prog < 0 || prog >= 1) continue;
            Act x = new Act();
            x.code = a.code; x.limb = a.limb; x.target = a.target; x.prog = prog; x.env = env(prog); x.hold = hold(prog);
            c.acts.add(x);
        }
        switch (type) {
            case RINKAKU, NORO -> {
                Geo g = new Geo(buf.getBuffer(RenderType.entityCutoutNoCull(TEX[type.ordinal()])), ps.last(), light);
                tentacles(c, g, type == KaguneType.NORO);
                if (!c.teeth.isEmpty()) {
                    Geo tg = new Geo(buf.getBuffer(RenderType.entityCutoutNoCull(TEETH)), ps.last(), light);
                    for (Vec3[] t : c.teeth) tg.segment(t[0], t[1], 0.03, 0.0, 3);
                }
            }
            case UKAKU -> wings(c, new Geo(buf.getBuffer(RenderType.entityTranslucent(TEX[type.ordinal()])), ps.last(), light));
            case KOUKAKU -> armor(c, new Geo(buf.getBuffer(RenderType.entityCutoutNoCull(TEX[type.ordinal()])), ps.last(), light));
        }
    }

    /** Мировая точка -> система координат слоя. */
    private static Vec3 toLocal(Ctx c, Vec3 world) {
        Vec3 pos = c.p.getPosition(c.pt).add(0, 1.501, 0);
        Vec3 d = world.subtract(pos);
        float by = Mth.rotLerp(c.pt, c.p.yBodyRotO, c.p.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 fwd = V(-Math.sin(by), 0, Math.cos(by)), right = V(-Math.cos(by), 0, -Math.sin(by));
        return V(d.dot(right), d.y, -d.dot(fwd));
    }

    // ------------------------------------------------------------------ положения «в покое», ходьбе, беге, прыжке
    private static Vec3 rest(Ctx c, int i) {
        double amp = c.sprint ? 2.0 : 1.0;
        double sx = Math.sin(c.t * 0.05 * amp + i * 1.7) * 0.08 * amp;
        double sy = Math.sin(c.t * 0.07 * amp + i) * 0.07 * amp;
        double sz = Math.cos(c.t * 0.045 * amp + i * 2.3) * 0.06 * amp;
        double sw = Math.sin(c.swing * 0.6662 + i * 1.2) * c.swingAmt;
        Vec3 b = REST[i];
        return V(b.x * (c.air ? 1.25 : 1) + sx, b.y + sy + (c.air ? 0.35 : 0) + (c.sprint ? 0.1 : 0),
                b.z + sz + sw * 0.28 + (c.sprint ? 0.35 * c.swingAmt : 0));
    }

    /** Куда конечность ставит «лапу» в режиме передвижения (земля / стена / потолок). */
    private static Vec3 crawlTip(Ctx c, int i) {
        double sx = (i % 2 == 0) ? -1 : 1;
        boolean front = i < 2;
        boolean moving = c.swingAmt > 0.05 || c.climbing;
        double phase = c.climbing ? c.t * 0.35 : c.swing * 0.9;
        double step = moving ? Math.sin(phase + ((i == 0 || i == 3) ? 0 : Math.PI)) : 0;
        switch (c.info.surface) {
            case 1: return V(sx * 0.6, (front ? 0.5 : -0.3) + step * 0.25, -0.9);
            case 2: return V(sx * (front ? 0.6 : 0.85), 0.95, (front ? -0.3 : 0.35) + step * 0.1);
            default: return V(sx * (front ? 0.75 : 0.9), -1.45 + Math.max(0, step) * 0.35, front ? -0.55 : 0.6);
        }
    }

    // ------------------------------------------------------------------ Ринкаку и Норо
    private static void tentacles(Ctx c, Geo g, boolean noro) {
        for (int i = 0; i < 4; i++) {
            Vec3 root = ROOT[i];
            Vec3 tip = rest(c, i);
            if (c.info.blend > 0.001f) tip = lerp(tip, crawlTip(c, i), c.info.blend);
            double reach = 0, mouth = noro ? 0.18 + 0.12 * Math.sin(c.t * 0.1 + i) : 0;
            for (Act a : c.acts) {
                if (a.code == AnimPacket.REACH && (a.limb < 0 || a.limb == i)) {
                    Vec3 tg = toLocal(c, a.target);
                    Vec3 d = tg.subtract(root);
                    double L = d.length();
                    if (L > 4.2) tg = root.add(d.scale(4.2 / L));
                    tip = lerp(tip, tg, a.env);
                    reach = Math.max(reach, a.env);
                    mouth = Math.max(mouth, a.env);
                } else if (a.code == AnimPacket.SLAM) {
                    Vec3 raised = V(REST[i].x * 1.3, 1.8, REST[i].z * 0.5);
                    Vec3 pos = a.prog < 0.35f ? lerp(tip, raised, smooth(a.prog / 0.35f))
                            : lerp(raised, SLAM_END[i], smooth((a.prog - 0.35f) / 0.12f));
                    double k = 1 - smooth((a.prog - 0.75f) / 0.25f);
                    tip = lerp(tip, pos, k);
                    reach = Math.max(reach, 0.5 * k);
                } else if (a.code == AnimPacket.CURL) {
                    tip = lerp(tip, V(Math.signum(root.x) * 0.32, -0.5 + 0.1 * i, -0.28), a.env);
                }
            }
            drawTentacle(c, g, noro, i, root, tip, reach, mouth);
        }
    }

    private static void drawTentacle(Ctx c, Geo g, boolean noro, int i, Vec3 root, Vec3 tip, double reach, double mouth) {
        double len = tip.subtract(root).length();
        Vec3 bd = V(Math.signum(root.x) * 0.35, 0.5, 0.2).normalize();
        boolean legs = c.info.blend > 0.5f && c.info.surface == 0;
        if (legs) bd = V(Math.signum(root.x) * 0.3, 1.0, 0.1).normalize();
        Vec3 ctrl = root.add(tip).scale(0.5).add(bd.scale(len * 0.45 * (1 - 0.85 * reach)));
        int N = 10;
        Vec3 prev = null, beforeTip = null;
        g.color(1, 1, 1, 1);
        for (int s = 0; s <= N; s++) {
            double u = s / (double) N, w = 1 - u;
            Vec3 p = root.scale(w * w).add(ctrl.scale(2 * w * u)).add(tip.scale(u * u));
            double wv = Math.sin(u * 5 + c.t * 0.15 + i * 1.3) * 0.035 * (1 - reach * 0.8) * Math.sin(Math.PI * u);
            p = p.add(wv * Math.cos(i), 0, wv * Math.sin(i));
            if (prev != null) {
                double u0 = (s - 1) / (double) N;
                double r0 = noro ? 0.13 * (1 - 0.45 * u0) : 0.075 * (1 - 0.82 * u0) + 0.006;
                double r1 = noro ? 0.13 * (1 - 0.45 * u) : 0.075 * (1 - 0.82 * u) + 0.006;
                g.segment(prev, p, r0, r1, 6);
            }
            if (s == N - 1) beforeTip = p;
            prev = p;
        }
        Vec3 d = prev.subtract(beforeTip).normalize();
        if (!noro) { g.segment(prev, prev.add(d.scale(0.14)), 0.012, 0.0, 6); return; }
        // Норо: пасть с зубами на конце щупальца
        Vec3 s = d.cross(V(0, 1, 0));
        s = s.lengthSqr() < 1e-4 ? V(1, 0, 0) : s.normalize();
        double th = 0.12 + mouth * 0.85;
        Vec3 mouthCenter = prev.add(d.scale(0.1));
        for (int sg = -1; sg <= 1; sg += 2) {
            double a = sg * th, ca = Math.cos(a), sa = Math.sin(a);
            Vec3 jd = d.scale(ca).add(s.cross(d).scale(sa)).add(s.scale(s.dot(d) * (1 - ca)));
            g.segment(prev, prev.add(jd.scale(0.27)), 0.075, 0.02, 4);
            for (int k = 1; k <= 3; k++) {
                Vec3 pb = prev.add(jd.scale(0.27 * k / 4.0));
                c.teeth.add(new Vec3[]{pb, pb.add(mouthCenter.subtract(pb).normalize().scale(0.075))});
            }
        }
    }

    // ------------------------------------------------------------------ Укаку: кристаллические крылья
    private static void feather(Geo g, Vec3 root, Vec3 dir, double len) {
        Vec3 mid = root.add(dir.scale(len * 0.4)), tip = root.add(dir.scale(len));
        g.color(0.58f, 0.07f, 0.18f, 0.92f);
        g.segment(root, mid, 0.025, 0.075, 4);
        g.color(0.52f, 0.16f, 0.62f, 0.94f);      // фиолетовый оттенок на кончиках
        g.segment(mid, tip, 0.075, 0.0, 4);
    }

    private static void wings(Ctx c, Geo g) {
        double spread = 0.12 + 0.04 * Math.sin(c.t * 0.08) + (c.air ? 0.3 : 0), sweep = 0, orbit = 0;
        for (Act a : c.acts) {
            if (a.code == AnimPacket.FLARE) spread = Math.max(spread, 0.55 + 0.45 * a.env);
            else if (a.code == AnimPacket.SWEEP) { sweep = Math.max(sweep, a.env); spread = Math.max(spread, 0.3 * a.env); }
            else if (a.code == AnimPacket.ORBIT) orbit = Math.max(orbit, a.hold);
        }
        if (orbit > 0) spread = Math.min(spread, 0.12) - 0.25 * orbit;
        spread += 0.35 * c.info.blend;
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            Vec3 root = V(sgn * 0.14, -0.12, 0.14);
            for (int f = 0; f < 5; f++) {
                double alpha = 0.12 + f * 0.34 + spread * 0.55 + Math.sin(c.t * 0.08 + f + sgn) * 0.035
                        + c.swingAmt * Math.sin(c.swing * 0.7 + f) * 0.05;
                Vec3 dir = V(sgn * Math.sin(alpha) * (1 - 0.5 * sweep), Math.cos(alpha) * (1 - 0.9 * sweep), 0.35 + 1.5 * sweep).normalize();
                feather(g, root, dir, (0.8 + 0.14 * f) * (1 + 0.35 * spread));
            }
        }
        if (orbit > 0.01) {
            for (int k = 0; k < 6; k++) {
                double ang = c.t * 0.22 + k * Math.PI / 3;
                Vec3 pos = V(Math.cos(ang) * 1.5 * orbit, -0.55 + Math.sin(c.t * 0.1 + k) * 0.15, Math.sin(ang) * 1.5 * orbit);
                g.color(0.58f, 0.07f, 0.18f, 0.92f);
                g.segment(pos.add(0, -0.38, 0), pos, 0.0, 0.1, 4);
                g.color(0.52f, 0.16f, 0.62f, 0.94f);
                g.segment(pos, pos.add(0, 0.38, 0), 0.1, 0.0, 4);
            }
        }
        legs(c, g, true);
    }

    /** Опорные «лапы» Укаку/Коукаку в режиме передвижения. */
    private static void legs(Ctx c, Geo g, boolean crystal) {
        double cb = c.info.blend;
        if (cb < 0.02) return;
        for (int i = 0; i < 4; i++) {
            double sx = (i % 2 == 0) ? -1 : 1;
            Vec3 root = V(sx * 0.2, -0.3, 0.12);
            Vec3 tip = lerp(root.add(0, -0.2, 0.1), crawlTip(c, i), cb);
            Vec3 knee = lerp(root, tip, 0.5).add(V(sx * 0.25, 0.4, 0.2));
            if (crystal) g.color(0.58f, 0.07f, 0.18f, 0.94f); else g.color(1, 1, 1, 1);
            g.segment(root, knee, 0.07, 0.06, 4);
            if (crystal) g.color(0.52f, 0.16f, 0.62f, 0.94f);
            g.segment(knee, tip, 0.06, crystal ? 0.0 : 0.035, 4);
            if (!crystal) g.plate(tip, V(0, 1, 0), V(1, 0, 0), 0.04, 0.09, 0.09);
        }
    }

    // ------------------------------------------------------------------ Коукаку: бронированная конструкция
    private static void armor(Ctx c, Geo g) {
        double guard = 0, slam = 0, armorK = 0, bladeProg = -1;
        boolean big = false;
        for (Act a : c.acts) {
            switch (a.code) {
                case AnimPacket.GUARD -> guard = Math.max(guard, a.hold);
                case AnimPacket.QUAKE -> slam = Math.max(slam, a.env);
                case AnimPacket.ARMOR -> armorK = Math.max(armorK, a.hold);
                case AnimPacket.BLADE -> { bladeProg = a.prog; big = a.limb == 1; }
                default -> { }
            }
        }
        double idleSway = Math.sin(c.t * 0.05) * 0.05, air = c.air ? 0.2 : 0;
        g.color(1, 1, 1, 1);
        g.plate(V(0, -0.35, 0.22), V(0, 1, 0), V(1, 0, 0), 0.42, 0.34, 0.05);            // спинная плита
        g.plate(V(0, 0.62 - 0.35 * guard, 0.24), V(0, 1, 0), V(1, 0, 0), 0.6, 0.06, 0.03); // хребет
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            boolean bladeSide = sgn == 1 && bladeProg >= 0;
            double a1 = 0.5 + idleSway * sgn + air, a2 = 0.95 - idleSway * sgn + air;
            if (!bladeSide) {
                Vec3 up1 = V(sgn * Math.sin(a1), Math.cos(a1), 0), sd1 = V(Math.cos(a1), -sgn * Math.sin(a1), 0);
                Vec3 c1 = V(sgn * 0.42, 0.12, 0.2), g1 = V(sgn * 0.38, -0.3, -0.45);
                Vec3 s1 = V(sgn * 0.7, -0.9, 0.2), us1 = V(sgn * 0.25, -1, 0);
                Vec3 cc = lerp(lerp(c1, g1, guard), s1, slam);
                Vec3 uu = lerp(lerp(up1, V(0, 1, 0), guard), us1, slam);
                g.plate(cc, uu, lerp(sd1, V(1, 0, 0), Math.max(guard, slam)), 0.5 + 0.1 * guard + 0.3 * slam, 0.14 + 0.22 * guard, 0.04);
                Vec3 up2 = V(sgn * Math.sin(a2), Math.cos(a2), 0), sd2 = V(Math.cos(a2), -sgn * Math.sin(a2), 0);
                Vec3 c2 = lerp(V(sgn * 0.62, -0.12, 0.16), V(sgn * 0.66, -0.4, -0.3), guard);
                g.plate(lerp(c2, V(sgn * 0.85, -0.8, 0.15), slam), lerp(up2, V(sgn * 0.3, -1, 0), slam), sd2, 0.4, 0.12 + 0.05 * guard, 0.035);
            }
        }
        if (bladeProg >= 0) blade(c, g, (float) bladeProg, big);
        if (armorK > 0.01) {
            g.color(1.25f, 1.25f, 1.4f, 1);
            double k = armorK;
            g.plate(V(0, -0.25, -0.17), V(0, 1, 0), V(1, 0, 0), 0.36 * k, 0.32 * k, 0.04);
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                g.plate(V(sgn * 0.4, 0.05, -0.02), V(sgn * 0.3, 1, 0), V(1, -sgn * 0.3, 0), 0.14 * k, 0.17 * k, 0.12 * k);
                g.plate(V(sgn * 0.12, -0.8, -0.14), V(0, 1, 0), V(1, 0, 0), 0.22 * k, 0.1 * k, 0.03);
            }
            g.color(1, 1, 1, 1);
        }
        legs(c, g, false);
    }

    /** Правая часть брони перестраивается в огромный клинок и делает удар сверху вниз. */
    private static void blade(Ctx c, Geo g, float prog, boolean big) {
        double psi;
        if (prog < 0.45f) psi = Mth.lerp(smooth(prog / 0.45f), -0.4, -1.1);
        else if (prog < 0.65f) psi = Mth.lerp(smooth((prog - 0.45f) / 0.2f), -1.1, 1.9);
        else psi = Mth.lerp(smooth((prog - 0.8f) / 0.2f), 1.9, -0.4);
        Vec3 dir = V(0.1, Math.cos(psi), -Math.sin(psi)).normalize();
        double grow = smooth(prog / 0.2f) * (1 - smooth((prog - 0.85f) / 0.15f));
        double len = (big ? 3.4 : 2.3) * grow, hw = big ? 0.3 : 0.17;
        if (len < 0.05) return;
        Vec3 origin = V(0.45, 0.1, 0.15);
        g.color(1.1f, 1.1f, 1.25f, 1);
        g.plate(origin.add(dir.scale(len / 2)), dir, V(1, 0, 0), len / 2, hw, 0.045);
        g.segment(origin.add(dir.scale(len)), origin.add(dir.scale(len + 0.5 * (big ? 1.5 : 1))), hw * 0.8, 0.0, 4);
        g.color(1, 1, 1, 1);
    }
}
