package dev.sunrise.mixin;

import dev.sunrise.ServerRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class MenuMixin {
    // Forge has no cancellable event before vanilla mutates the slots and carried stack.
    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void sunrise$click(int index, int button, ClickType type, Player player, CallbackInfo ci) {
        if (ServerRules.denyClick((AbstractContainerMenu)(Object)this, index, button, type, player)) ci.cancel();
    }
}
