package com.trisolaris.feature.outpost;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.ModEnergyStorage;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.block.TieredMachineBlock;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.OutpostFault;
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
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

public class AutoMaintainerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int KIT_SLOTS = 3;
    public static final int ENERGY_CAPACITY = 200_000;
    public static final int REPAIR_ENERGY_COST = 2_500;
    public static final int IDLE_ENERGY_PER_OUTPOST = 10;

    private static final ResourceLocation RES_AUTO_MAINT =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "auto_maintenance_net");

    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, 4000, 0, this::setChanged);
    private final ItemStackHandler kits = new ItemStackHandler(KIT_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            refreshMaintainerZoneIfLoaded();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.is(ModItems.MAINTENANCE_KIT.get());
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return KIT_SLOTS; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return kits.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return kits.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Prevent hoppers/pipes from extracting unconsumed Maintenance Kits
            return ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return kits.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return kits.isItemValid(slot, stack); }
    };

    private boolean enabled = true;
    private int managedCount = 0;
    private int currentPowerDraw = 0;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored() / 100; // scaled by 100 for 16-bit short safety
                case 1 -> ENERGY_CAPACITY / 100;
                case 2 -> enabled ? 1 : 0;
                case 3 -> managedCount;
                case 4 -> currentPowerDraw;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> energy.setEnergy(value * 100);
                case 2 -> enabled = value != 0;
                case 3 -> managedCount = value;
                case 4 -> currentPowerDraw = value;
            }
        }

        @Override
        public int getCount() { return 5; }
    };

    public AutoMaintainerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTO_MAINTAINER.get(), pos, state);
    }

    public ModEnergyStorage getEnergyStorage() { return energy; }
    public ItemStackHandler getItemHandler() { return kits; }
    public IItemHandler getAutomationHandler() { return automationHandler; }
    public boolean isEnabled() { return enabled; }
    public int getManagedCount() { return managedCount; }

    public void toggleEnabled() {
        this.enabled = !this.enabled;
        setChanged();
        refreshMaintainerZoneIfLoaded();
    }

    private int computeRadius(EraSavedData data) {
        boolean upgraded = data.isResearchUnlocked(RES_AUTO_MAINT);
        int tier = TieredMachineBlock.getTier(getBlockState());
        int baseRadius = switch (tier) {
            case 2 -> 40;
            case 3 -> 64;
            default -> 24;
        };
        return baseRadius + (upgraded ? (tier >= 3 ? 16 : 12) : 0);
    }

    private boolean isProtectionActive() {
        return this.enabled && this.energy.getEnergyStored() >= REPAIR_ENERGY_COST && hasMaintenanceKit();
    }

    private void refreshMaintainerZoneIfLoaded() {
        if (level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            int radius = computeRadius(data);
            data.putMaintainerZone(new EraSavedData.MaintainerZoneRecord(
                    worldPosition, sl.dimension().location().toString(), radius, isProtectionActive()
            ));
        }
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(KIT_SLOTS);
        for (int i = 0; i < KIT_SLOTS; i++) drop.setItem(i, kits.getStackInSlot(i));
        Containers.dropContents(level, worldPosition, drop);
        if (level instanceof ServerLevel sl) {
            EraSavedData.get(sl.getServer().overworld()).removeMaintainerZone(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoMaintainerBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() % 20 != 0) return;

        EraSavedData data = EraSavedData.get(sl.getServer().overworld());
        boolean upgraded = data.isResearchUnlocked(RES_AUTO_MAINT);
        int tier = TieredMachineBlock.getTier(state);
        int baseRadius = switch (tier) {
            case 2 -> 40;
            case 3 -> 64;
            default -> 24;
        };
        int radius = baseRadius + (upgraded ? (tier >= 3 ? 16 : 12) : 0);
        double radiusSq = (double) radius * radius;
        String dim = sl.dimension().location().toString();

        int found = 0;
        int repairedAny = 0;

        for (EraSavedData.OutpostRecord rec : new ArrayList<>(data.getOutposts().values())) {
            if (!rec.dimension.equals(dim)) continue;
            if (rec.pos.distSqr(pos) <= radiusSq) {
                found++;
                if (be.enabled && rec.fault.isFaulted() && be.energy.getEnergyStored() >= REPAIR_ENERGY_COST && be.hasMaintenanceKit()) {
                    boolean repaired;
                    if (sl.isLoaded(rec.pos) && sl.getBlockEntity(rec.pos) instanceof OutpostMinerBlockEntity miner) {
                        repaired = miner.repairFault(null);
                        if (!repaired && rec.fault.isFaulted()) {
                            rec.fault = OutpostFault.NONE;
                            data.setDirty();
                            repaired = true;
                        }
                    } else {
                        rec.fault = OutpostFault.NONE;
                        data.setDirty();
                        repaired = true;
                    }
                    if (repaired) {
                        be.consumeKitDurability(sl, upgraded, tier);
                        be.energy.consumeInternal(REPAIR_ENERGY_COST);
                        repairedAny++;
                    }
                }
            }
        }

        be.managedCount = found;
        be.currentPowerDraw = be.enabled ? (found * IDLE_ENERGY_PER_OUTPOST) : 0;
        if (be.enabled && be.currentPowerDraw > 0) {
            be.energy.consumeInternal(be.currentPowerDraw * 20);
        }

        boolean blockActive = be.enabled && be.energy.getEnergyStored() > 0;
        boolean protectionActive = be.isProtectionActive();
        data.putMaintainerZone(new EraSavedData.MaintainerZoneRecord(pos, dim, radius, protectionActive));
        if (state.getValue(OrientableMachineBlock.ACTIVE) != blockActive) {
            sl.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, blockActive), Block.UPDATE_CLIENTS);
        }
        if (repairedAny > 0) {
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
    }

    private boolean hasMaintenanceKit() {
        for (int i = 0; i < KIT_SLOTS; i++) {
            ItemStack st = kits.getStackInSlot(i);
            if (!st.isEmpty() && st.is(ModItems.MAINTENANCE_KIT.get())) {
                return true;
            }
        }
        return false;
    }

    private boolean consumeKitDurability(ServerLevel level, boolean upgraded, int tier) {
        float saveChance = switch (tier) {
            case 2 -> upgraded ? 0.55f : 0.35f;
            case 3 -> upgraded ? 0.80f : 0.65f;
            default -> upgraded ? 0.30f : 0.0f;
        };
        for (int i = 0; i < KIT_SLOTS; i++) {
            ItemStack st = kits.getStackInSlot(i);
            if (!st.isEmpty() && st.is(ModItems.MAINTENANCE_KIT.get())) {
                if (saveChance <= 0.0f || level.random.nextFloat() >= saveChance) {
                    st.setDamageValue(st.getDamageValue() + 1);
                    if (st.getDamageValue() >= st.getMaxDamage()) {
                        kits.setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
                setChanged();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("kits", kits.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putBoolean("enabled", enabled);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("kits")) kits.deserializeNBT(registries, tag.getCompound("kits"));
        energy.setEnergy(tag.getInt("energy"));
        if (tag.contains("enabled")) enabled = tag.getBoolean("enabled");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.auto_maintainer.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new AutoMaintainerMenu(containerId, playerInv, this, containerData);
    }
}
