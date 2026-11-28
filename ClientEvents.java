package dev.kagune.client;

import dev.kagune.KaguneMod;
import dev.kagune.common.KaguneType;
import dev.kagune.net.CrawlPacket;
import dev.kagune.net.Net;
import dev.kagune.net.UsePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = KaguneMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static boolean clinging = false;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        ClientData.tick();
        boolean ok = mc.player != null && mc.screen == null;
        KaguneType type = ClientData.localType();

        while (Keys.WHEEL.consumeClick()) if (ok && type != null) mc.setScreen(new WheelScreen(type));
        while (Keys.USE.consumeClick()) if (ok && type != null) Net.CHANNEL.sendToServer(new UsePacket(ClientData.selected));
        for (int i = 0; i < 5; i++)
            while (Keys.SKILL[i].consumeClick()) if (ok && type != null) Net.CHANNEL.sendToServer(new UsePacket(i));
        while (Keys.CRAWL.consumeClick()) {
            if (!ok || type == null) continue;
            ClientData.localCrawl = !ClientData.localCrawl;
            ClientData.localSurface = 0;
            Net.CHANNEL.sendToServer(new CrawlPacket(ClientData.localCrawl, 0));
            mc.player.displayClientMessage(Component.translatable(ClientData.localCrawl ? "message.kagune.crawl.on" : "message.kagune.crawl.off"), true);
        }
    }

    /** Движение по стенам и потолкам в режиме передвижения (клиентское, как у лестницы). */
    @SubscribeEvent
    public static void move(TickEvent.PlayerTickEvent e) {
        if (e.side != LogicalSide.CLIENT || e.phase != TickEvent.Phase.START || !(e.player instanceof LocalPlayer p)) return;
        Minecraft mc = Minecraft.getInstance();
        boolean active = ClientData.localCrawl && ClientData.localType() != null && !p.isSpectator()
                && !p.getAbilities().flying && !p.isFallFlying() && !p.isInWater() && p.getVehicle() == null;
        int surface = 0;
        if (active) {
            boolean up = mc.options.keyUp.isDown(), jump = mc.options.keyJump.isDown(), sneak = mc.options.keyShift.isDown();
            AABB bb = p.getBoundingBox();
            boolean wall = !p.level().noCollision(p, bb.inflate(0.12, 0, 0.12).deflate(0, 0.05, 0));
            boolean ceiling = !p.level().noCollision(p, new AABB(bb.minX + 0.05, bb.maxY, bb.minZ + 0.05, bb.maxX - 0.05, bb.maxY + 0.12, bb.maxZ - 0.05));
            Vec3 mv = p.getDeltaMovement();
            if (ceiling && jump && !sneak) {
                surface = 2;
                double yaw = Math.toRadians(p.getYRot());
                float f = p.input.forwardImpulse, s = p.input.leftImpulse;
                double mx = (-Math.sin(yaw) * f + Math.cos(yaw) * s) * 0.2;
                double mz = (Math.cos(yaw) * f + Math.sin(yaw) * s) * 0.2;
                p.setNoGravity(true);
                p.setDeltaMovement(mx, 0.02, mz);
                p.fallDistance = 0;
                clinging = true;
            } else if (wall && (up || jump || !p.onGround())) {
                surface = 1;
                p.setNoGravity(true);
                p.setDeltaMovement(mv.x, sneak ? -0.2 : (up || jump) ? 0.22 : 0, mv.z);
                p.fallDistance = 0;
                clinging = true;
            } else if (clinging) { p.setNoGravity(false); clinging = false; }
        } else if (clinging) { p.setNoGravity(false); clinging = false; }

        if (surface != ClientData.localSurface) {
            ClientData.localSurface = surface;
            Net.CHANNEL.sendToServer(new CrawlPacket(ClientData.localCrawl, surface));
        }
    }
}
