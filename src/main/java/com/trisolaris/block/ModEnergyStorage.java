package com.trisolaris.block;

import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * Standard FE EnergyStorage with direct state setters and dirty-change notifications for BlockEntities.
 */
public class ModEnergyStorage extends EnergyStorage {
    private final Runnable onChanged;

    public ModEnergyStorage(int capacity, int maxReceive, int maxExtract, Runnable onChanged) {
        super(capacity, maxReceive, maxExtract);
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        int received = super.receiveEnergy(toReceive, simulate);
        if (received > 0 && !simulate && onChanged != null) {
            onChanged.run();
        }
        return received;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        int extracted = super.extractEnergy(toExtract, simulate);
        if (extracted > 0 && !simulate && onChanged != null) {
            onChanged.run();
        }
        return extracted;
    }

    public boolean consumeInternal(int amount) {
        if (this.energy < amount) {
            return false;
        }
        this.energy -= amount;
        if (onChanged != null) {
            onChanged.run();
        }
        return true;
    }

    public void addInternal(int amount) {
        int before = this.energy;
        this.energy = Math.min(this.capacity, this.energy + Math.max(0, amount));
        if (this.energy != before && onChanged != null) {
            onChanged.run();
        }
    }

    public void setEnergy(int energy) {
        this.energy = Math.max(0, Math.min(this.capacity, energy));
    }
}
