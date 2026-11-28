package dev.kagune.server;

import dev.kagune.common.CrystalEntity;
import dev.kagune.common.KaguneType;
import dev.kagune.common.PlayerData;
import dev.kagune.net.AnimPacket;
import dev.kagune.net.CooldownPacket;
import dev.kagune.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/** Все 20 активных способностей (по 5 на тип) и система перезарядки. */
public final class Abilities {
    private Abilities() { }

    private interface Task { boolean tick(); }
    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> NEW = new ArrayList<>();
    /** Оставшаяся перезарядка в тиках, по игроку и слоту. Общая для колеса и клавиш. */
    public static final Map<UUID, int[]> CD = new HashMap<>();
    private static final Random R = new Random();

    public static void tickTasks() {
        TASKS.addAll(NEW); NEW.clear();
        TASKS.removeIf(Task::tick);
    }

    /** Идёт на 1 тик; у Ринкаку при здоровье < 50% — втрое быстрее. */
    public static void tickCooldowns(ServerPlayer p) {
        int[] cd = CD.get(p.getUUID());
        if (cd == null) return;
        int step = (PlayerData.getType(p) == KaguneType.RINKAKU && Passives.low(p, 0.5f)) ? 3 : 1;
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i] = Math.max(0, cd[i] - step);
    }

    public static void use(ServerPlayer p, int slot) {
        KaguneType type = PlayerData.getType(p);
        if (type == null) { p.displayClientMessage(Component.translatable("message.kagune.none"), true); return; }
        if (!p.isAlive()) return;
        int[] cd = CD.computeIfAbsent(p.getUUID(), k -> new int[5]);
        if (cd[slot] > 0) {
            p.displayClientMessage(Component.translatable("message.kagune.cooldown", String.format("%.1f", cd[slot] / 20f)), true);
            return;
        }
        float m = (type == KaguneType.RINKAKU && Passives.low(p, 0.5f)) ? 1.5f : 1f;   // +50% урона у Ринкаку
        boolean ok = switch (type) {
            case RINKAKU -> rinkaku(p, slot, m);
            case UKAKU -> ukaku(p, slot);
            case KOUKAKU -> koukaku(p, slot);
            case NORO -> noro(p, slot);
        };
        if (!ok) { p.displayClientMessage(Component.translatable("message.kagune.notarget"), true); return; }
        cd[slot] = type.cooldown[slot];
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new CooldownPacket(slot, cd[slot]));
        p.swing(InteractionHand.MAIN_HAND, true);
    }

    // ================================================================= РИНКАКУ
    private static boolean rinkaku(ServerPlayer p, int slot, float m) {
        ServerLevel l = p.serverLevel();
        KaguneType T = KaguneType.RINKAKU;
        Vec3 look = p.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        final Vec3 fr = right;
        switch (slot) {
            case 0 -> {   // Кровавый шквал: 8 ударов, щупальца по очереди справа и слева
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 3 == 0) {
                        int i = t[0] / 3;
                        double side = (i % 2 == 0) ? 1 : -1;
                        Vec3 tgt = p.getEyePosition().add(p.getLookAngle().scale(3.4)).add(fr.scale(1.5 * side)).add(0, -0.4, 0);
                        Util.anim(p, AnimPacket.REACH, 6, tgt, i % 4);
                        Util.sound(l, tgt, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.7f);
                        for (LivingEntity e : Util.cone(p, 4.6, 65)) {
                            Util.hurt(p, e, 2f * m);
                            Util.burst(l, Util.dust(T, 1.3f), Util.center(e), 6, 0.3, 0.05);
                        }
                    }
                    return ++t[0] >= 24;
                });
                return true;
            }
            case 1 -> {   // Хватка хищника
                LivingEntity e = Util.aimed(p, 13, 28);
                if (e == null) return false;
                grab(p, e, 5f * m, T);
                return true;
            }
            case 2 -> {   // Кагуне-крюк
                Vec3 eye = p.getEyePosition();
                var hit = l.clip(new ClipContext(eye, eye.add(look.scale(28)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.MISS) return false;
                Vec3 H = hit.getLocation();
                Util.anim(p, AnimPacket.REACH, 14, H, 0);
                Util.sound(l, eye, SoundEvents.CHAIN_PLACE, 1f, 0.7f);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    Vec3 d = H.subtract(p.getEyePosition());
                    if (t[0] >= 2) {
                        if (d.length() < 2.4 || t[0] > 32) { p.setDeltaMovement(p.getDeltaMovement().scale(0.3)); p.hurtMarked = true; return true; }
                        p.setDeltaMovement(d.normalize().scale(1.15));
                        p.hurtMarked = true;
                        p.fallDistance = 0;
                    }
                    t[0]++;
                    return false;
                });
                return true;
            }
            case 3 -> {   // Кровавый разлом
                Util.anim(p, AnimPacket.SLAM, 16, Vec3.ZERO, -1);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (++t[0] == 8) {
                        Vec3 c = p.position();
                        Util.sound(l, c, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.4f);
                        for (int k = 0; k < 36; k++) {
                            double a = k * Math.PI / 18;
                            Util.burst(l, Util.dust(T, 1.6f), c.add(Math.cos(a) * 5, 0.2, Math.sin(a) * 5), 2, 0.2, 0.02);
                        }
                        for (LivingEntity e : Util.near(p, 6.5)) {
                            Util.hurt(p, e, 12f * m);
                            Util.push(e, c, 1.0, 0.4);
                        }
                        return true;
                    }
                    return false;
                });
                return true;
            }
            default -> {  // Кровавый апокалипсис: 14 ударов по ближайшим
                if (Util.near(p, 9).isEmpty()) return false;
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 3 == 0) {
                        List<LivingEntity> ts = Util.near(p, 9);
                        if (!ts.isEmpty()) {
                            LivingEntity e = ts.get(Math.min(ts.size() - 1, R.nextInt(Math.min(3, ts.size()))));
                            Util.anim(p, AnimPacket.REACH, 6, Util.center(e), (t[0] / 3) % 4);
                            Util.hurt(p, e, 6f * m);
                            Util.burst(l, Util.dust(T, 1.5f), Util.center(e), 10, 0.35, 0.08);
                            Util.sound(l, Util.center(e), SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.6f);
                        }
                    }
                    return ++t[0] >= 42;
                });
                return true;
            }
        }
    }

    /** Общий захват: щупальца тянут цель к игроку. */
    private static void grab(ServerPlayer p, LivingEntity e, float dmg, KaguneType T) {
        ServerLevel l = p.serverLevel();
        Util.anim(p, AnimPacket.REACH, 14, Util.center(e), 0);
        Util.anim(p, AnimPacket.REACH, 14, Util.center(e), 1);
        Util.sound(l, p.position(), SoundEvents.CHAIN_HIT, 1f, 0.6f);
        int[] t = {0};
        NEW.add(() -> {
            if (!p.isAlive() || !e.isAlive()) return true;
            Vec3 to = p.position().add(p.getLookAngle().scale(1.6));
            Vec3 d = to.subtract(e.position());
            if (t[0] >= 2) { e.setDeltaMovement(d.length() < 0.8 ? Vec3.ZERO : d.normalize().scale(0.9)); e.hurtMarked = true; }
            Util.burst(l, Util.dust(T, 1.1f), Util.center(e), 2, 0.3, 0.02);
            if (++t[0] >= 11) {
                Util.hurt(p, e, dmg);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                return true;
            }
            return false;
        });
    }

    // ================================================================= УКАКУ
    private static CrystalEntity crystal(ServerPlayer p, Vec3 pos, Vec3 dir, double speed, float dmg, double grav, float aoe) {
        CrystalEntity c = CrystalEntity.create(p.level());
        c.setOwner(p);
        c.damage = dmg; c.gravity = grav; c.aoe = aoe;
        c.setPos(pos.x, pos.y, pos.z);
        c.shoot(dir.x, dir.y, dir.z, (float) speed, 0f);
        p.level().addFreshEntity(c);
        return c;
    }

    private static Vec3 rotY(Vec3 v, double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    private static boolean ukaku(ServerPlayer p, int slot) {
        ServerLevel l = p.serverLevel();
        KaguneType T = KaguneType.UKAKU;
        Vec3 look = p.getLookAngle();
        switch (slot) {
            case 0 -> {   // Кристальный залп
                Util.anim(p, AnimPacket.FLARE, 12, Vec3.ZERO, -1);
                Vec3 o = p.getEyePosition().add(look.scale(0.8)).add(0, 0.1, 0);
                for (int k = -2; k <= 2; k++) crystal(p, o, rotY(look, k * 8), 1.9, 4f, 0, 0);
                Util.sound(l, o, SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 1.4f);
                return true;
            }
            case 1 -> {   // Воздушный рывок
                Util.anim(p, AnimPacket.SWEEP, 10, Vec3.ZERO, -1);
                Vec3 dir = new Vec3(look.x, Mth.clamp(look.y * 0.5, -0.2, 0.5), look.z).normalize();
                Util.sound(l, p.position(), SoundEvents.ELYTRA_FLYING, 1f, 1.3f);
                Set<Integer> hit = new HashSet<>();
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    p.setDeltaMovement(dir.scale(1.7)); p.hurtMarked = true; p.fallDistance = 0;
                    Util.burst(l, Util.dust(T, 1.2f), p.position().add(0, 1, 0), 4, 0.3, 0.04);
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.8), x -> Util.valid(x, p)))
                        if (hit.add(e.getId())) Util.hurt(p, e, 3f);
                    return ++t[0] >= 8;
                });
                return true;
            }
            case 2 -> {   // Крылья бури: вращающиеся кристаллы 5 с
                Util.anim(p, AnimPacket.ORBIT, 100, Vec3.ZERO, -1);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 4 == 0) {
                        Vec3 c = p.position().add(0, 1, 0);
                        for (LivingEntity e : Util.near(p, 3.4)) { Util.hurt(p, e, 2.5f); Util.push(e, c, 0.45, 0.15); }
                        double a = t[0] * 0.5;
                        for (int k = 0; k < 6; k++)
                            Util.burst(l, Util.dust(T, 1.0f), c.add(Math.cos(a + k * Math.PI / 3) * 1.6, 0, Math.sin(a + k * Math.PI / 3) * 1.6), 1, 0.05, 0);
                    }
                    return ++t[0] >= 100;
                });
                return true;
            }
            case 3 -> {   // Кристальный шторм: 24 кристалла за секунду
                Util.anim(p, AnimPacket.FLARE, 26, Vec3.ZERO, -1);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    Vec3 lk = p.getLookAngle();
                    Vec3 d = rotY(lk, (R.nextDouble() - 0.5) * 50).add(0, (R.nextDouble() - 0.5) * 0.35, 0).normalize();
                    crystal(p, p.getEyePosition().add(lk.scale(0.8)), d, 2.1, 5f, 0, 0);
                    if (t[0] % 4 == 0) Util.sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 0.7f, 1.1f);
                    return ++t[0] >= 24;
                });
                return true;
            }
            default -> {  // Метеоритный дождь
                Vec3 eye = p.getEyePosition();
                var hit = l.clip(new ClipContext(eye, eye.add(look.scale(40)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 c = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(26)) : hit.getLocation();
                Util.anim(p, AnimPacket.FLARE, 24, Vec3.ZERO, -1);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 3 == 0) {
                        Vec3 s = c.add((R.nextDouble() - 0.5) * 12, 24 + R.nextDouble() * 4, (R.nextDouble() - 0.5) * 12);
                        crystal(p, s, new Vec3(0.04 * (R.nextDouble() - 0.5), -1, 0.04 * (R.nextDouble() - 0.5)), 1.4, 7f, 0.03, 2.2f);
                    }
                    return ++t[0] >= 60;
                });
                Util.sound(l, eye, SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 0.5f);
                return true;
            }
        }
    }

    // ================================================================= КОУКАКУ
    private static boolean koukaku(ServerPlayer p, int slot) {
        ServerLevel l = p.serverLevel();
        KaguneType T = KaguneType.KOUKAKU;
        switch (slot) {
            case 0, 4 -> {   // Клинок разрушения / Абсолютное крушение
                boolean big = slot == 4;
                Util.anim(p, AnimPacket.BLADE, big ? 26 : 18, Vec3.ZERO, big ? 1 : 0);
                int[] t = {0};
                int hitAt = big ? 15 : 9;
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (++t[0] == hitAt) {
                        Vec3 c = p.position();
                        Util.sound(l, c, SoundEvents.ANVIL_LAND, 1f, big ? 0.5f : 0.8f);
                        Util.sound(l, c, SoundEvents.GENERIC_EXPLODE, 0.6f, 0.9f);
                        List<LivingEntity> hit = big ? Util.cone(p, 7.0, 110) : Util.cone(p, 5.6, 55);
                        for (LivingEntity e : hit) {
                            Util.hurt(p, e, big ? 25f : 18f);
                            Util.push(e, c, big ? 1.3 : 0.9, big ? 0.7 : 0.35);
                            Util.burst(l, Util.dust(T, 1.6f), Util.center(e), 10, 0.4, 0.1);
                        }
                        Vec3 f = p.getLookAngle();
                        for (int k = 1; k <= (big ? 6 : 4); k++)
                            Util.burst(l, Util.dust(T, 1.8f), c.add(f.x * k, 0.5, f.z * k), 6, 0.5, 0.05);
                        return true;
                    }
                    return false;
                });
                return true;
            }
            case 1 -> {   // Стена защиты: сильное снижение входящего урона
                Util.anim(p, AnimPacket.GUARD, 120, Vec3.ZERO, -1);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 2));
                Util.sound(l, p.position(), SoundEvents.IRON_GOLEM_REPAIR, 1f, 0.8f);
                return true;
            }
            case 2 -> {   // Землетрясение
                Util.anim(p, AnimPacket.QUAKE, 16, Vec3.ZERO, -1);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (++t[0] == 8) {
                        Vec3 c = p.position();
                        Util.sound(l, c, SoundEvents.GENERIC_EXPLODE, 1f, 0.6f);
                        BlockPos below = p.blockPosition().below();
                        for (int k = 0; k < 40; k++) {
                            double a = R.nextDouble() * Math.PI * 2, d = 1 + R.nextDouble() * 6;
                            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, l.getBlockState(below)),
                                    c.x + Math.cos(a) * d, c.y + 0.2, c.z + Math.sin(a) * d, 4, 0.2, 0.3, 0.2, 0.1);
                        }
                        for (LivingEntity e : Util.near(p, 7.5)) {
                            Util.hurt(p, e, 10f);
                            Util.push(e, c, 1.4, 0.5);
                            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                        }
                        return true;
                    }
                    return false;
                });
                return true;
            }
            default -> {  // Стальной бастион: поглощение + сопротивление
                Util.anim(p, AnimPacket.ARMOR, 160, Vec3.ZERO, -1);
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 1));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
                Util.sound(l, p.position(), SoundEvents.ANVIL_PLACE, 1f, 0.7f);
                return true;
            }
        }
    }

    // ================================================================= НОРО
    private static boolean noro(ServerPlayer p, int slot) {
        ServerLevel l = p.serverLevel();
        KaguneType T = KaguneType.NORO;
        switch (slot) {
            case 0 -> {   // Укус чудовища: 4 щупальца по очереди
                LivingEntity e0 = Util.aimed(p, 8, 40);
                if (e0 == null) return false;
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 5 == 0 && e0.isAlive()) {
                        int i = t[0] / 5;
                        Util.anim(p, AnimPacket.REACH, 7, Util.center(e0), i);
                        Util.hurt(p, e0, 3f);
                        Util.burst(l, Util.dust(T, 1.3f), Util.center(e0), 8, 0.3, 0.06);
                        Util.sound(l, Util.center(e0), SoundEvents.PLAYER_ATTACK_CRIT, 0.7f, 0.6f);
                    }
                    return ++t[0] >= 20;
                });
                return true;
            }
            case 1 -> {   // Пожирающий захват
                LivingEntity e = Util.aimed(p, 13, 28);
                if (e == null) return false;
                grab(p, e, 4f, T);
                return true;
            }
            case 2 -> {   // Регенерация
                Util.anim(p, AnimPacket.CURL, 30, Vec3.ZERO, -1);
                Util.sound(l, p.position(), SoundEvents.PLAYER_BURP, 0.6f, 0.6f);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    p.heal(0.5f);
                    if (t[0] % 3 == 0) Util.burst(l, Util.dust(T, 1.0f), p.position().add(0, 1, 0), 4, 0.4, 0.03);
                    return ++t[0] >= 20;
                });
                return true;
            }
            case 3 -> {   // Плоть бездны: урон + лечение
                if (Util.near(p, 7).isEmpty()) return false;
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (t[0] % 5 == 0) {
                        List<LivingEntity> ts = Util.near(p, 7);
                        for (int i = 0; i < Math.min(4, ts.size()); i++) {
                            LivingEntity e = ts.get(i);
                            Util.anim(p, AnimPacket.REACH, 8, Util.center(e), i);
                            Util.hurt(p, e, 2.5f);
                            p.heal(1.0f);
                            Util.burst(l, Util.dust(T, 1.2f), Util.center(e), 6, 0.3, 0.05);
                        }
                    }
                    return ++t[0] >= 60;
                });
                return true;
            }
            default -> {  // Пожирание: все четыре щупальца разом
                List<LivingEntity> ts = Util.near(p, 9);
                if (ts.isEmpty()) return false;
                for (int i = 0; i < 4; i++) Util.anim(p, AnimPacket.REACH, 12, Util.center(ts.get(i % ts.size())), i);
                Util.sound(l, p.position(), SoundEvents.RAVAGER_ROAR, 0.8f, 0.7f);
                int[] t = {0};
                NEW.add(() -> {
                    if (!p.isAlive()) return true;
                    if (++t[0] == 7) {
                        for (int i = 0; i < Math.min(4, ts.size()); i++) {
                            LivingEntity e = ts.get(i);
                            if (!e.isAlive()) continue;
                            Util.hurt(p, e, 12f);
                            Util.burst(l, Util.dust(T, 1.6f), Util.center(e), 14, 0.4, 0.1);
                        }
                        return true;
                    }
                    return false;
                });
                return true;
            }
        }
    }
}
