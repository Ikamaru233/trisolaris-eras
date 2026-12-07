package com.trisolaris.feature.compute;

import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ComputeRackMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BlockEntity serverBlockEntity;
    private final ContainerData data;

    public ComputeRackMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), ContainerLevelAccess.NULL, null,
                new ItemStackHandler(VillagerComputeRackBlockEntity.TOTAL_SLOTS), new SimpleContainerData(5));
    }

    public ComputeRackMenu(int containerId, Inventory playerInv, VillagerComputeRackBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(),
                be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL,
                be, be.getInventory(), data);
    }

    private ComputeRackMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerLevelAccess access, @Nullable BlockEntity serverBe, IItemHandler handler, ContainerData data) {
        super(ModMenus.COMPUTE_RACK.get(), containerId);
        this.blockPos = pos;
        this.access = access;
        this.serverBlockEntity = serverBe;
        this.data = data;

        // 3x3 Villager Capsule slots at (11 + c*18, 26 + r*18)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                this.addSlot(new SlotItemHandler(handler, r * 3 + c, 11 + c * 18, 26 + r * 18) {
                    @Override public boolean mayPlace(@NotNull ItemStack stack) { return VillagerCapsuleHelper.isValidVillagerItem(stack); }
                    @Override public int getMaxStackSize() { return 1; }
                });
            }
        }

        // Food slot (79, 26)
        this.addSlot(new SlotItemHandler(handler, VillagerComputeRackBlockEntity.SLOT_FOOD, 79, 26) {
            @Override public boolean mayPlace(@NotNull ItemStack stack) { return stack.has(DataComponents.FOOD); }
        });

        // Astral Fragment boost slot (79, 53)
        this.addSlot(new SlotItemHandler(handler, VillagerComputeRackBlockEntity.SLOT_ASTRAL, 79, 53) {
            @Override public boolean mayPlace(@NotNull ItemStack stack) { return stack.is(ModItems.ASTRAL_FRAGMENT.get()); }
        });

        // Player inventory at (20, 108) + hotbar at (20, 166)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 20 + col * 18, 108 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 20 + col * 18, 166));
        }

        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public int getFlops() { return data.get(0); }
    public boolean isHungry() { return data.get(1) != 0; }
    public boolean isOverheated() { return data.get(2) != 0; }
    public int getDecodeProgress() { return data.get(3); }
    public int getFoodBuffer() { return data.get(4); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < VillagerComputeRackBlockEntity.TOTAL_SLOTS) {
                if (!this.moveItemStackTo(stack, VillagerComputeRackBlockEntity.TOTAL_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (VillagerCapsuleHelper.isValidVillagerItem(stack)) {
                if (!this.moveItemStackTo(stack, 0, VillagerComputeRackBlockEntity.VILLAGER_SLOTS, false)) return ItemStack.EMPTY;
            } else if (stack.is(ModItems.ASTRAL_FRAGMENT.get())) {
                if (!this.moveItemStackTo(stack, VillagerComputeRackBlockEntity.SLOT_ASTRAL, VillagerComputeRackBlockEntity.SLOT_ASTRAL + 1, false)) return ItemStack.EMPTY;
            } else if (stack.has(DataComponents.FOOD)) {
                if (!this.moveItemStackTo(stack, VillagerComputeRackBlockEntity.SLOT_FOOD, VillagerComputeRackBlockEntity.SLOT_FOOD + 1, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                player.level() == level
                        && level.getBlockState(pos).is(ModBlocks.VILLAGER_COMPUTE_RACK.get())
                        && (serverBlockEntity == null || (!serverBlockEntity.isRemoved() && level.getBlockEntity(pos) == serverBlockEntity))
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                player.level().getBlockState(blockPos).is(ModBlocks.VILLAGER_COMPUTE_RACK.get())
                        && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0);
    }
}
