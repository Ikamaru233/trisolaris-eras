package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C lightweight zone geometry sync for Stellar Goggles / Era Almanac 3D range visualization.
 * Kind: 0 = Shelter Dome, 1 = Thermal Heating, 2 = Thermal Cooling, 3 = Auto Maintainer, 4 = Stellar Multiblock Blueprint.
 */
public record ZoneSyncPayload(
        ResourceLocation dimension,
        List<ZoneEntry> zones
) implements CustomPacketPayload {
    public static final int KIND_SHELTER = 0;
    public static final int KIND_THERMAL_HEAT = 1;
    public static final int KIND_THERMAL_COOL = 2;
    public static final int KIND_MAINTAINER = 3;
    public static final int KIND_STELLAR_BLUEPRINT = 4;

    public record ZoneEntry(BlockPos pos, int radius, int kind) {
    }

    public static final CustomPacketPayload.Type<ZoneSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "zone_sync"));

    public static final StreamCodec<FriendlyByteBuf, ZoneSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ZoneSyncPayload decode(FriendlyByteBuf buf) {
            ResourceLocation dim = buf.readResourceLocation();
            int count = Math.min(256, buf.readVarInt());
            List<ZoneEntry> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                BlockPos pos = buf.readBlockPos();
                int r = buf.readVarInt();
                int k = buf.readVarInt();
                list.add(new ZoneEntry(pos, r, k));
            }
            return new ZoneSyncPayload(dim, list);
        }

        @Override
        public void encode(FriendlyByteBuf buf, ZoneSyncPayload p) {
            buf.writeResourceLocation(p.dimension);
            int count = Math.min(256, p.zones.size());
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                ZoneEntry e = p.zones.get(i);
                buf.writeBlockPos(e.pos);
                buf.writeVarInt(e.radius);
                buf.writeVarInt(e.kind);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
