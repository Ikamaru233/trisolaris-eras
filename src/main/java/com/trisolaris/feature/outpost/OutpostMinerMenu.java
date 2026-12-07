package com.trisolaris.feature.outpost;

import com.trisolaris.data.OutpostFault;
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

public class OutpostMinerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BlockEntity serverBlockEntity;
    private final String initialName;
    private final ContainerData data;

    public OutpostMinerMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), ContainerLevelAccess.NULL, null, buf.readUtf(64),
                new ItemStackHandler(OutpostMinerBlockEntity.TOTAL_SLOTS), new SimpleContainerData(5));
    }

    public OutpostMinerMenu(int containerId, Inventory playerInv, OutpostMinerBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(),
                be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL,
                be, be.getStationName(), be.getInventory(), data);
    }

    private OutpostMinerMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerLevelAccess access, @Nullable BlockEntity serverBe, String initialName, IItemHandler handler, ContainerData data) {
        super(ModMenus.OUTPOST_MINER.get(), containerId);
        this.blockPos = pos;
        this.access = access;
        this.serverBlockEntity = serverBe;
        this.initialName = initialName;
        this.data = data;

        // 3x3 Output buffer slots at (105, 42)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                this.addSlot(new SlotItemHandler(handler, r * 3 + c, 105 + c * 18, 42 + r * 18) {
                    @Override
                    public boolean mayPlace(@NotNull ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Quick repair slot at (81, 60)
        this.addSlot(new SlotItemHandler(handler, OutpostMinerBlockEntity.REPAIR_SLOT, 81, 60) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.is(ModItems.MAINTENANCE_KIT.get());
            }
        });

        // Player inventory at (8, 104) + hotbar at (8, 162)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, 162));
        }

        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public String getInitialName() { return initialName; }
    public int getProgress() { return data.get(0); }
    public int getMaxProgress() { return Math.max(1, data.get(1)); }
    public OutpostFault getFault() { return OutpostFault.byId(data.get(2)); }
    public boolean isOverclocked() { return data.get(3) != 0; }
    public boolean hasBaseBonus() { return data.get(4) != 0; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < OutpostMinerBlockEntity.TOTAL_SLOTS) {
                if (!this.moveItemStackTo(stack, OutpostMinerBlockEntity.TOTAL_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.is(ModItems.MAINTENANCE_KIT.get())) {
                if (!this.moveItemStackTo(stack, OutpostMinerBlockEntity.REPAIR_SLOT, OutpostMinerBlockEntity.REPAIR_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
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
                        && level.getBlockState(pos).is(ModBlocks.OUTPOST_MINER.get())
                        && (serverBlockEntity == null || (!serverBlockEntity.isRemoved() && level.getBlockEntity(pos) == serverBlockEntity))
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                player.level().getBlockState(blockPos).is(ModBlocks.OUTPOST_MINER.get())
                        && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0);
    }
}
