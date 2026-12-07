package com.trisolaris.client;

import com.trisolaris.client.screen.EraAlmanacScreen;
import com.trisolaris.network.AlmanacSnapshotPayload;
import net.minecraft.client.Minecraft;

/**
 * Isolated client-side packet handler entrypoints so dedicated servers never load client Screen classes.
 */
public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    public static void openAlmanac(AlmanacSnapshotPayload payload) {
        Minecraft.getInstance().setScreen(new EraAlmanacScreen(payload));
    }
}
