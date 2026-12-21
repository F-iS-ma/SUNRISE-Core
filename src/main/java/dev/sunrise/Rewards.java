package dev.sunrise;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Publish the common drop probability only after a successful data reload. */
public final class Rewards {
    private static final class Load {
        final RewardPolicy policy;
        final Item token;
        volatile int weight;
        Load(RewardPolicy policy, Item token) {
            this.policy = policy;
            this.token = token;
        }
    }

    private record Plant(ResourceLocation dimension, BlockPos pos) {}
    private static final RewardWindow<Plant> plants = new RewardWindow<>();
    private final RewardWindow<UUID> deaths = new RewardWindow<>();
    private static volatile Load loading;
    private static Load active;
    private static String error;
    private final Path dir;

    Rewards(Path dir) { this.dir = dir; }

    @SubscribeEvent public void prepare(AddReloadListenerEvent event) {
        RewardPolicy policy;
        try {
            policy = Config.rewards(dir);
            error = null;
        } catch (IOException e) {
            error = e.getMessage();
            LogUtils.getLogger().error("SUNRISE rewards.properties invalid: {}", error);
            policy = active == null ? null : active.policy;
        }
        Item token = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(RewardPolicy.TOKEN));
        if (!ModList.get().isLoaded("backpacked") || token == Items.AIR || token == null) {
            LogUtils.getLogger().warn("SUNRISE token rewards disabled: Backpacked or {} missing", RewardPolicy.TOKEN);
            token = null;
        }
        loading = policy == null ? null : new Load(policy, token);
    }

    public static void adjust(ResourceLocation id, JsonObject table) {
        Load load = loading;
        if (load == null) return;
        try {
            int weight = LootAdjustments.apply(id.toString(), table, load.policy, load.token != null);
            if (id.equals(BuiltInLootTables.FISHING_TREASURE)) load.weight = weight;
        } catch (RuntimeException error) {
            // Nonstandard entries are left to the mod that owns their JSON format.
            LogUtils.getLogger().warn("SUNRISE could not adjust loot table {}", id, error);
        }
    }

    @SubscribeEvent public void start(ServerStartingEvent event) {
        activate(event.getServer().getLootData().getLootTable(BuiltInLootTables.FISHING_TREASURE));
    }

    @SubscribeEvent public void reload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null)
            activate(event.getPlayerList().getServer().getLootData().getLootTable(BuiltInLootTables.FISHING_TREASURE));
    }

    @SubscribeEvent public void stop(ServerStoppedEvent event) {
        active = loading = null;
    }

    private static void activate(LootTable treasure) {
        active = loading;
        if (active != null) {
            if (treasure == LootTable.EMPTY) active.weight = 0;
            if (active.token != null && active.policy.tokens() && active.policy.tokenWeight() > 0 && active.weight == 0)
                LogUtils.getLogger().warn("SUNRISE token rewards disabled: check treasure pool, rolls or existing token");
        }
        LogUtils.getLogger().info("SUNRISE rewards {}", status());
    }

    static String status() {
        String problem = error == null ? "" : " 설정 오류 " + error;
        if (active == null) return "inactive" + problem;
        RewardPolicy policy = active.policy;
        return "fishingBooks=" + policy.fishingBooks() + " structureBooks=" + policy.structureBooks()
            + " multiplier=" + policy.bookMultiplier() + " tokens=" + (active.weight > 0)
            + " weight=" + policy.tokenWeight() + " otherWeight=" + active.weight
            + " B=" + policy.baseTreasureChance() + " T=" + policy.conditional(active.weight)
            + " P=" + policy.probability(active.weight) + problem;
    }

    private static boolean roll(ServerLevel level) {
        double chance = active.policy.probability(active.weight);
        return chance > 0 && RewardPolicy.wins(chance, level.random.nextDouble());
    }

    private static ItemStack reward() {
        return new ItemStack(active.token, active.policy.tokenCount());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void drops(LivingDropsEvent event) {
        if (active == null || active.weight == 0 || !(event.getEntity() instanceof Mob mob)
                || !(mob instanceof Enemy) || !(mob.level() instanceof ServerLevel level)) return;
        String id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()));
        if (!active.policy.monster(id, level.dimension().location().toString(),
                event.getSource().getEntity() instanceof ServerPlayer)) return;
        if (!deaths.first(level.getServer().getTickCount(), mob.getUUID())) return;
        if (event.getDrops().stream().noneMatch(drop -> drop.getItem().is(active.token)) && roll(level))
            event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY(), mob.getZ(), reward()));
    }

    private static boolean mature(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock().getStateDefinition().getProperty("age") instanceof IntegerProperty age)
            return state.getValue(age).equals(java.util.Collections.max(age.getPossibleValues()));
        return false;
    }

    public static void harvested(ServerLevel level, BlockPos pos, BlockState before, boolean broken) {
        if (active == null || active.weight == 0 || before == null) return;
        String id = String.valueOf(ForgeRegistries.BLOCKS.getKey(before.getBlock()));
        if (!active.policy.crops().contains(id)) return;
        BlockState after = level.getBlockState(pos);
        boolean reset = after.is(before.getBlock()) && !mature(after);
        boolean removed = !after.is(before.getBlock()) && (broken || after.isAir());
        if (!active.policy.harvest(id, mature(before), reset || removed)) return;
        if (plants.first(level.getServer().getTickCount(), new Plant(level.dimension().location(), pos.immutable()))
                && roll(level)) Block.popResource(level, pos, reward());
    }
}
