package dev.kagune.server;

import dev.kagune.common.KaguneType;
import dev.kagune.common.PlayerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/** Пассивные способности (без перезарядки). */
public final class Passives {
    private static final UUID SPEED = UUID.fromString("a1d7c1f0-6a52-4b1f-9a0e-1e6c4a9b7d01");
    private static final UUID DAMAGE = UUID.fromString("a1d7c1f0-6a52-4b1f-9a0e-1e6c4a9b7d02");
    private static final UUID KNOCK = UUID.fromString("a1d7c1f0-6a52-4b1f-9a0e-1e6c4a9b7d03");
    private Passives() { }

    public static boolean low(ServerPlayer p, float frac) { return p.getHealth() < p.getMaxHealth() * frac; }

    private static void mod(ServerPlayer p, Attribute a, UUID id, String name, double v, AttributeModifier.Operation op, boolean on) {
        AttributeInstance inst = p.getAttribute(a);
        if (inst == null) return;
        AttributeModifier cur = inst.getModifier(id);
        if (on && cur == null) inst.addTransientModifier(new AttributeModifier(id, name, v, op));
        else if (!on && cur != null) inst.removeModifier(id);
    }

    private static void hidden(ServerPlayer p, MobEffect e, int amp) {
        MobEffectInstance cur = p.getEffect(e);
        if (cur == null || cur.getDuration() < 20 || cur.getAmplifier() < amp)
            p.addEffect(new MobEffectInstance(e, 40, amp, true, false, false));
    }

    public static void tick(ServerPlayer p) {
        KaguneType t = PlayerData.getType(p);
        boolean rin = t == KaguneType.RINKAKU && low(p, 0.5f);
        boolean uka = t == KaguneType.UKAKU && low(p, 0.5f);
        boolean kou = t == KaguneType.KOUKAKU && low(p, 0.4f);
        boolean nor = t == KaguneType.NORO && low(p, 0.3f);

        mod(p, Attributes.MOVEMENT_SPEED, SPEED, "kagune_speed", 0.3, AttributeModifier.Operation.MULTIPLY_TOTAL, rin || uka);
        mod(p, Attributes.ATTACK_DAMAGE, DAMAGE, "kagune_damage", 0.5, AttributeModifier.Operation.MULTIPLY_TOTAL, rin);
        mod(p, Attributes.KNOCKBACK_RESISTANCE, KNOCK, "kagune_knock", 0.6, AttributeModifier.Operation.ADDITION, kou);

        if (p.tickCount % 10 != 0) return;
        if (uka) hidden(p, MobEffects.JUMP, 1);
        if (kou) hidden(p, MobEffects.DAMAGE_RESISTANCE, 0);
        if (nor) { hidden(p, MobEffects.REGENERATION, 1); hidden(p, MobEffects.DAMAGE_RESISTANCE, 0); }
    }
}
