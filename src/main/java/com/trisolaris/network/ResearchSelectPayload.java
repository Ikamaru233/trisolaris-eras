package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ResearchSelectPayload(ResourceLocation nodeId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ResearchSelectPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "research_select"));

    public static final StreamCodec<FriendlyByteBuf, ResearchSelectPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ResearchSelectPayload decode(FriendlyByteBuf buf) {
            return new ResearchSelectPayload(buf.readResourceLocation());
        }

        @Override
        public void encode(FriendlyByteBuf buf, ResearchSelectPayload p) {
            buf.writeResourceLocation(p.nodeId);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
