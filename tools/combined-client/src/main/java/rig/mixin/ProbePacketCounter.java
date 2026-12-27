package rig.mixin;

import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rig.Benchmark;

@Mixin(ClientPacketListener.class)
abstract class ProbePacketCounter {
    @Inject(method = "handleBlockEntityData", at = @At("RETURN"))
    private void count(ClientboundBlockEntityDataPacket packet, CallbackInfo info) {
        if (packet.getPos().getY() < 100 || !packet.getTag().contains("Available")) return;
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), Minecraft.getInstance().level.registryAccess());
        try {
            ClientboundBlockEntityDataPacket.STREAM_CODEC.encode(buffer, packet);
            Benchmark.sent(buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
