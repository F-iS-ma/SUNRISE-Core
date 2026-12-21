package dev.sunrise.mixin;

import dev.sunrise.ServerRules;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class VillagerMixin {
    @Inject(method = {"startTrading", "m_35536_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void sunrise$startTrading(Player player, CallbackInfo ci) {
        if (ServerRules.denyTrade(player)) ci.cancel();
    }
}
