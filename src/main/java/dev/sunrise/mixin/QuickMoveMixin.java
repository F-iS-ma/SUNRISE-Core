package dev.sunrise.mixin;

import dev.sunrise.ServerRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({InventoryMenu.class, CraftingMenu.class, MerchantMenu.class})
abstract class QuickMoveMixin {
    // One shift click can call quickMoveStack repeatedly, consuming one recipe each time.
    @Inject(method = {"quickMoveStack", "m_7648_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void sunrise$quickMove(Player player, int index, CallbackInfoReturnable<ItemStack> ci) {
        if (ServerRules.denyClick((AbstractContainerMenu)(Object)this, index, 0, ClickType.QUICK_MOVE, player))
            ci.setReturnValue(ItemStack.EMPTY);
    }
}
