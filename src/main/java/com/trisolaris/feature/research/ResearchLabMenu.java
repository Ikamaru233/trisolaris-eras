package com.trisolaris.feature.research;

import com.trisolaris.registry.ModBlocks;
import com.trisolaris.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ResearchLabMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BlockEntity serverBlockEntity;

    public ResearchLabMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), ContainerLevelAccess.NULL, null, new ItemStackHandler(ResearchLabBlockEntity.MATRIX_SLOTS));
    }

    public ResearchLabMenu(int containerId, Inventory playerInv, ResearchLabBlockEntity be) {
        this(containerId, playerInv, be.getBlockPos(),
                be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL,
                be, be.getInventory());
    }

    private ResearchLabMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerLevelAccess access, @Nullable BlockEntity serverBe, IItemHandler handler) {
        super(ModMenus.RESEARCH_LAB.get(), containerId);
        this.blockPos = pos;
        this.access = access;
        this.serverBlockEntity = serverBe;

        // 5 colored matrix slots on left (9, 25 + i*20)
        for (int i = 0; i < ResearchLabBlockEntity.MATRIX_SLOTS; i++) {
            final int slotIndex = i;
            this.addSlot(new SlotItemHandler(handler, i, 9, 25 + i * 20) {
                @Override
                public boolean mayPlace(@NotNull ItemStack stack) {
                    return stack.is(ResearchLabBlockEntity.matrixItemForSlot(slotIndex));
                }
            });
        }

        // Full 3x9 player inventory (43 + col*18, 170 + row*18) + 9-slot hotbar (43 + col*18, 228)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 43 + col * 18, 170 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 43 + col * 18, 228));
        }
    }

    public BlockPos getBlockPos() { return blockPos; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < ResearchLabBlockEntity.MATRIX_SLOTS) {
                if (!this.moveItemStackTo(stack, ResearchLabBlockEntity.MATRIX_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
            } else {
                boolean moved = false;
                for (int i = 0; i < ResearchLabBlockEntity.MATRIX_SLOTS; i++) {
                    if (stack.is(ResearchLabBlockEntity.matrixItemForSlot(i))) {
                        moved = this.moveItemStackTo(stack, i, i + 1, false);
                        break;
                    }
                }
                if (!moved) return ItemStack.EMPTY;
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
                        && level.getBlockState(pos).is(ModBlocks.RESEARCH_LAB.get())
                        && (serverBlockEntity == null || (!serverBlockEntity.isRemoved() && level.getBlockEntity(pos) == serverBlockEntity))
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                player.level().getBlockState(blockPos).is(ModBlocks.RESEARCH_LAB.get())
                        && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0);
    }
}
