package dev.sunrise.mixin;

import dev.sunrise.ServerRules;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeMixin {
    @Inject(method = {"handleSetCreativeModeSlot", "m_5964_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void sunrise$creative(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        var player = ((ServerGamePacketListenerImpl)(Object)this).player;
        if (ServerRules.denyCreative(player, packet.getSlotNum(), packet.getItem())) ci.cancel();
    }
}
