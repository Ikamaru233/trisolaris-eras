package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S payload for Outpost Miner GUI actions:
 * action 0 = rename outpost, action 1 = toggle chaotic overclock.
 */
public record OutpostActionPayload(BlockPos pos, int action, String text) implements CustomPacketPayload {
    public static final int ACTION_RENAME = 0;
    public static final int ACTION_TOGGLE_OVERCLOCK = 1;

    public static final CustomPacketPayload.Type<OutpostActionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "outpost_action"));

    public static final StreamCodec<FriendlyByteBuf, OutpostActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public OutpostActionPayload decode(FriendlyByteBuf buf) {
            return new OutpostActionPayload(buf.readBlockPos(), buf.readVarInt(), buf.readUtf(64));
        }

        @Override
        public void encode(FriendlyByteBuf buf, OutpostActionPayload p) {
            buf.writeBlockPos(p.pos);
            buf.writeVarInt(p.action);
            buf.writeUtf(p.text, 64);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
