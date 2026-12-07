package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PlayerStateSyncPayload(
        float hypothermia,
        float heatstroke,
        float staticCharge,
        int respawnGraceTicks,
        boolean dehydrated,
        int dehydrateCooldownEras
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PlayerStateSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "player_state_sync"));

    public static final StreamCodec<FriendlyByteBuf, PlayerStateSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PlayerStateSyncPayload decode(FriendlyByteBuf buf) {
            return new PlayerStateSyncPayload(
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readVarInt()
            );
        }

        @Override
        public void encode(FriendlyByteBuf buf, PlayerStateSyncPayload p) {
            buf.writeFloat(p.hypothermia);
            buf.writeFloat(p.heatstroke);
            buf.writeFloat(p.staticCharge);
            buf.writeVarInt(p.respawnGraceTicks);
            buf.writeBoolean(p.dehydrated);
            buf.writeVarInt(p.dehydrateCooldownEras);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
