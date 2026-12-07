package com.trisolaris.feature.research;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.event.ResearchUnlockEvent;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads all JSON research nodes from {@code data/<namespace>/research/*.json} on server start & /reload,
 * syncs them to clients on {@link OnDatapackSyncEvent}, and handles completion & event broadcasting.
 */
public final class ResearchManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();
    private static final Map<ResourceLocation, ResearchNode> SERVER_NODES = new LinkedHashMap<>();

    public static final ResearchManager INSTANCE = new ResearchManager();

    private ResearchManager() {
        super(GSON, "research");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            EraSavedData data = EraSavedData.get(event.getPlayer().server.overworld());
            ModNetwork.syncResearchToPlayer(event.getPlayer(), data);
        } else {
            var server = event.getPlayerList().getServer();
            EraSavedData data = EraSavedData.get(server.overworld());
            ModNetwork.syncResearchToAll(server, data);
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager resourceManager, ProfilerFiller profiler) {
        SERVER_NODES.clear();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            try {
                JsonObject obj = GsonHelper.convertToJsonObject(entry.getValue(), "research");
                ResourceLocation id = entry.getKey();
                String nameKey = GsonHelper.getAsString(obj, "name_key", "research." + id.getNamespace() + "." + id.getPath() + ".name");
                String descKey = GsonHelper.getAsString(obj, "desc_key", "research." + id.getNamespace() + "." + id.getPath() + ".desc");
                int tier = GsonHelper.getAsInt(obj, "tier", 1);
                int x = GsonHelper.getAsInt(obj, "x", 0);
                int y = GsonHelper.getAsInt(obj, "y", 0);
                int minFlops = GsonHelper.getAsInt(obj, "min_flops", 20);
                int computeWork = GsonHelper.getAsInt(obj, "compute_work", 600);

                List<ResourceLocation> prereqs = new ArrayList<>();
                if (obj.has("prerequisites")) {
                    JsonArray arr = GsonHelper.getAsJsonArray(obj, "prerequisites");
                    for (JsonElement el : arr) {
                        ResourceLocation p = ResourceLocation.tryParse(el.getAsString());
                        if (p != null) prereqs.add(p);
                    }
                }

                int[] costs = new int[5];
                if (obj.has("matrices")) {
                    JsonObject m = GsonHelper.getAsJsonObject(obj, "matrices");
                    costs[0] = GsonHelper.getAsInt(m, "blue", 0);
                    costs[1] = GsonHelper.getAsInt(m, "cryo", 0);
                    costs[2] = GsonHelper.getAsInt(m, "corona", 0);
                    costs[3] = GsonHelper.getAsInt(m, "gravity", 0);
                    costs[4] = GsonHelper.getAsInt(m, "unified", 0);
                }

                SERVER_NODES.put(id, new ResearchNode(id, nameKey, descKey, tier, x, y, prereqs, costs, minFlops, computeWork));
            } catch (Exception ex) {
                TrisolarisErasMod.LOGGER.error("Failed to parse research JSON {}: {}", entry.getKey(), ex.getMessage());
            }
        }
        TrisolarisErasMod.LOGGER.info("Loaded {} Trisolaris research tree nodes.", SERVER_NODES.size());
    }

    public static Collection<ResearchNode> getAllNodes() {
        return Collections.unmodifiableCollection(SERVER_NODES.values());
    }

    public static Optional<ResearchNode> getNode(ResourceLocation id) {
        return Optional.ofNullable(SERVER_NODES.get(id));
    }

    public static boolean arePrerequisitesMet(ResearchNode node, EraSavedData data) {
        for (ResourceLocation prereq : node.prerequisites()) {
            if (!data.isResearchUnlocked(prereq)) {
                return false;
            }
        }
        return true;
    }

    public static boolean startResearch(ServerLevel overworld, EraSavedData data, ResourceLocation nodeId) {
        Optional<ResearchNode> opt = getNode(nodeId);
        if (opt.isEmpty()) return false;
        ResearchNode node = opt.get();
        if (data.isResearchUnlocked(nodeId) || !arePrerequisitesMet(node, data)) {
            return false;
        }
        data.setActiveResearch(nodeId);
        ModNetwork.syncResearchToAll(overworld.getServer(), data);
        return true;
    }

    public static boolean completeResearch(ServerLevel overworld, EraSavedData data, ResourceLocation nodeId) {
        Optional<ResearchNode> opt = getNode(nodeId);
        Component displayName = opt.map(ResearchNode::displayName).orElse(Component.literal(nodeId.toString()));
        boolean newlyUnlocked = data.unlockResearch(nodeId);
        if (newlyUnlocked) {
            EraManager.broadcastMessage(overworld.getServer(),
                    Component.translatable("message.trisolaris_eras.research_unlocked", displayName)
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            for (var player : overworld.getServer().getPlayerList().getPlayers()) {
                player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.1f);
            }
            NeoForge.EVENT_BUS.post(new ResearchUnlockEvent(overworld, nodeId, displayName, data.getUnlockedResearch().size()));
        }
        ModNetwork.syncResearchToAll(overworld.getServer(), data);
        ModNetwork.syncWorldToAll(overworld.getServer(), data);
        return newlyUnlocked;
    }

    public static int computeOverallPercent(EraSavedData data) {
        ResourceLocation activeId = data.getActiveResearchId();
        if (activeId == null) return 0;
        Optional<ResearchNode> opt = getNode(activeId);
        if (opt.isEmpty()) return 0;
        ResearchNode node = opt.get();
        int[] sub = data.getActiveMatrixSubmitted();
        int reqTotal = node.totalMatrixCount();
        int subTotal = 0;
        for (int i = 0; i < 5; i++) {
            subTotal += Math.min(node.matrixCosts()[i], sub[i]);
        }
        double matRatio = Math.min(1.0, subTotal / (double) reqTotal);
        double compRatio = Math.min(1.0, data.getActiveComputeProgress() / (double) Math.max(1, node.computeWork()));
        return (int) Math.round(((matRatio * 0.5) + (compRatio * 0.5)) * 100.0);
    }
}
