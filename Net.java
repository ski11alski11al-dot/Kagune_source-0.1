package dev.kagune.net;

import dev.kagune.KaguneMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String PV = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(KaguneMod.MODID, "main"), () -> PV, PV::equals, PV::equals);

    public static void init() {
        int id = 0;
        CHANNEL.registerMessage(id++, UsePacket.class, UsePacket::encode, UsePacket::decode, UsePacket::handle);
        CHANNEL.registerMessage(id++, CrawlPacket.class, CrawlPacket::encode, CrawlPacket::decode, CrawlPacket::handle);
        CHANNEL.registerMessage(id++, SyncPacket.class, SyncPacket::encode, SyncPacket::decode, SyncPacket::handle);
        CHANNEL.registerMessage(id++, AnimPacket.class, AnimPacket::encode, AnimPacket::decode, AnimPacket::handle);
        CHANNEL.registerMessage(id++, CooldownPacket.class, CooldownPacket::encode, CooldownPacket::decode, CooldownPacket::handle);
    }
    private Net() { }
}
