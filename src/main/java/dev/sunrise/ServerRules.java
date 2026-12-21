package dev.sunrise;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.*;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Dedicated-server event handlers and entry points used by the narrowly scoped menu hooks. */
public final class ServerRules {
    private static final String TRADE = "주민과 거래할 수 없습니다.";
    private static final String TABLE = "인챈트 테이블은 제작하거나 사용할 수 없습니다.";
    private static final String CRAFT_BAG = "배낭은 제작할 수 없습니다.";
    private static final String BAG = "배낭은 한 번에 하나만 소지할 수 있습니다.";
    private static final Map<UUID, Map<String, Long>> notices = new HashMap<>();
    private static RulePolicy policy = RulePolicy.DEFAULT;
    private static BackpackAccess bags;
    private static String error;
    private final Path dir;

    ServerRules(Path dir) { this.dir = dir; }

    static String status() {
        return policy + " Backpacked=" + (bags != null) + (error == null ? "" : " 설정 오류 " + error);
    }

    @SubscribeEvent public void start(ServerStartingEvent event) {
        policy = RulePolicy.DEFAULT;
        load(event.getServer());
    }

    @SubscribeEvent public void stop(ServerStoppedEvent event) {
        notices.clear();
        bags = null;
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        notices.remove(event.getEntity().getUUID());
    }

    // Forge posts this on /reload before constructing ClientboundUpdateRecipesPacket.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void sync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) load(event.getPlayerList().getServer());
    }

    private void load(MinecraftServer server) {
        try {
            policy = Config.rules(dir);
            error = null;
        } catch (IOException e) {
            error = e.getMessage();
            LogUtils.getLogger().error("SUNRISE rules.properties could not be applied. Check /sunrise rules status");
        }
        bags = policy.limitBackpacks() ? BackpackAccess.connect() : null;
        if (policy.blockEnchantingTables() || policy.blockBackpackCrafting()) {
            var manager = server.getRecipeManager();
            List<Recipe<?>> remaining = new ArrayList<>(manager.getRecipes());
            if (remaining.removeIf(r -> policy.rejectRecipe(
                    itemId(r.getResultItem(server.registryAccess())), r.getType() == RecipeType.CRAFTING))) {
                manager.replaceRecipes(remaining);
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!closeRestricted(player)) {
                // Re-evaluate a result that was already previewed when recipes changed.
                if (player.containerMenu instanceof CraftingMenu || player.containerMenu instanceof InventoryMenu) {
                    player.containerMenu.slotsChanged(player.getInventory());
                    player.containerMenu.sendAllDataToRemote();
                }
            }
        }
    }

    private static String itemId(ItemStack stack) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    private static void warn(ServerPlayer player, String text) {
        long now = System.nanoTime();
        var messages = notices.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>());
        // Reset the quiet period on every attempt, including continuous ground contact.
        Long last = messages.put(text, now);
        if (last == null || now - last >= 5_000_000_000L) {
            player.sendSystemMessage(Component.literal(text));
        }
    }

    private static void reject(ServerPlayer player, String message) {
        warn(player, message);
        player.containerMenu.resetQuickCraft();
        player.containerMenu.sendAllDataToRemote();
        // A second full inventory sync would overwrite the open menu's cursor.
        if (player.containerMenu != player.inventoryMenu) {
            player.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, 40, player.getOffhandItem()));
        }
    }

    public static boolean denyTrade(Player player) {
        if (!(player instanceof ServerPlayer p) || !policy.rejectTrade(true)) return false;
        warn(p, TRADE);
        return true;
    }

    private static boolean restrictedTrader(AbstractContainerMenu menu) {
        return menu instanceof MerchantMenu trade && policy.rejectTrade(trade.trader instanceof Villager);
    }

    private static boolean restrictedTable(AbstractContainerMenu menu) {
        return policy.blockEnchantingTables() && menu instanceof EnchantmentMenu enchant
            && enchant.access.evaluate((level, pos) -> level.getBlockState(pos).is(Blocks.ENCHANTING_TABLE), false);
    }

    @SubscribeEvent public void open(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer p) closeRestricted(p);
    }

    private static boolean closeRestricted(ServerPlayer p) {
        boolean trade = restrictedTrader(p.containerMenu);
        if (!trade && !restrictedTable(p.containerMenu)) return false;
        warn(p, trade ? TRADE : TABLE);
        p.closeContainer();
        p.inventoryMenu.sendAllDataToRemote();
        return true;
    }

    public static boolean denyEnchant(EnchantmentMenu menu, Player player) {
        if (!(player instanceof ServerPlayer p) || !restrictedTable(menu)) return false;
        reject(p, TABLE);
        p.connection.send(new ClientboundSetExperiencePacket(p.experienceProgress, p.totalExperience, p.experienceLevel));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var state = event.getLevel().getBlockState(event.getPos());
        // Sneaking with a held block can be an adjacent placement, not a table interaction.
        boolean bypass = p.isSecondaryUseActive()
            && (!p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty());
        if (policy.blockEnchantingTables() && state.is(Blocks.ENCHANTING_TABLE) && !bypass) {
            reject(p, TABLE);
        } else if (bags != null && bags.retrieving(event, state) && bags.wouldAdd(p, 1, 0, policy)) {
            reject(p, BAG);
        } else return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void pickup(EntityItemPickupEvent event) {
        if (bags == null || !(event.getEntity() instanceof ServerPlayer p)) return;
        int amount = bags.count(event.getItem().getItem());
        if (amount > 0 && bags.wouldAdd(p, amount, 0, policy)) {
            event.setCanceled(true);
            warn(p, BAG);
        }
    }

    public static boolean denyClick(AbstractContainerMenu menu, int index, int button, ClickType type, Player player) {
        if (!(player instanceof ServerPlayer p)) return false;
        if (restrictedTrader(menu)) {
            reject(p, TRADE);
            return true;
        }
        if (index < 0 || index >= menu.slots.size()) return false;
        Slot slot = menu.getSlot(index);
        // Also guard dynamic crafting outputs and stale previews before ingredients are consumed.
        if (slot instanceof ResultSlot) {
            String output = itemId(slot.getItem());
            if (policy.rejectRecipe(output, true)) {
                reject(p, RulePolicy.BACKPACK.equals(output) ? CRAFT_BAG : TABLE);
                return true;
            }
        }
        if (bags != null && bags.rejectClick(p, slot, button, type, policy)) {
            reject(p, BAG);
            return true;
        }
        return false;
    }

    public static boolean denyCreative(ServerPlayer p, int slot, ItemStack item) {
        if (!p.server.isSameThread() || bags == null || !p.isCreative() || slot < 1 || slot > 45) return false;
        int incoming = bags.count(item);
        if (incoming == 0 || !bags.wouldAdd(p, incoming, bags.count(p.inventoryMenu.getSlot(slot).getItem()), policy))
            return false;
        reject(p, BAG);
        return true;
    }
}
