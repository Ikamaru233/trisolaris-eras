package com.trisolaris.feature.survival;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.ModEnergyStorage;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.block.TieredMachineBlock;
import com.trisolaris.data.EraSavedData;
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
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ThermalCompressorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_CAPSULE_IN = 1;
    public static final int SLOT_CAPSULE_OUT = 2;
    public static final int TOTAL_SLOTS = 3;
    public static final int ENERGY_CAPACITY = 100_000;

    private static final ResourceLocation RES_THERMAL_ENG =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "thermal_engineering");

    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, 2000, 0, this::setChanged);
    private final ItemStackHandler inv = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_FUEL -> stack.getBurnTime(RecipeType.SMELTING) > 0;
                case SLOT_CAPSULE_IN -> stack.is(ModItems.EMPTY_CAPSULE.get());
                default -> false;
            };
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return TOTAL_SLOTS; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return inv.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (slot == SLOT_CAPSULE_OUT) return stack;
            return inv.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot == SLOT_CAPSULE_OUT) {
                return inv.extractItem(slot, amount, simulate);
            }
            // Allow hoppers/pipes to extract spent fuel containers (e.g. empty Bucket after burning Lava Bucket)
            if (slot == SLOT_FUEL) {
                ItemStack cur = inv.getStackInSlot(SLOT_FUEL);
                if (!cur.isEmpty() && cur.getBurnTime(RecipeType.SMELTING) <= 0) {
                    return inv.extractItem(slot, amount, simulate);
                }
            }
            return ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return inv.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return inv.isItemValid(slot, stack); }
    };

    private boolean heatingMode = true;
    private int burnTicks = 0;
    private int maxBurnTicks = 0;
    private boolean burningNow = false;
    private int compressProgress = 0;
    private int compressMax = 100;
    private int activeRadius = 16;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() / 100;
                case 1 -> ENERGY_CAPACITY / 100;
                case 2 -> heatingMode ? 1 : 0;
                case 3 -> compressProgress;
                case 4 -> compressMax;
                case 5 -> activeRadius;
                case 6 -> (burnTicks > 0 || burningNow) ? 1 : 0;
                case 7 -> Math.min(32000, (burnTicks + 19) / 20);
                case 8 -> Math.min(32000, Math.max(1, (maxBurnTicks + 19) / 20));
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy.setEnergy(value * 100);
                case 2 -> heatingMode = value != 0;
                case 3 -> compressProgress = value;
                case 4 -> compressMax = Math.max(1, value);
                case 5 -> activeRadius = value;
                case 6 -> burningNow = value != 0;
                case 7 -> burnTicks = value * 20;
                case 8 -> maxBurnTicks = value * 20;
            }
        }

        @Override public int getCount() { return 9; }
    };

    public ThermalCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THERMAL_COMPRESSOR.get(), pos, state);
    }

    public ModEnergyStorage getEnergyStorage() { return energy; }
    public ItemStackHandler getInventory() { return inv; }
    public IItemHandler getAutomationHandler() { return automationHandler; }
    public boolean isHeatingMode() { return heatingMode; }
    public int getActiveRadius() { return activeRadius; }

    public void toggleMode() {
        this.heatingMode = !this.heatingMode;
        this.compressProgress = 0;
        setChanged();
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(TOTAL_SLOTS);
        for (int i = 0; i < TOTAL_SLOTS; i++) drop.setItem(i, inv.getStackInSlot(i));
        Containers.dropContents(level, worldPosition, drop);
        if (level instanceof ServerLevel sl) {
            EraSavedData.get(sl.getServer().overworld()).removeThermalZone(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ThermalCompressorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        EraSavedData data = EraSavedData.get(sl.getServer().overworld());
        boolean upgraded = data.isResearchUnlocked(RES_THERMAL_ENG);
        int tier = TieredMachineBlock.getTier(state);
        int baseRadius = switch (tier) {
            case 2 -> 28;
            case 3 -> 44;
            default -> 16;
        };
        be.activeRadius = baseRadius + (upgraded ? (tier >= 3 ? 8 : 6) : 0);
        int baseCompress = switch (tier) {
            case 2 -> 50;
            case 3 -> 30;
            default -> 100;
        };
        be.compressMax = upgraded ? Math.max(15, (int) Math.round(baseCompress * 0.65)) : baseCompress;

        // Tick existing fuel burn cleanly without a 1-tick unpowered flicker when burnTicks transitions 1 -> 0
        boolean powered = false;
        boolean burnedThisTick = false;
        if (be.burnTicks > 0) {
            be.burnTicks--;
            burnedThisTick = true;
            powered = true;
        } else if (be.energy.consumeInternal(20)) {
            powered = true;
        } else {
            ItemStack fuel = be.inv.getStackInSlot(SLOT_FUEL);
            int bt = fuel.getBurnTime(RecipeType.SMELTING);
            if (bt > 0) {
                ItemStack remainder = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (!remainder.isEmpty()) {
                    if (fuel.isEmpty()) {
                        be.inv.setStackInSlot(SLOT_FUEL, remainder);
                    } else {
                        Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, remainder);
                    }
                }
                be.maxBurnTicks = bt;
                be.burnTicks = Math.max(0, bt - 1);
                burnedThisTick = true;
                powered = true;
                be.setChanged();
            }
        }
        be.burningNow = burnedThisTick;

        // Cooling mode compresses Empty Capsules -> Cooling Capsules (Mk.III yields 2x capsules!)
        if (powered && !be.heatingMode) {
            ItemStack in = be.inv.getStackInSlot(SLOT_CAPSULE_IN);
            ItemStack out = be.inv.getStackInSlot(SLOT_CAPSULE_OUT);
            int produceCount = tier >= 3 ? 2 : 1;
            boolean canOutput = out.isEmpty() || (out.is(ModItems.COOLING_CAPSULE.get()) && out.getCount() + produceCount <= out.getMaxStackSize());
            if (!in.isEmpty() && in.is(ModItems.EMPTY_CAPSULE.get()) && canOutput) {
                be.compressProgress++;
                if (be.compressProgress >= be.compressMax) {
                    be.compressProgress = 0;
                    in.shrink(1);
                    if (out.isEmpty()) {
                        be.inv.setStackInSlot(SLOT_CAPSULE_OUT, new ItemStack(ModItems.COOLING_CAPSULE.get(), produceCount));
                    } else {
                        out.grow(produceCount);
                    }
                    be.setChanged();
                }
            } else {
                be.compressProgress = 0;
            }
        } else {
            be.compressProgress = 0;
        }

        if (sl.getGameTime() % 20 == 0) {
            data.putThermalZone(new EraSavedData.ThermalZoneRecord(
                    pos, sl.dimension().location().toString(), be.activeRadius, be.heatingMode, powered
            ));
        }

        if (state.getValue(OrientableMachineBlock.ACTIVE) != powered) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, powered), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inv", inv.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("heatingMode", heatingMode);
        tag.putInt("burnTicks", burnTicks);
        tag.putInt("maxBurnTicks", maxBurnTicks);
        tag.putInt("compressProgress", compressProgress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inv")) inv.deserializeNBT(registries, tag.getCompound("inv"));
        energy.setEnergy(tag.getInt("energy"));
        if (tag.contains("heatingMode")) heatingMode = tag.getBoolean("heatingMode");
        burnTicks = tag.getInt("burnTicks");
        maxBurnTicks = Math.max(burnTicks, tag.getInt("maxBurnTicks"));
        compressProgress = tag.getInt("compressProgress");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.thermal_compressor.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new ThermalCompressorMenu(containerId, playerInv, this, containerData);
    }
}
