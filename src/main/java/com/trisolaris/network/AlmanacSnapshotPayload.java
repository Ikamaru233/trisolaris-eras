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
 * S2C payload carrying full outpost list and compute/research overview to open {@code EraAlmanacScreen}.
 */
public record AlmanacSnapshotPayload(
        List<OutpostSummary> outposts,
        int activeRacks,
        int activeSupercomputers,
        int totalFlops,
        String activeResearchNameKey,
        int activeResearchPercent,
        int unlockedResearchCount,
        int totalResearchCount
) implements CustomPacketPayload {
    public record OutpostSummary(BlockPos pos, String name, String crystalId, int faultId, boolean overclocked) {
    }

    public static final CustomPacketPayload.Type<AlmanacSnapshotPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "almanac_snapshot"));

    public static final StreamCodec<FriendlyByteBuf, AlmanacSnapshotPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public AlmanacSnapshotPayload decode(FriendlyByteBuf buf) {
            int count = buf.readVarInt();
            List<OutpostSummary> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                list.add(new OutpostSummary(
                        buf.readBlockPos(),
                        buf.readUtf(64),
                        buf.readUtf(64),
                        buf.readVarInt(),
                        buf.readBoolean()
                ));
            }
            return new AlmanacSnapshotPayload(
                    list,
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readUtf(128),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            );
        }

        @Override
        public void encode(FriendlyByteBuf buf, AlmanacSnapshotPayload p) {
            buf.writeVarInt(p.outposts.size());
            for (OutpostSummary o : p.outposts) {
                buf.writeBlockPos(o.pos);
                buf.writeUtf(o.name, 64);
                buf.writeUtf(o.crystalId, 64);
                buf.writeVarInt(o.faultId);
                buf.writeBoolean(o.overclocked);
            }
            buf.writeVarInt(p.activeRacks);
            buf.writeVarInt(p.activeSupercomputers);
            buf.writeVarInt(p.totalFlops);
            buf.writeUtf(p.activeResearchNameKey, 128);
            buf.writeVarInt(p.activeResearchPercent);
            buf.writeVarInt(p.unlockedResearchCount);
            buf.writeVarInt(p.totalResearchCount);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
