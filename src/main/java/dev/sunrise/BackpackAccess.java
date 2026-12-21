package dev.sunrise;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Backpacked 3.0.0-beta.9 is optional. Never call the resizing BackpackHelper.getBackpacks. */
final class BackpackAccess {
    private static final String ROOT = "com.mrcrayfish.backpacked.";
    private final Item item;
    private final Object equipped, legacy;
    private final Method read, shelfTarget, dockTarget, shelfStack, dockOccupied;
    private final Class<?> management;
    private boolean warned;

    static BackpackAccess connect() {
        if (!ModList.get().isLoaded("backpacked")) return null;
        try {
            return new BackpackAccess();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogUtils.getLogger().error("SUNRISE Backpacked integration unavailable. Check Backpacked and Framework versions.", e);
            return null;
        }
    }

    private BackpackAccess() throws ReflectiveOperationException {
        item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse("backpacked:backpack"));
        if (item == null) throw new IllegalStateException("Missing backpack item");
        Class<?> keys = Class.forName(ROOT + "core.ModSyncedDataKeys");
        equipped = keys.getField("BACKPACKS").get(null);
        legacy = keys.getField("BACKPACK").get(null);
        read = equipped.getClass().getMethod("getValue", Entity.class);
        management = Class.forName(ROOT + "inventory.ManagementInventory");
        shelfTarget = Class.forName(ROOT + "block.ShelfBlock")
            .getDeclaredMethod("isInteractionTargetingShelf", BlockPos.class, BlockHitResult.class);
        dockTarget = Class.forName(ROOT + "block.BackpackDockBlock")
            .getDeclaredMethod("isTargetingBackpackFrame", BlockState.class, BlockHitResult.class);
        shelfTarget.setAccessible(true);
        dockTarget.setAccessible(true);
        shelfStack = Class.forName(ROOT + "blockentity.ShelfBlockEntity").getMethod("getBackpack");
        dockOccupied = Class.forName(ROOT + "blockentity.BackpackDockBlockEntity").getMethod("hasBackpack");
    }

    int count(ItemStack stack) {
        return stack.is(item) ? stack.getCount() : 0;
    }

    private void failed(Exception e) {
        if (!warned) LogUtils.getLogger().error("SUNRISE could not read backpack state. Refusing acquisitions.", e);
        warned = true;
    }

    // These are inputs returned to the player on menu close. A crafting grid must not
    // provide temporary storage to bypass the limit. Outputs are never counted here.
    private boolean returnedInput(AbstractContainerMenu menu, Slot slot) {
        if (slot.container instanceof CraftingContainer) return true;
        if (menu instanceof ItemCombinerMenu || menu instanceof GrindstoneMenu || menu instanceof MerchantMenu)
            return slot.index < 2;
        return menu instanceof EnchantmentMenu && slot.index == 0;
    }

    boolean wouldAdd(ServerPlayer p, int incoming, int outgoing, RulePolicy policy) {
        if (incoming <= outgoing) return false;
        int total = count(p.containerMenu.getCarried());
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) total += count(inv.getItem(i));
        for (Slot slot : p.containerMenu.slots) {
            if (returnedInput(p.containerMenu, slot)) total += count(slot.getItem());
        }
        try {
            for (Object stack : (List<?>) read.invoke(equipped, p)) total += count((ItemStack) stack);
            total += count((ItemStack) read.invoke(legacy, p));
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return true;
        }
        return policy.rejectTransfer(total, incoming, outgoing);
    }

    boolean rejectClick(ServerPlayer p, Slot slot, int button, ClickType type, RulePolicy policy) {
        var menu = p.containerMenu;
        ItemStack cursor = menu.getCarried();
        if (type == ClickType.QUICK_CRAFT) {
            // Ordinary dragging distributes the existing stack. Creative fill duplicates it.
            return AbstractContainerMenu.getQuickcraftType(button) == 2 && count(cursor) > 0;
        }
        if (management.isInstance(slot.container)) return type == ClickType.CLONE && count(slot.getItem()) > 0;
        int incoming = count(slot.getItem());
        if (incoming == 0) return false;
        if (type == ClickType.CLONE) return wouldAdd(p, 1, 0, policy);
        if (slot.container == p.getInventory() || returnedInput(menu, slot)) return false;
        int outgoing = 0;
        switch (type) {
            case PICKUP -> {
                if (count(cursor) > 0 && slot.mayPlace(cursor)) outgoing = count(cursor);
            }
            case SWAP -> {
                if (button != 40 && (button < 0 || button > 8)) return false;
                ItemStack other = p.getInventory().getItem(button);
                if (count(other) > 0 && slot.mayPlace(other)) outgoing = count(other);
            }
            case QUICK_MOVE -> { }
            case THROW -> {
                if (!(slot instanceof ResultSlot)) return false;
            }
            default -> { return false; }
        }
        return wouldAdd(p, incoming, outgoing, policy);
    }

    // Prevent shelf recall and dock ejection before the mod clears the source.
    boolean retrieving(PlayerInteractEvent.RightClickBlock event, BlockState state) {
        Object block = state.getBlock();
        boolean shelf = shelfTarget.getDeclaringClass().isInstance(block);
        if (!shelf && !dockTarget.getDeclaringClass().isInstance(block)) return false;
        Object tile = event.getLevel().getBlockEntity(event.getPos());
        if (tile == null) return false;
        try {
            if (shelf) {
                return !event.getEntity().isCrouching() && count(event.getItemStack()) == 0
                    && !(boolean) shelfTarget.invoke(block, event.getPos(), event.getHitVec())
                    && count((ItemStack) shelfStack.invoke(tile)) > 0;
            }
            return (boolean) dockTarget.invoke(block, state, event.getHitVec()) && (boolean) dockOccupied.invoke(tile);
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed(e);
            return true;
        }
    }
}
