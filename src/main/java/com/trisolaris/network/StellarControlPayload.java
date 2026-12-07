package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S payload for Stellar Orbital Manipulator actions:
 * action 0 = tune era (uses targetEraId), action 1 = permanent Single-Star transformation, action 2 = break 85% Chaos Lock + Great Rip.
 */
public record StellarControlPayload(BlockPos pos, int action, ResourceLocation targetEraId) implements CustomPacketPayload {
    public static final int ACTION_TUNE_ERA = 0;
    public static final int ACTION_SINGLE_STAR = 1;
    public static final int ACTION_BREAK_LOCK = 2;

    public static final CustomPacketPayload.Type<StellarControlPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "stellar_control"));

    public static final StreamCodec<FriendlyByteBuf, StellarControlPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public StellarControlPayload decode(FriendlyByteBuf buf) {
            return new StellarControlPayload(buf.readBlockPos(), buf.readVarInt(), buf.readResourceLocation());
        }

        @Override
        public void encode(FriendlyByteBuf buf, StellarControlPayload p) {
            buf.writeBlockPos(p.pos);
            buf.writeVarInt(p.action);
            buf.writeResourceLocation(p.targetEraId);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
