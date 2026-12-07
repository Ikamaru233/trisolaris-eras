package com.trisolaris.compat;

import com.trisolaris.registry.ModDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.List;
import java.util.Optional;

/**
 * Isolated soft-dependency integration for Curios API (1.21.1 NeoForge).
 * <p>
 * <strong>Classloading contract:</strong> Callers MUST gate every invocation behind
 * {@link CompatManager#isCuriosLoaded()} so the JVM never loads this class or any
 * {@code top.theillusivec4.curios.*} symbol when Curios is absent.
 */
public final class CuriosCompat {

    private CuriosCompat() {
    }

    /**
     * Handle for a thermal survival item equipped in a Curios slot.
     * Exposes only vanilla/JDK types so callers never reference Curios API symbols directly.
     */
    public record CurioGearHandle(ItemStack stack, Runnable markDirtyAndSync) {
    }

    /**
     * Checks whether the entity has at least one matching functional curio equipped.
     */
    public static boolean hasEquippedCurio(LivingEntity entity, Item item) {
        if (entity == null || item == null) {
            return false;
        }
        Optional<ICuriosItemHandler> inventory = CuriosApi.getCuriosInventory(entity);
        return inventory.map(handler -> handler.findFirstCurio(item).isPresent()).orElse(false);
    }

    /**
     * Locates an equipped thermal survival item (Pocket Warmer / Cooling Pack) in the player's
     * Curios slots, preferring a slot that currently holds buffered {@code THERMAL_CHARGE > 0}
     * before falling back to the first matching functional slot (for auto-refueling).
     * <p>
     * Mutating the returned handle's {@link ItemStack} and invoking {@link CurioGearHandle#markDirtyAndSync()}
     * writes the updated stack back via {@link IDynamicStackHandler#setStackInSlot(int, ItemStack)},
     * guaranteeing both world-save persistence and live client charge-bar synchronization.
     */
    public static @Nullable CurioGearHandle findThermalGear(ServerPlayer player, Item item) {
        if (player == null || item == null) {
            return null;
        }
        Optional<ICuriosItemHandler> invOpt = CuriosApi.getCuriosInventory(player);
        if (invOpt.isEmpty()) {
            return null;
        }
        ICuriosItemHandler handler = invOpt.get();
        List<SlotResult> matches = handler.findCurios(item);
        if (matches == null || matches.isEmpty()) {
            return null;
        }

        SlotResult chosen = null;
        for (SlotResult result : matches) {
            if (result == null) {
                continue;
            }
            SlotContext ctx = result.slotContext();
            ItemStack st = result.stack();
            if (ctx == null || ctx.cosmetic() || st == null || st.isEmpty()) {
                continue;
            }
            if (chosen == null) {
                chosen = result;
            }
            if (st.getOrDefault(ModDataComponents.THERMAL_CHARGE.get(), 0) > 0) {
                chosen = result;
                break;
            }
        }
        if (chosen == null) {
            return null;
        }

        String slotId = chosen.slotContext().identifier();
        int index = chosen.slotContext().index();
        if (slotId == null || slotId.isEmpty() || index < 0) {
            return null;
        }

        // Work on a detached copy so Curios's previous-stack snapshot is never aliased in-place,
        // ensuring ItemStack.matches(prev, current) always detects THERMAL_CHARGE changes and syncs.
        ItemStack workingStack = chosen.stack().copy();
        Runnable markDirtyAndSync = () -> CuriosApi.getCuriosInventory(player).ifPresent(curios ->
                curios.getStacksHandler(slotId).ifPresent(stacksHandler -> {
                    IDynamicStackHandler stacks = stacksHandler.getStacks();
                    if (stacks != null && index < stacks.getSlots()) {
                        ItemStack current = stacks.getStackInSlot(index);
                        if (!current.isEmpty() && current.is(item)) {
                            stacks.setStackInSlot(index, workingStack.copy());
                        }
                    }
                })
        );
        return new CurioGearHandle(workingStack, markDirtyAndSync);
    }
}
