package dev.sunrise.mixin;

import dev.sunrise.ServerRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentMenu.class)
abstract class EnchantmentMixin {
    @Inject(method = {"clickMenuButton", "m_6366_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void sunrise$enchant(Player player, int offer, CallbackInfoReturnable<Boolean> ci) {
        if (ServerRules.denyEnchant((EnchantmentMenu)(Object)this, player)) ci.setReturnValue(false);
    }
}
