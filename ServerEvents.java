package dev.kagune.server;

import dev.kagune.KaguneMod;
import dev.kagune.net.Sync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = KaguneMod.MODID)
public class ServerEvents {
    @SubscribeEvent
    public static void clone(PlayerEvent.Clone e) {
        dev.kagune.common.PlayerData.copyOnDeath(e.getOriginal(), e.getEntity());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            dev.kagune.common.PlayerData.setCrawl(p, false);   // режим передвижения не переживает перезаход
            Sync.SURFACE.remove(p.getUUID());
            Sync.broadcast(p);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        Abilities.CD.remove(e.getEntity().getUUID());
        Sync.SURFACE.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { Sync.SURFACE.remove(p.getUUID()); Sync.broadcast(p); }
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Sync.broadcast(p);
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking e) {
        if (e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer target) Sync.sendTo(viewer, target);
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) Abilities.tickTasks();
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level().isClientSide || !(e.player instanceof ServerPlayer p)) return;
        Abilities.tickCooldowns(p);
        Passives.tick(p);
    }
}
