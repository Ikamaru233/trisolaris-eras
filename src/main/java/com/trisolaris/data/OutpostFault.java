package com.trisolaris.data;

import net.minecraft.network.chat.Component;

public enum OutpostFault {
    NONE(0, "gui.trisolaris_eras.outpost_miner.status.normal", 0xFF22C55E),
    FROZEN(1, "gui.trisolaris_eras.outpost_miner.status.frozen", 0xFF38BDF8),
    OVERHEATED(2, "gui.trisolaris_eras.outpost_miner.status.overheated", 0xFFF97316),
    SHORTED(3, "gui.trisolaris_eras.outpost_miner.status.shorted", 0xFFA855F7),
    DAMAGED(4, "gui.trisolaris_eras.outpost_miner.status.damaged", 0xFFEF4444);

    private final int id;
    private final String translationKey;
    private final int color;

    OutpostFault(int id, String translationKey, int color) {
        this.id = id;
        this.translationKey = translationKey;
        this.color = color;
    }

    public int id() {
        return id;
    }

    public int color() {
        return color;
    }

    public Component displayName() {
        return Component.translatable(translationKey);
    }

    public boolean isFaulted() {
        return this != NONE;
    }

    public static OutpostFault byId(int id) {
        for (OutpostFault fault : values()) {
            if (fault.id == id) {
                return fault;
            }
        }
        return NONE;
    }
}
