package com.trisolaris.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.api.TrisolarisAPI;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraManager;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.era.StableEra;
import com.trisolaris.feature.dehydration.DehydrationManager;
import com.trisolaris.feature.research.ResearchManager;
import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.feature.rip.GreatRipManager;
import com.trisolaris.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Optional;

/**
 * OP level 2 debugging commands.
 * Normal survival gameplay requires ZERO commands.
 */
public final class EraCommands {
    private static final SuggestionProvider<CommandSourceStack> ERA_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(EraRegistry.shortNames(), builder);

    private static final SuggestionProvider<CommandSourceStack> RESEARCH_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    ResearchManager.getAllNodes().stream().map(n -> n.id().getPath()).toList(), builder);

    private EraCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("era")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("status")
                                .executes(ctx -> executeStatus(ctx.getSource())))
                        .then(Commands.literal("set")
                                .then(Commands.argument("era", StringArgumentType.greedyString())
                                        .suggests(ERA_SUGGESTIONS)
                                        .executes(ctx -> executeSet(ctx.getSource(), StringArgumentType.getString(ctx, "era")))))
                        .then(Commands.literal("next")
                                .executes(ctx -> executeNext(ctx.getSource())))
                        .then(Commands.literal("time")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(0, 36000))
                                        .executes(ctx -> executeSetTime(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("chaos")
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0.0f, EraSavedData.HARD_MAX_CHAOS))
                                        .executes(ctx -> executeSetChaos(ctx.getSource(), FloatArgumentType.getFloat(ctx, "value")))))
                        .then(Commands.literal("rip")
                                .then(Commands.literal("start")
                                        .executes(ctx -> executeRip(ctx.getSource(), true)))
                                .then(Commands.literal("stop")
                                        .executes(ctx -> executeRip(ctx.getSource(), false))))
                        .then(Commands.literal("rehydrate")
                                .executes(ctx -> executeRehydrate(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> executeRehydrate(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("research")
                                .then(Commands.literal("list")
                                        .executes(ctx -> executeResearchList(ctx.getSource())))
                                .then(Commands.literal("unlock")
                                        .then(Commands.argument("node", StringArgumentType.greedyString())
                                                .suggests(RESEARCH_SUGGESTIONS)
                                                .executes(ctx -> executeResearchUnlock(ctx.getSource(), StringArgumentType.getString(ctx, "node")))))
                                .then(Commands.literal("reset")
                                        .executes(ctx -> executeResearchReset(ctx.getSource()))))
                        .then(Commands.literal("single_star")
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> executeSingleStar(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))))
        );
    }

    private static int executeStatus(CommandSourceStack source) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        Era current = EraRegistry.getOrDefault(data.getCurrentEraId());
        Era next = EraRegistry.getOrDefault(data.getNextEraId());
        int totalSeconds = data.getRemainingTicks() / 20;
        String timeStr = String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60);
        int totalEraSec = data.getTotalEraTicks() / 20;
        String totalStr = String.format("%02d:%02d", totalEraSec / 60, totalEraSec % 60);
        int nextDurSec = data.getNextEraDurationTicks() / 20;
        String nextDurStr = nextDurSec > 0 ? String.format("%02d:%02d", nextDurSec / 60, nextDurSec % 60) : "default";
        int onlineCount = source.getServer().getPlayerList().getPlayers().size();
        int precision = EraSavedData.computeCalendarPrecision(data);
        int durClass = EraSavedData.computeNextDurationClass(data);

        source.sendSuccess(() -> Component.literal(String.format(
                "[Trisolaris] Era=%s (%s/%s, Prec=%d) | Next=%s (%s, Class=%d) | Chaos=%.1f%%/%.0f%% | SingleStar=%s (Temp=%s) | Rip=%s | Solo=%s | FLOPS=%d | Outposts=%d (Alerts=%d) | Research=%d/%d",
                current.getId().getPath(), timeStr, totalStr, precision,
                next.getId().getPath(), nextDurStr, durClass,
                data.getChaosLevel(), data.getChaosCap(),
                data.isSingleStarMode(), data.isSingleStarTempOverride(), data.isGreatRipActive(),
                EraManager.isSoloProtected(onlineCount), data.getTotalFlops(),
                data.getOutposts().size(), data.getOutpostAlertCount(),
                data.getUnlockedResearch().size(), ResearchManager.getAllNodes().size()
        )).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int executeSet(CommandSourceStack source, String eraArg) {
        String trimmed = eraArg == null ? "" : eraArg.trim();
        Optional<Era> eraOpt = EraRegistry.getByShortOrFullId(trimmed);
        if (eraOpt.isEmpty()) {
            source.sendFailure(Component.literal("Unknown era: " + trimmed));
            return 0;
        }
        Era target = eraOpt.get();
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        if (data.isSingleStarMode() && !StableEra.ID.equals(target.getId())) {
            data.setSingleStarMode(false);
        }
        EraManager.transitionToEra(overworld, data, target.getId(), false, false);
        source.sendSuccess(() -> Component.literal("Switched era to: " + target.getId()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeNext(CommandSourceStack source) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        Era next = EraRegistry.getOrDefault(data.getNextEraId());
        EraManager.transitionToEra(overworld, data, next.getId(), true, false);
        source.sendSuccess(() -> Component.literal("Advanced to next era: " + next.getId()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeSetTime(CommandSourceStack source, int seconds) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        int ticks = Math.max(0, seconds * 20);
        data.setRemainingTicks(ticks);
        if (ticks > data.getTotalEraTicks()) data.setTotalEraTicks(ticks);
        if (ticks > EraSavedData.computeOmenWindowTicks(data.getTotalEraTicks())) {
            data.setOmenAlertSent(false);
        }
        ModNetwork.syncWorldToAll(source.getServer(), data);
        source.sendSuccess(() -> Component.literal("Set remaining era time to " + seconds + "s").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeSetChaos(CommandSourceStack source, float chaos) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        if (chaos > data.getChaosCap()) {
            data.setChaosLockBroken(true);
        }
        data.setChaosLevel(chaos);
        ModNetwork.syncWorldToAll(source.getServer(), data);
        source.sendSuccess(() -> Component.literal(String.format("Chaos set to %.1f%%", data.getChaosLevel())).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeRip(CommandSourceStack source, boolean start) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        if (start) {
            GreatRipManager.startGreatRip(overworld, data, ServerConfig.getGreatRipDurationTicks());
            source.sendSuccess(() -> Component.literal("Great Rip started.").withStyle(ChatFormatting.RED), true);
        } else {
            GreatRipManager.stopGreatRip(overworld, data, true);
            source.sendSuccess(() -> Component.literal("Great Rip stopped.").withStyle(ChatFormatting.GREEN), true);
        }
        return 1;
    }

    private static int executeRehydrate(CommandSourceStack source, ServerPlayer target) {
        boolean woke = DehydrationManager.rehydrate(target, DehydrationManager.WakeReason.COMMAND);
        if (!woke) {
            source.sendFailure(Component.literal(target.getGameProfile().getName() + " is not dehydrated."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Rehydrated " + target.getGameProfile().getName()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeResearchList(CommandSourceStack source) {
        EraSavedData data = EraSavedData.get(source.getServer().overworld());
        StringBuilder sb = new StringBuilder("Research nodes (" + data.getUnlockedResearch().size() + "/" + ResearchManager.getAllNodes().size() + "): ");
        for (ResearchNode n : ResearchManager.getAllNodes()) {
            sb.append(data.isResearchUnlocked(n.id()) ? "[OK]" : "[--]").append(n.id().getPath()).append(" ");
        }
        source.sendSuccess(() -> Component.literal(sb.toString()).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        return 1;
    }

    private static int executeResearchUnlock(CommandSourceStack source, String nodeArg) {
        String trimmed = nodeArg == null ? "" : nodeArg.trim();
        if (trimmed.isEmpty()) {
            source.sendFailure(Component.literal("Unknown research node: " + trimmed));
            return 0;
        }
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        ResourceLocation id = trimmed.contains(":")
                ? ResourceLocation.tryParse(trimmed)
                : ResourceLocation.tryBuild(TrisolarisErasMod.MODID, trimmed);
        if (id == null || ResearchManager.getNode(id).isEmpty()) {
            source.sendFailure(Component.literal("Unknown research node: " + trimmed));
            return 0;
        }
        ResearchManager.completeResearch(overworld, data, id);
        source.sendSuccess(() -> Component.literal("Unlocked research: " + id).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeResearchReset(CommandSourceStack source) {
        ServerLevel overworld = source.getServer().overworld();
        EraSavedData data = EraSavedData.get(overworld);
        data.resetAllResearch();
        ModNetwork.syncResearchToAll(source.getServer(), data);
        ModNetwork.syncWorldToAll(source.getServer(), data);
        source.sendSuccess(() -> Component.literal("Reset all server research progress.").withStyle(ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int executeSingleStar(CommandSourceStack source, boolean enabled) {
        ServerLevel overworld = source.getServer().overworld();
        TrisolarisAPI.setSingleStarMode(overworld, enabled);
        source.sendSuccess(() -> Component.literal("Single-Star mode set to: " + enabled).withStyle(ChatFormatting.GOLD), true);
        return 1;
    }
}
