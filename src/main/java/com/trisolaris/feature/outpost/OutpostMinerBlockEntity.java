package com.trisolaris.feature.outpost;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.block.TieredMachineBlock;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.OutpostFault;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.ZeroGEra;
import com.trisolaris.network.ModNetwork;
import com.trisolaris.registry.ModBlockEntities;
import com.trisolaris.registry.ModItems;
import com.trisolaris.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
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

public class OutpostMinerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int OUTPUT_SLOTS = 9;
    public static final int REPAIR_SLOT = 9;
    public static final int TOTAL_SLOTS = 10;

    public static final ResourceLocation RES_OUTPOST_TELEMETRY = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "outpost_telemetry");
    private static final ResourceLocation RES_CRYO_HARD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "cryo_hardening");
    private static final ResourceLocation RES_CORONA_SHIELD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "corona_shielding");
    private static final ResourceLocation RES_GRAVITY_ANCHOR = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "gravity_anchoring");
    private static final ResourceLocation RES_EMP_HARD = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "emp_hardening");
    private static final ResourceLocation RES_ROCHE = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "roche_harvesting");

    private final ItemStackHandler inventory = new ItemStackHandler(TOTAL_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot == REPAIR_SLOT) {
                return stack.is(ModItems.MAINTENANCE_KIT.get());
            }
            return false; // Players/pipes cannot insert into output slots
        }
    };

    private final IItemHandler automationHandler = new IItemHandler() {
        @Override
        public int getSlots() { return TOTAL_SLOTS; }
        @Override
        public @NotNull ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(slot); }
        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (slot == REPAIR_SLOT && stack.is(ModItems.MAINTENANCE_KIT.get())) {
                return inventory.insertItem(slot, stack, simulate);
            }
            return stack;
        }
        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < OUTPUT_SLOTS) {
                return inventory.extractItem(slot, amount, simulate);
            }
            return ItemStack.EMPTY;
        }
        @Override
        public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) { return slot == REPAIR_SLOT && stack.is(ModItems.MAINTENANCE_KIT.get()); }
    };

    private String stationName = "";
    private OutpostFault fault = OutpostFault.NONE;
    private boolean overclocked = false;
    private int progress = 0;
    private int maxProgress = 1400;
    private boolean hasBaseBonus = false;
    private boolean syncedInitial = false;

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> maxProgress;
                case 2 -> fault.id();
                case 3 -> overclocked ? 1 : 0;
                case 4 -> hasBaseBonus ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> progress = value;
                case 1 -> maxProgress = Math.max(1, value);
                case 2 -> fault = OutpostFault.byId(value);
                case 3 -> overclocked = value != 0;
                case 4 -> hasBaseBonus = value != 0;
            }
        }

        @Override
        public int getCount() {
            return 5;
        }
    };

    public OutpostMinerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OUTPOST_MINER.get(), pos, state);
        this.stationName = "Mine-" + pos.getX() + "," + pos.getZ();
    }

    public ItemStackHandler getInventory() { return inventory; }
    public IItemHandler getAutomationHandler() { return automationHandler; }
    public ContainerData getContainerData() { return containerData; }
    public String getStationName() { return stationName; }
    public OutpostFault getFault() { return fault; }
    public boolean isOverclocked() { return overclocked; }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return maxProgress; }

    public void setStationName(String name) {
        if (name != null && !name.isBlank()) {
            this.stationName = name.trim().substring(0, Math.min(28, name.trim().length()));
            setChanged();
            syncToSavedData();
        }
    }

    public void setOverclocked(boolean overclocked) {
        this.overclocked = overclocked;
        setChanged();
        syncToSavedData();
    }

    public boolean repairFault(@Nullable Player actor) {
        if (!this.syncedInitial && level instanceof ServerLevel sl) {
            this.syncedInitial = true;
            flushFromSavedData(sl, EraSavedData.get(sl.getServer().overworld()));
        }
        if (!this.fault.isFaulted()) {
            // Also check SavedData in case a virtual fault was written while chunk was loading
            if (level instanceof ServerLevel sl) {
                EraSavedData data = EraSavedData.get(sl.getServer().overworld());
                EraSavedData.OutpostRecord rec = data.getOutposts().get(worldPosition);
                if (rec != null && rec.fault.isFaulted()) {
                    this.fault = rec.fault;
                }
            }
            if (!this.fault.isFaulted()) {
                return false;
            }
        }
        this.fault = OutpostFault.NONE;
        setChanged();
        syncToSavedData();
        if (level instanceof ServerLevel sl) {
            sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            sl.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, 1.25f);
            EraManager.broadcastMessage(sl.getServer(),
                    Component.translatable("message.trisolaris_eras.outpost_repaired", stationName).withStyle(ChatFormatting.GREEN));
            ModNetwork.syncWorldToAll(sl.getServer(), EraSavedData.get(sl.getServer().overworld()));
        }
        return true;
    }

    public int getComparatorSignal() {
        if (fault.isFaulted()) {
            return 15;
        }
        int totalItems = 0;
        int maxItems = OUTPUT_SLOTS * 64;
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            totalItems += inventory.getStackInSlot(i).getCount();
        }
        return (int) Math.floor((totalItems / (double) maxItems) * 14.0);
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer drop = new SimpleContainer(TOTAL_SLOTS);
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            drop.setItem(i, inventory.getStackInSlot(i));
        }
        Containers.dropContents(level, worldPosition, drop);
        if (level instanceof ServerLevel sl) {
            EraSavedData data = EraSavedData.get(sl.getServer().overworld());
            EraSavedData.OutpostRecord rec = data.getOutposts().get(worldPosition);
            if (rec != null) {
                if (rec.pendingCrystals > 0) {
                    dropStackedItems(sl, BiomeCrystalResolver.itemFromId(rec.crystalItemId), rec.pendingCrystals);
                }
                if (rec.pendingRoche > 0) {
                    dropStackedItems(sl, ModItems.ROCHE_SHARD.get(), rec.pendingRoche);
                }
            }
            data.removeOutpost(worldPosition);
            ModNetwork.syncWorldToAll(sl.getServer(), data);
        }
    }

    private void dropStackedItems(ServerLevel sl, Item item, int totalCount) {
        int remaining = totalCount;
        int maxStack = Math.max(1, item.getDefaultMaxStackSize());
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.5;
        double z = worldPosition.getZ() + 0.5;
        while (remaining > 0) {
            int batch = Math.min(remaining, maxStack);
            Containers.dropItemStack(sl, x, y, z, new ItemStack(item, batch));
            remaining -= batch;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OutpostMinerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        ServerLevel overworld = serverLevel.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);

        // Flush any virtually mined outputs & fault state accumulated while chunk was unloaded
        if (!be.syncedInitial) {
            be.syncedInitial = true;
            be.flushFromSavedData(serverLevel, data);
        }

        // Check quick-repair slot every second if faulted
        if (be.fault.isFaulted() && serverLevel.getGameTime() % 20 == 0) {
            ItemStack kit = be.inventory.getStackInSlot(REPAIR_SLOT);
            if (!kit.isEmpty() && kit.is(ModItems.MAINTENANCE_KIT.get())) {
                if (be.repairFault(null)) {
                    kit.setDamageValue(kit.getDamageValue() + 1);
                    if (kit.getDamageValue() >= kit.getMaxDamage()) {
                        be.inventory.setStackInSlot(REPAIR_SLOT, ItemStack.EMPTY);
                    }
                    be.setChanged();
                }
            }
        }

        // Periodic base check, pending output flush, & savedData heartbeat (every 20 ticks)
        if (serverLevel.getGameTime() % 20 == 0) {
            be.hasBaseBonus = serverLevel.getBlockState(pos.below()).is(ModTags.Blocks.MINER_VALID_BASES);
            EraSavedData.OutpostRecord existingRec = data.getOutposts().get(pos);
            if (existingRec != null && (existingRec.pendingCrystals > 0 || existingRec.pendingRoche > 0)) {
                be.flushPendingOutputs(data, existingRec);
            }
            be.evaluateChaoticFault(serverLevel, data);
            be.syncToSavedData();
        }

        boolean shouldBeActive = !be.fault.isFaulted();
        if (state.getValue(OrientableMachineBlock.ACTIVE) != shouldBeActive) {
            serverLevel.setBlock(pos, state.setValue(OrientableMachineBlock.ACTIVE, shouldBeActive), Block.UPDATE_CLIENTS);
        }

        // Compute dynamic mining cycle length (scaled by Mk.I/II/III tier + base bonus + overclock)
        // Always refresh before fault check so faulted reloaded miners still report accurate progress bar scale
        int tier = TieredMachineBlock.getTier(state);
        int baseCycle = ServerConfig.getOutpostBaseCycleTicks();
        double speedMult = switch (tier) {
            case 2 -> 2.0;
            case 3 -> 4.0;
            default -> 1.0;
        };
        if (be.hasBaseBonus) speedMult *= 1.5;
        if (be.overclocked) speedMult *= 2.5;
        be.maxProgress = Math.max(40, (int) Math.round(baseCycle / speedMult));

        if (be.fault.isFaulted()) {
            return;
        }

        be.progress++;
        if (be.progress >= be.maxProgress) {
            be.progress = 0;
            be.produceCycleOutput(serverLevel, data, tier);
            be.setChanged();
        }
    }

    private void flushFromSavedData(ServerLevel serverLevel, EraSavedData data) {
        EraSavedData.OutpostRecord rec = data.getOutposts().get(worldPosition);
        if (rec != null) {
            if (!rec.name.isBlank()) this.stationName = rec.name;
            this.fault = rec.fault;
            this.overclocked = rec.overclocked;
            flushPendingOutputs(data, rec);
            rec.lastLoadedTick = serverLevel.getGameTime();
            data.setDirty();
            setChanged();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        } else {
            syncToSavedData();
        }
    }

    private void flushPendingOutputs(EraSavedData data, EraSavedData.OutpostRecord rec) {
        boolean changed = false;
        if (rec.pendingCrystals > 0) {
            Item crystal = BiomeCrystalResolver.itemFromId(rec.crystalItemId);
            int leftover = insertOutput(crystal, rec.pendingCrystals);
            if (leftover != rec.pendingCrystals) {
                rec.pendingCrystals = leftover;
                changed = true;
            }
        }
        if (rec.pendingRoche > 0) {
            int leftover = insertOutput(ModItems.ROCHE_SHARD.get(), rec.pendingRoche);
            if (leftover != rec.pendingRoche) {
                rec.pendingRoche = leftover;
                changed = true;
            }
        }
        if (changed) {
            data.setDirty();
            setChanged();
        }
    }

    private void evaluateChaoticFault(ServerLevel serverLevel, EraSavedData data) {
        if (this.fault.isFaulted()) return;
        ResourceLocation eraId = data.getCurrentEraId();
        if (!EraRegistry.isChaotic(eraId)) return;

        // Only dimensions affected by Trisolaris Era hazards can suffer chaotic faults
        ResourceLocation dim = serverLevel.dimension().location();
        if (!ServerConfig.isAffectedDimension(dim)) return;

        // Protected by Biosphere Domes Shelter Core or matching active Thermal Compressor
        if (data.isMinerProtectedByShelter(dim, worldPosition)) return;
        if (CryoEra.ID.equals(eraId) && data.isInsideActiveThermalZone(dim, worldPosition, true)) return;
        if (ScorchEra.ID.equals(eraId) && data.isInsideActiveThermalZone(dim, worldPosition, false)) return;

        // Research-based & Tier-based fault immunity / reduction
        int tier = TieredMachineBlock.getTier(getBlockState());
        double perSecChance = ServerConfig.getOutpostFaultChancePerMinute() / 60.0;
        if (tier == 2) perSecChance *= 0.65;
        else if (tier >= 3) perSecChance *= 0.25;
        if (this.overclocked) perSecChance *= 2.0;

        if (CryoEra.ID.equals(eraId) && data.isResearchUnlocked(RES_CRYO_HARD)) perSecChance *= 0.55;
        if (ScorchEra.ID.equals(eraId) && data.isResearchUnlocked(RES_CORONA_SHIELD)) perSecChance *= 0.55;
        if ((ZeroGEra.ID.equals(eraId) || EclipseEra.ID.equals(eraId)) && data.isResearchUnlocked(RES_GRAVITY_ANCHOR)) return;
        if (EmpEra.ID.equals(eraId) && data.isResearchUnlocked(RES_EMP_HARD)) return;

        if (serverLevel.random.nextDouble() < perSecChance) {
            this.fault = faultForEra(eraId);
            setChanged();
            syncToSavedData();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            EraManager.broadcastMessage(serverLevel.getServer(),
                    Component.translatable("message.trisolaris_eras.outpost_alert",
                            stationName, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), fault.displayName())
                            .withStyle(ChatFormatting.RED));
            ModNetwork.syncWorldToAll(serverLevel.getServer(), data);
        }
    }

    public static OutpostFault faultForEra(ResourceLocation eraId) {
        if (CryoEra.ID.equals(eraId)) return OutpostFault.FROZEN;
        if (ScorchEra.ID.equals(eraId)) return OutpostFault.OVERHEATED;
        if (EmpEra.ID.equals(eraId)) return OutpostFault.SHORTED;
        return OutpostFault.DAMAGED;
    }

    private void produceCycleOutput(ServerLevel serverLevel, EraSavedData data, int tier) {
        Item crystal = BiomeCrystalResolver.resolveCrystalItem(serverLevel, worldPosition);
        int amount = 1;

        // Research yield bonuses
        if (crystal == ModItems.FROST_CORE_CRYSTAL.get() && data.isResearchUnlocked(RES_CRYO_HARD)
                && serverLevel.random.nextFloat() < 0.25f) amount++;
        if (crystal == ModItems.THUNDER_AMBER.get() && data.isResearchUnlocked(RES_EMP_HARD)
                && serverLevel.random.nextFloat() < 0.35f) amount++;

        insertOutput(crystal, amount);

        // Zero-deadlock Roche Shard abyssal overclock path + Great Rip canyon boost (Mk.III yields +1 bonus)
        boolean chaotic = EraRegistry.isChaotic(data.getCurrentEraId());
        int tierRocheBonus = tier >= 3 ? 1 : 0;
        if (data.isGreatRipActive()) {
            int rocheAmt = (data.isResearchUnlocked(RES_ROCHE) ? 2 : 1) + tierRocheBonus;
            insertOutput(ModItems.ROCHE_SHARD.get(), rocheAmt);
        } else if (worldPosition.getY() <= -48 && this.overclocked && chaotic) {
            float chance = data.isResearchUnlocked(RES_ROCHE) ? 0.55f : 0.28f;
            if (serverLevel.random.nextFloat() < chance) {
                insertOutput(ModItems.ROCHE_SHARD.get(), 1 + tierRocheBonus);
            }
        }
    }

    /**
     * Inserts up to {@code count} items of {@code item} into the 3x3 output buffer in legal stack sizes.
     * @return the number of items that could NOT fit into the buffer (0 if everything fit).
     */
    private int insertOutput(Item item, int count) {
        int remaining = count;
        int maxStack = Math.max(1, item.getDefaultMaxStackSize());
        for (int i = 0; i < OUTPUT_SLOTS && remaining > 0; i++) {
            ItemStack cur = inventory.getStackInSlot(i);
            if (cur.isEmpty()) {
                int toPlace = Math.min(remaining, maxStack);
                inventory.setStackInSlot(i, new ItemStack(item, toPlace));
                remaining -= toPlace;
            } else if (cur.is(item) && cur.getCount() < cur.getMaxStackSize()) {
                int space = cur.getMaxStackSize() - cur.getCount();
                int toAdd = Math.min(space, remaining);
                cur.grow(toAdd);
                remaining -= toAdd;
            }
        }
        if (remaining != count) {
            setChanged();
        }
        return remaining;
    }

    public void syncToSavedData() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        EraSavedData data = EraSavedData.get(serverLevel.getServer().overworld());
        EraSavedData.OutpostRecord existing = data.getOutposts().get(worldPosition);
        int pend = existing != null ? existing.pendingCrystals : 0;
        int pendR = existing != null ? existing.pendingRoche : 0;
        data.putOutpost(new EraSavedData.OutpostRecord(
                worldPosition,
                serverLevel.dimension().location().toString(),
                stationName,
                BiomeCrystalResolver.resolveCrystalId(serverLevel, worldPosition),
                fault,
                overclocked,
                hasBaseBonus,
                pend,
                pendR,
                serverLevel.getGameTime(),
                TieredMachineBlock.getTier(getBlockState())
        ));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inv", inventory.serializeNBT(registries));
        tag.putString("stationName", stationName);
        tag.putInt("fault", fault.id());
        tag.putBoolean("overclocked", overclocked);
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inv")) inventory.deserializeNBT(registries, tag.getCompound("inv"));
        if (tag.contains("stationName")) stationName = tag.getString("stationName");
        fault = OutpostFault.byId(tag.getInt("fault"));
        overclocked = tag.getBoolean("overclocked");
        progress = tag.getInt("progress");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putString("stationName", stationName);
        tag.putInt("fault", fault.id());
        return tag;
    }

    @Nullable
    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.trisolaris_eras.outpost_miner.title");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new OutpostMinerMenu(containerId, playerInv, this, containerData);
    }
}
