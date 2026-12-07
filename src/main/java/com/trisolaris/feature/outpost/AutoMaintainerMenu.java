package com.trisolaris.feature.outpost;

import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModMenus;
import net.minecraft.core.BlockPos;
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

public class AutoMaintainerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BlockEntity serverBlockEntity;
    private final ContainerData data;

    public AutoMaintainerMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), ContainerLevelAccess.NULL, null,
                new ItemStackHandler(AutoMaintainerBlockEntity.KIT_SLOTS), new SimpleContainerData(5));
    }

    public AutoMaintainerMenu(int containerId, Inventory playerInv, AutoMaintainerBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(),
                be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL,
                be, be.getItemHandler(), data);
    }

    private AutoMaintainerMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerLevelAccess access, @Nullable BlockEntity serverBe, IItemHandler handler, ContainerData data) {
        super(ModMenus.AUTO_MAINTAINER.get(), containerId);
        this.blockPos = pos;
        this.access = access;
        this.serverBlockEntity = serverBe;
        this.data = data;

        // 3 Maintenance Kit slots at (39 + c*18, 41)
        for (int c = 0; c < 3; c++) {
            this.addSlot(new SlotItemHandler(handler, c, 39 + c * 18, 41) {
                @Override
                public boolean mayPlace(@NotNull ItemStack stack) {
                    return stack.is(ModItems.MAINTENANCE_KIT.get());
                }
            });
        }

        // Player inventory at (8, 84) + hotbar at (8, 142)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public int getEnergy() { return data.get(0) * 100; }
    public int getMaxEnergy() { return Math.max(100, data.get(1) * 100); }
    public boolean isEnabled() { return data.get(2) != 0; }
    public int getManagedCount() { return data.get(3); }
    public int getPowerDraw() { return data.get(4); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < 3) {
                if (!this.moveItemStackTo(stack, 3, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.is(ModItems.MAINTENANCE_KIT.get())) {
                if (!this.moveItemStackTo(stack, 0, 3, false)) return ItemStack.EMPTY;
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
                        && level.getBlockState(pos).is(ModBlocks.AUTO_MAINTAINER.get())
                        && (serverBlockEntity == null || (!serverBlockEntity.isRemoved() && level.getBlockEntity(pos) == serverBlockEntity))
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                player.level().getBlockState(blockPos).is(ModBlocks.AUTO_MAINTAINER.get())
                        && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0);
    }
}
