package com.trisolaris.registry;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.block.BrittleObsidianBlock;
import com.trisolaris.block.OrientableMachineBlock;
import com.trisolaris.feature.compute.ElectronicSupercomputerBlock;
import com.trisolaris.feature.compute.VillagerComputeRackBlock;
import com.trisolaris.feature.endgame.OrbitalCoilFrameBlock;
import com.trisolaris.feature.endgame.StellarManipulatorBlock;
import com.trisolaris.feature.outpost.AutoMaintainerBlock;
import com.trisolaris.feature.outpost.OutpostMinerBlock;
import com.trisolaris.feature.research.ResearchLabBlock;
import com.trisolaris.feature.survival.ChaosOrreryBlock;
import com.trisolaris.feature.survival.HologramMonolithBlock;
import com.trisolaris.feature.survival.ShelterCoreBlock;
import com.trisolaris.feature.survival.ThermalCompressorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TrisolarisErasMod.MODID);

    public static BlockBehaviour.Properties machineProps() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(4.0f, 10.0f)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(state -> state.hasProperty(OrientableMachineBlock.ACTIVE)
                        && state.getValue(OrientableMachineBlock.ACTIVE) ? 7 : 0);
    }

    public static final DeferredBlock<Block> OUTPOST_MINER = BLOCKS.register(
            "outpost_miner", () -> new OutpostMinerBlock(machineProps()));

    public static final DeferredBlock<Block> AUTO_MAINTAINER = BLOCKS.register(
            "auto_maintainer", () -> new AutoMaintainerBlock(machineProps()));

    public static final DeferredBlock<Block> VILLAGER_COMPUTE_RACK = BLOCKS.register(
            "villager_compute_rack", () -> new VillagerComputeRackBlock(machineProps()));

    public static final DeferredBlock<Block> ELECTRONIC_SUPERCOMPUTER = BLOCKS.register(
            "electronic_supercomputer", () -> new ElectronicSupercomputerBlock(machineProps()));

    public static final DeferredBlock<Block> RESEARCH_LAB = BLOCKS.register(
            "research_lab", () -> new ResearchLabBlock(machineProps()));

    public static final DeferredBlock<Block> THERMAL_COMPRESSOR = BLOCKS.register(
            "thermal_compressor", () -> new ThermalCompressorBlock(machineProps()));

    public static final DeferredBlock<Block> SHELTER_CORE = BLOCKS.register(
            "shelter_core", () -> new ShelterCoreBlock(machineProps().strength(6.0f, 20.0f)));

    public static final DeferredBlock<Block> STELLAR_MANIPULATOR = BLOCKS.register(
            "stellar_manipulator", () -> new StellarManipulatorBlock(machineProps().strength(8.0f, 30.0f)));

    public static final DeferredBlock<Block> HOLOGRAM_MONOLITH = BLOCKS.register(
            "hologram_monolith", () -> new HologramMonolithBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(4.0f, 12.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE)
                    .noOcclusion()
                    .lightLevel(s -> 9)));

    public static final DeferredBlock<Block> BRITTLE_OBSIDIAN = BLOCKS.register(
            "brittle_obsidian", () -> new BrittleObsidianBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.8f, 4.0f)
                    .sound(SoundType.GLASS)
                    .randomTicks()
                    .lightLevel(s -> 5)));

    public static final DeferredBlock<Block> CHAOS_ORRERY = BLOCKS.register(
            "chaos_orrery", () -> new ChaosOrreryBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(3.5f, 10.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(s -> 8)));

    public static final DeferredBlock<Block> ORBITAL_COIL_FRAME = BLOCKS.register(
            "orbital_coil_frame", () -> new OrbitalCoilFrameBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(6.0f, 20.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(s -> 6)));

    private ModBlocks() {
    }
}
