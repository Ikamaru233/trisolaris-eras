package com.trisolaris.feature.compute;

import com.trisolaris.registry.ModBlocks;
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
import org.jetbrains.annotations.Nullable;

public class ElectronicSupercomputerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    @Nullable
    private final BlockEntity serverBlockEntity;
    private final ContainerData data;

    public ElectronicSupercomputerMenu(int containerId, Inventory playerInv, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInv, buf.readBlockPos(), ContainerLevelAccess.NULL, null, new SimpleContainerData(6));
    }

    public ElectronicSupercomputerMenu(int containerId, Inventory playerInv, ElectronicSupercomputerBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(),
                be.getLevel() != null ? ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()) : ContainerLevelAccess.NULL,
                be, data);
    }

    private ElectronicSupercomputerMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerLevelAccess access, @Nullable BlockEntity serverBe, ContainerData data) {
        super(ModMenus.ELECTRONIC_SUPERCOMPUTER.get(), containerId);
        this.blockPos = pos;
        this.access = access;
        this.serverBlockEntity = serverBe;
        this.data = data;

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

    public int getEnergy() { return data.get(0) * 200; }
    public int getMaxEnergy() { return Math.max(200, data.get(1) * 200); }
    public int getFlops() { return data.get(2); }
    public boolean isUpgraded() { return data.get(3) != 0; }
    public int getPowerDraw() { return Math.max(120, data.get(4)); }
    public int getTier() { return Math.max(1, data.get(5)); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return access.evaluate((level, pos) ->
                player.level() == level
                        && level.getBlockState(pos).is(ModBlocks.ELECTRONIC_SUPERCOMPUTER.get())
                        && (serverBlockEntity == null || (!serverBlockEntity.isRemoved() && level.getBlockEntity(pos) == serverBlockEntity))
                        && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0,
                player.level().getBlockState(blockPos).is(ModBlocks.ELECTRONIC_SUPERCOMPUTER.get())
                        && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0);
    }
}
