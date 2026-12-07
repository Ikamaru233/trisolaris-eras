package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S payload sent when a player clicks 【发坐标】 next to an outpost in EraAlmanacScreen.
 */
public record AlmanacBroadcastPayload(BlockPos outpostPos) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AlmanacBroadcastPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "almanac_broadcast"));

    public static final StreamCodec<FriendlyByteBuf, AlmanacBroadcastPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public AlmanacBroadcastPayload decode(FriendlyByteBuf buf) {
            return new AlmanacBroadcastPayload(buf.readBlockPos());
        }

        @Override
        public void encode(FriendlyByteBuf buf, AlmanacBroadcastPayload p) {
            buf.writeBlockPos(p.outpostPos);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
