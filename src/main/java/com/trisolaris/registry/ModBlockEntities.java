package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.compute.ElectronicSupercomputerBlockEntity;
import com.trisolaris.feature.compute.VillagerComputeRackBlockEntity;
import com.trisolaris.feature.endgame.StellarManipulatorBlockEntity;
import com.trisolaris.feature.outpost.AutoMaintainerBlockEntity;
import com.trisolaris.feature.outpost.OutpostMinerBlockEntity;
import com.trisolaris.feature.research.ResearchLabBlockEntity;
import com.trisolaris.feature.survival.HologramMonolithBlockEntity;
import com.trisolaris.feature.survival.ShelterCoreBlockEntity;
import com.trisolaris.feature.survival.ThermalCompressorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TrisolarisErasMod.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OutpostMinerBlockEntity>> OUTPOST_MINER =
            BLOCK_ENTITIES.register("outpost_miner", () -> BlockEntityType.Builder.of(
                    OutpostMinerBlockEntity::new, ModBlocks.OUTPOST_MINER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutoMaintainerBlockEntity>> AUTO_MAINTAINER =
            BLOCK_ENTITIES.register("auto_maintainer", () -> BlockEntityType.Builder.of(
                    AutoMaintainerBlockEntity::new, ModBlocks.AUTO_MAINTAINER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VillagerComputeRackBlockEntity>> VILLAGER_COMPUTE_RACK =
            BLOCK_ENTITIES.register("villager_compute_rack", () -> BlockEntityType.Builder.of(
                    VillagerComputeRackBlockEntity::new, ModBlocks.VILLAGER_COMPUTE_RACK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectronicSupercomputerBlockEntity>> ELECTRONIC_SUPERCOMPUTER =
            BLOCK_ENTITIES.register("electronic_supercomputer", () -> BlockEntityType.Builder.of(
                    ElectronicSupercomputerBlockEntity::new, ModBlocks.ELECTRONIC_SUPERCOMPUTER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResearchLabBlockEntity>> RESEARCH_LAB =
            BLOCK_ENTITIES.register("research_lab", () -> BlockEntityType.Builder.of(
                    ResearchLabBlockEntity::new, ModBlocks.RESEARCH_LAB.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThermalCompressorBlockEntity>> THERMAL_COMPRESSOR =
            BLOCK_ENTITIES.register("thermal_compressor", () -> BlockEntityType.Builder.of(
                    ThermalCompressorBlockEntity::new, ModBlocks.THERMAL_COMPRESSOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelterCoreBlockEntity>> SHELTER_CORE =
            BLOCK_ENTITIES.register("shelter_core", () -> BlockEntityType.Builder.of(
                    ShelterCoreBlockEntity::new, ModBlocks.SHELTER_CORE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StellarManipulatorBlockEntity>> STELLAR_MANIPULATOR =
            BLOCK_ENTITIES.register("stellar_manipulator", () -> BlockEntityType.Builder.of(
                    StellarManipulatorBlockEntity::new, ModBlocks.STELLAR_MANIPULATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HologramMonolithBlockEntity>> HOLOGRAM_MONOLITH =
            BLOCK_ENTITIES.register("hologram_monolith", () -> BlockEntityType.Builder.of(
                    HologramMonolithBlockEntity::new, ModBlocks.HOLOGRAM_MONOLITH.get()).build(null));

    private ModBlockEntities() {
    }
}
