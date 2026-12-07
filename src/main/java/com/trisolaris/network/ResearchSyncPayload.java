package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.feature.research.ResearchNode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * S2C payload synchronizing the complete JSON-driven research tree definition and live server progress.
 */
public record ResearchSyncPayload(
        List<ResearchNode> nodes,
        Set<ResourceLocation> unlockedIds,
        String activeResearchId,
        int[] activeMatrixSubmitted,
        int activeComputeProgress
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ResearchSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "research_sync"));

    public static final StreamCodec<FriendlyByteBuf, ResearchSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ResearchSyncPayload decode(FriendlyByteBuf buf) {
            int nodeCount = buf.readVarInt();
            List<ResearchNode> nodes = new ArrayList<>(nodeCount);
            for (int i = 0; i < nodeCount; i++) {
                ResourceLocation id = buf.readResourceLocation();
                String nameKey = buf.readUtf(128);
                String descKey = buf.readUtf(128);
                int tier = buf.readVarInt();
                int x = buf.readVarInt();
                int y = buf.readVarInt();
                int pCount = buf.readVarInt();
                List<ResourceLocation> prereqs = new ArrayList<>(pCount);
                for (int j = 0; j < pCount; j++) prereqs.add(buf.readResourceLocation());
                int[] costs = new int[5];
                for (int j = 0; j < 5; j++) costs[j] = buf.readVarInt();
                int minFlops = buf.readVarInt();
                int work = buf.readVarInt();
                nodes.add(new ResearchNode(id, nameKey, descKey, tier, x, y, prereqs, costs, minFlops, work));
            }
            int uCount = buf.readVarInt();
            Set<ResourceLocation> unlocked = new HashSet<>(uCount);
            for (int i = 0; i < uCount; i++) unlocked.add(buf.readResourceLocation());
            String active = buf.readUtf(128);
            int[] submitted = new int[5];
            for (int i = 0; i < 5; i++) submitted[i] = buf.readVarInt();
            int computeProg = buf.readVarInt();
            return new ResearchSyncPayload(nodes, unlocked, active, submitted, computeProg);
        }

        @Override
        public void encode(FriendlyByteBuf buf, ResearchSyncPayload p) {
            buf.writeVarInt(p.nodes.size());
            for (ResearchNode n : p.nodes) {
                buf.writeResourceLocation(n.id());
                buf.writeUtf(n.nameKey(), 128);
                buf.writeUtf(n.descKey(), 128);
                buf.writeVarInt(n.tier());
                buf.writeVarInt(n.x());
                buf.writeVarInt(n.y());
                buf.writeVarInt(n.prerequisites().size());
                for (ResourceLocation pre : n.prerequisites()) buf.writeResourceLocation(pre);
                for (int j = 0; j < 5; j++) buf.writeVarInt(n.matrixCosts()[j]);
                buf.writeVarInt(n.minFlops());
                buf.writeVarInt(n.computeWork());
            }
            buf.writeVarInt(p.unlockedIds.size());
            for (ResourceLocation u : p.unlockedIds) buf.writeResourceLocation(u);
            buf.writeUtf(p.activeResearchId, 128);
            for (int i = 0; i < 5; i++) buf.writeVarInt(p.activeMatrixSubmitted[i]);
            buf.writeVarInt(p.activeComputeProgress);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
