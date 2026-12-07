package com.trisolaris.registry;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public final class ModCapabilities {
    private ModCapabilities() {
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.OUTPOST_MINER.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.AUTO_MAINTAINER.get(),
                (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.AUTO_MAINTAINER.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.VILLAGER_COMPUTE_RACK.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ELECTRONIC_SUPERCOMPUTER.get(),
                (be, side) -> be.getEnergyStorage());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.RESEARCH_LAB.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.THERMAL_COMPRESSOR.get(),
                (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.THERMAL_COMPRESSOR.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.SHELTER_CORE.get(),
                (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.SHELTER_CORE.get(),
                (be, side) -> be.getAutomationHandler());

        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.STELLAR_MANIPULATOR.get(),
                (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.STELLAR_MANIPULATOR.get(),
                (be, side) -> be.getAutomationHandler());
    }
}
