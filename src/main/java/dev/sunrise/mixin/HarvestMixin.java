package dev.sunrise.mixin;

import dev.sunrise.Rewards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Compare the plant before and after a completed action, including modded right-click harvests. */
@Mixin(ServerPlayerGameMode.class)
abstract class HarvestMixin {
    @Unique private BlockState sunrise$broken;
    @Unique private BlockState sunrise$used;

    @Inject(method = {"destroyBlock", "m_9280_"}, at = @At("HEAD"), remap = false)
    private void sunrise$beforeBreak(BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        var mode = (ServerPlayerGameMode)(Object)this;
        sunrise$broken = mode.isSurvival() ? mode.level.getBlockState(pos) : null;
    }

    @Inject(method = {"destroyBlock", "m_9280_"}, at = @At("RETURN"), remap = false)
    private void sunrise$afterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) Rewards.harvested(((ServerPlayerGameMode)(Object)this).level, pos, sunrise$broken, true);
        sunrise$broken = null;
    }

    @Inject(method = {"useItemOn", "m_7179_"}, at = @At("HEAD"), remap = false)
    private void sunrise$beforeUse(ServerPlayer p, Level level, ItemStack stack, InteractionHand hand,
                                  BlockHitResult hit, CallbackInfoReturnable<InteractionResult> ci) {
        sunrise$used = ((ServerPlayerGameMode)(Object)this).isSurvival() ? level.getBlockState(hit.getBlockPos()) : null;
    }

    @Inject(method = {"useItemOn", "m_7179_"}, at = @At("RETURN"), remap = false)
    private void sunrise$afterUse(ServerPlayer p, Level level, ItemStack stack, InteractionHand hand,
                                 BlockHitResult hit, CallbackInfoReturnable<InteractionResult> ci) {
        if (ci.getReturnValue().consumesAction()) Rewards.harvested(p.serverLevel(), hit.getBlockPos(), sunrise$used, false);
        sunrise$used = null;
    }
}
