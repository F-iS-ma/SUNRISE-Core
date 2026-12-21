package dev.sunrise.mixin;

import com.google.gson.JsonElement;
import dev.sunrise.Rewards;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.storage.loot.LootDataType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

@Mixin(LootDataType.class)
abstract class LootMixin {
    // Forge 47's three-argument deserializer sees datapacks as well as built-in tables.
    @Inject(method = "deserialize", at = @At("HEAD"), remap = false)
    private void sunrise$load(ResourceLocation id, JsonElement json, ResourceManager resources,
                              CallbackInfoReturnable<Optional<?>> ci) {
        if ((Object) this == LootDataType.TABLE && json.isJsonObject()) Rewards.adjust(id, json.getAsJsonObject());
    }
}
