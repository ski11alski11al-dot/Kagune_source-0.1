package dev.kagune.net;

import dev.kagune.client.ClientData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CooldownPacket {
    public final int slot, ticks;
    public CooldownPacket(int slot, int ticks) { this.slot = slot; this.ticks = ticks; }
    public static void encode(CooldownPacket m, FriendlyByteBuf b) { b.writeByte(m.slot); b.writeVarInt(m.ticks); }
    public static CooldownPacket decode(FriendlyByteBuf b) { return new CooldownPacket(b.readByte(), b.readVarInt()); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientData.onCooldown(this)));
        ctx.get().setPacketHandled(true);
    }
}
