package com.trisolaris.feature.research;

import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import com.trisolaris.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class ResearchLabBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MATRIX_SLOTS = 5;

    private final ItemStackHandler matrixInv = new ItemStackHandler(MATRIX_SLOTS) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.is(matrixItemForSlot(slot));
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return MATRIX_SLOTS; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return matrixInv.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return matrixInv.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Prevent hoppers/pipes from extracting unconsumed research matrices
            return ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return matrixInv.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return matrixInv.isItemValid(slot, stack); }
    };

    private int unlockPulseTicks = 0;
    private int lastUnlockedCount = -1;

    public ResearchLabBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RESEARCH_LAB.get(), pos, state);
    }

    public static Item matrixItemForSlot(int slot) {
        return switch (slot) {
            case 0 -> ModItems.BLUE_MATRIX.get();
            case 1 -> ModItems.CRYO_MATRIX.get();
            case 2 -> ModItems.CORONA_MATRIX.get();
            case 3 -> ModItems.GRAVITY_MATRIX.get();
            default -> ModItems.UNIFIED_MATRIX.get();
        };
    }

    public ItemStackHandler getInventory() { return matrixInv; }
    public IItemHandler getAutomationHandler() { return automationHandler; }

    public int getComparatorSignal() {
        return unlockPulseTicks > 0 ? 15 : 0;
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(MATRIX_SLOTS);
        for (int i = 0; i < MATRIX_SLOTS; i++) drop.setItem(i, matrixInv.getStackInSlot(i));
        Containers.dropContents(level, worldPosition, drop);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ResearchLabBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (be.unlockPulseTicks > 0) {
            be.unlockPulseTicks--;
            if (be.unlockPulseTicks == 0) {
                sl.updateNeighbourForOutputSignal(pos, state.getBlock());
            }
        }
        if (sl.getGameTime() % 20 != 0) return;

        ServerLevel overworld = sl.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        ResourceLocation activeId = data.getActiveResearchId();
        boolean working = false;

        int unlockedCount = data.getUnlockedResearch().size();
        if (be.lastUnlockedCount < 0) {
            be.lastUnlockedCount = unlockedCount;
        } else if (unlockedCount > be.lastUnlockedCount) {
            be.lastUnlockedCount = unlockedCount;
            be.unlockPulseTicks = 40;
            sl.updateNeighbourForOutputSignal(pos, state.getBlock());
        } else if (unlockedCount < be.lastUnlockedCount) {
            be.lastUnlockedCount = unlockedCount;
        }

        if (activeId != null) {
            Optional<ResearchNode> opt = ResearchManager.getNode(activeId);
            if (opt.isPresent()) {
                ResearchNode node = opt.get();
                boolean changed = false;

                // Consume needed matrices from the 5 color-coded slots (up to 2/sec per slot)
                // Global 1Hz compute progress is driven once per world in EraManager to avoid multi-lab stacking.
                int[] submitted = data.getActiveMatrixSubmitted();
                boolean allMatricesDone = true;
                for (int i = 0; i < MATRIX_SLOTS; i++) {
                    int need = node.matrixCosts()[i] - submitted[i];
                    if (need > 0) {
                        ItemStack stack = be.matrixInv.getStackInSlot(i);
                        if (!stack.isEmpty() && stack.is(matrixItemForSlot(i))) {
                            int take = Math.min(need, Math.min(2, stack.getCount()));
                            stack.shrink(take);
                            data.addMatrixSubmitted(i, take);
                            be.setChanged();
                            changed = true;
                            working = true;
                        }
                        if (node.matrixCosts()[i] - data.getActiveMatrixSubmitted()[i] > 0) {
                            allMatricesDone = false;
                        }
                    }
                }

                // Show active machine glow while global compute is actively progressing this research
                if (data.getTotalFlops() >= node.minFlops() && data.getActiveComputeProgress() < node.computeWork()) {
                    working = true;
                }

                if (allMatricesDone && data.getActiveComputeProgress() >= node.computeWork()) {
                    ResearchManager.completeResearch(overworld, data, activeId);
                    be.lastUnlockedCount = data.getUnlockedResearch().size();
                    be.unlockPulseTicks = 40;
                    sl.updateNeighbourForOutputSignal(pos, state.getBlock());
                } else if (changed) {
                    ModNetwork.syncResearchToAll(sl.getServer(), data);
                }
            }
        }

        if (state.getValue(OrientableMachineBlock.ACTIVE) != working) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, working), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("matrices", matrixInv.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("matrices")) matrixInv.deserializeNBT(registries, tag.getCompound("matrices"));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.research_lab.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ResearchLabMenu(containerId, playerInv, this);
    }
}
