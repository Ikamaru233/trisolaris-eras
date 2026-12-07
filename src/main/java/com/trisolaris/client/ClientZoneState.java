package com.trisolaris.client;

import com.trisolaris.network.ZoneSyncPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;

/**
 * Client-side cache of nearby functional machine ranges & unformed multiblock blueprints in the current dimension.
 */
public final class ClientZoneState {
    private static ResourceLocation dimension = ResourceLocation.withDefaultNamespace("overworld");
    private static List<ZoneSyncPayload.ZoneEntry> zones = Collections.emptyList();

    private ClientZoneState() {
    }

    public static void update(ResourceLocation dim, List<ZoneSyncPayload.ZoneEntry> entries) {
        dimension = dim;
        zones = List.copyOf(entries);
    }

    public static void reset() {
        zones = Collections.emptyList();
    }

    public static ResourceLocation getDimension() {
        return dimension;
    }

    public static List<ZoneSyncPayload.ZoneEntry> getZones() {
        return zones;
    }
}
