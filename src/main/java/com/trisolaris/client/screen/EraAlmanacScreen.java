package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.client.ClientEraState;
import com.trisolaris.client.EraHudOverlay;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.data.OutpostFault;
import com.trisolaris.network.AlmanacBroadcastPayload;
import com.trisolaris.network.AlmanacSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Handheld 240x176 4-tab Era Almanac Terminal:
 * Tab 0: Sky Overview | Tab 1: Remote Outpost Monitor (+ Share Coords) | Tab 2: Compute & Research | Tab 3: Survival Guide.
 */
public class EraAlmanacScreen extends Screen {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/era_almanac.png");

    private static final int PANEL_W = 240;
    private static final int PANEL_H = 176;
    private static final int VISIBLE_OUTPOST_ROWS = 5;
    private static final int CONTENT_MAX_W = 186;
    private static final int OUTPOST_TEXT_MAX_W = 132;

    private final AlmanacSnapshotPayload snapshot;
    private int leftPos;
    private int topPos;
    private int activeTab = 0;
    private int outpostScroll = 0;

    private final List<Button> outpostShareButtons = new ArrayList<>();

    public EraAlmanacScreen(AlmanacSnapshotPayload snapshot) {
        super(Component.translatable("gui.trisolaris_eras.almanac.title"));
        this.snapshot = snapshot;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_W) / 2;
        this.topPos = (this.height - PANEL_H) / 2;
        rebuildWidgetsForTab();
    }

    private void rebuildWidgetsForTab() {
        this.clearWidgets();
        this.outpostShareButtons.clear();

        String[] tabKeys = {
                "gui.trisolaris_eras.almanac.tab.overview",
                "gui.trisolaris_eras.almanac.tab.outposts",
                "gui.trisolaris_eras.almanac.tab.research",
                "gui.trisolaris_eras.almanac.tab.guide"
        };

        // 4 right-side custom deep-space tabs neatly inside the 24px rail (x=209..233, y=26..158)
        for (int i = 0; i < 4; i++) {
            final int tabIdx = i;
            Component tabLabel = Component.translatable(tabKeys[i]);
            AlmanacTabButton tabBtn = new AlmanacTabButton(
                    leftPos + 209, topPos + 26 + i * 34, 24, 30,
                    tabLabel,
                    () -> this.activeTab == tabIdx,
                    () -> {
                        this.activeTab = tabIdx;
                        rebuildWidgetsForTab();
                    }
            );
            tabBtn.setTooltip(Tooltip.create(tabLabel));
            this.addRenderableWidget(tabBtn);
        }

        if (activeTab == 1) {
            List<AlmanacSnapshotPayload.OutpostSummary> list = snapshot.outposts();
            int maxScroll = Math.max(0, list.size() - VISIBLE_OUTPOST_ROWS);
            outpostScroll = Math.max(0, Math.min(outpostScroll, maxScroll));

            for (int row = 0; row < VISIBLE_OUTPOST_ROWS; row++) {
                int idx = outpostScroll + row;
                if (idx >= list.size()) break;
                AlmanacSnapshotPayload.OutpostSummary item = list.get(idx);
                Button shareBtn = Button.builder(Component.translatable("gui.trisolaris_eras.almanac.broadcast"), b ->
                        PacketDistributor.sendToServer(new AlmanacBroadcastPayload(item.pos())))
                        .bounds(leftPos + 158, topPos + 31 + row * 26, 42, 16)
                        .build();
                outpostShareButtons.add(shareBtn);
                this.addRenderableWidget(shareBtn);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == 1 && snapshot.outposts().size() > VISIBLE_OUTPOST_ROWS) {
            int maxScroll = snapshot.outposts().size() - VISIBLE_OUTPOST_ROWS;
            outpostScroll = Math.max(0, Math.min(maxScroll, outpostScroll + (scrollY < 0 ? 1 : -1)));
            rebuildWidgetsForTab();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Call vanilla blur/dimming backdrop ONCE before drawing our crisp panel & text
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.blit(TEX, leftPos, topPos, 0, 0, PANEL_W, PANEL_H);

        // Title & active tab indicator bar
        g.drawString(font, title, leftPos + 8, topPos + 6, 0xFF38BDF8, false);
        g.fill(leftPos + 206, topPos + 26 + activeTab * 34, leftPos + 208, topPos + 56 + activeTab * 34, 0xFF38BDF8);

        int cx = leftPos + 14;
        int cy = topPos + 30;

        switch (activeTab) {
            case 0 -> renderOverviewTab(g, cx, cy);
            case 1 -> renderOutpostsTab(g, cx, cy);
            case 2 -> renderResearchTab(g, cx, cy);
            case 3 -> renderGuideTab(g, cx, cy);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Screen.render invokes renderBackground once, then renders all widgets & tooltips on top
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderOverviewTab(GuiGraphics g, int x, int y) {
        ResourceLocation cur = ClientEraState.getCurrentEraId();
        Component curName = EraHudOverlay.eraDisplayName(cur);
        Component nextBase = ClientEraState.isForecastDecoded()
                ? EraHudOverlay.eraDisplayName(ClientEraState.getNextEraId())
                : Component.translatable("era.trisolaris_eras.unknown");
        Component nextName = nextBase;
        if (ClientEraState.isForecastDecoded()) {
            int durClass = ClientEraState.getNextDurationClass();
            if (durClass == EraSavedData.DURATION_CLASS_SHORT) {
                nextName = nextBase.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_short"));
            } else if (durClass == EraSavedData.DURATION_CLASS_NORMAL) {
                nextName = nextBase.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_normal"));
            } else if (durClass == EraSavedData.DURATION_CLASS_LONG) {
                nextName = nextBase.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_long"));
            }
        }

        Component remainingComp = formatAlmanacRemaining();

        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.current_era", curName).getString(), CONTENT_MAX_W),
                x, y, EraHudOverlay.eraAccentColor(cur), false);
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.remaining", remainingComp).getString(), CONTENT_MAX_W),
                x, y + 14, 0xFFE2E8F0, false);
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.next_era", nextName).getString(), CONTENT_MAX_W),
                x, y + 28, 0xFF7DD3FC, false);
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.decode",
                ClientEraState.getAstralDecodeProgress()).getString(), CONTENT_MAX_W), x, y + 42, 0xFFFACC15, false);

        if (ClientEraState.isChaosTelemetryUnlocked()) {
            int chaos = Math.round(ClientEraState.getChaosLevel());
            Component capComp = Component.translatable(ClientEraState.isChaosLockBroken()
                    ? "gui.trisolaris_eras.almanac.overview.cap_broken"
                    : "gui.trisolaris_eras.almanac.overview.cap_natural");
            g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.chaos", chaos, capComp).getString(), CONTENT_MAX_W),
                    x, y + 58, chaos >= 70 ? 0xFFF87171 : 0xFFE2E8F0, false);
        } else {
            g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.chaos_locked").getString(), CONTENT_MAX_W),
                    x, y + 58, 0xFF94A3B8, false);
        }

        Component starComp = Component.translatable(ClientEraState.isSingleStarMode()
                ? "gui.trisolaris_eras.almanac.overview.single_star"
                : "gui.trisolaris_eras.almanac.overview.tri_star");
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.star_system", starComp).getString(), CONTENT_MAX_W),
                x, y + 74, 0xFFFFFFFF, false);

        Component protComp = Component.translatable(ClientEraState.isSoloProtected()
                ? "gui.trisolaris_eras.almanac.overview.solo_on"
                : "gui.trisolaris_eras.almanac.overview.multiplayer");
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.protection", protComp).getString(), CONTENT_MAX_W),
                x, y + 88, 0xFFFFFFFF, false);

        int alerts = ClientEraState.getOutpostAlertCount();
        Component alertComp = alerts > 0
                ? Component.translatable("gui.trisolaris_eras.almanac.overview.alerts_fault", alerts)
                : Component.translatable("gui.trisolaris_eras.almanac.overview.alerts_ok");
        g.drawString(font, ellipsize(font, Component.translatable("gui.trisolaris_eras.almanac.overview.alerts", alertComp).getString(), CONTENT_MAX_W),
                x, y + 104, 0xFFFFFFFF, false);
    }

    private static Component formatAlmanacRemaining() {
        int precision = ClientEraState.getCalendarPrecision();
        int rem = ClientEraState.getRemainingTicks();
        int tot = Math.max(1, ClientEraState.getTotalEraTicks());
        boolean inOmen = ClientEraState.isInOmenWindow();
        return switch (precision) {
            case EraSavedData.PRECISION_ETERNAL -> Component.translatable("gui.trisolaris_eras.almanac.overview.timer_eternal");
            case EraSavedData.PRECISION_EXACT -> Component.literal(EraHudOverlay.formatTicksAsMmSs(rem));
            case EraSavedData.PRECISION_MINUTE -> rem <= 2400
                    ? Component.literal(EraHudOverlay.formatTicksAsMmSs(rem))
                    : Component.translatable("gui.trisolaris_eras.almanac.overview.timer_minute", EraHudOverlay.formatMinuteEstimate(rem));
            case EraSavedData.PRECISION_COARSE -> Component.translatable("gui.trisolaris_eras.almanac.overview.timer_coarse",
                    EraHudOverlay.formatCoarseBucket(rem, inOmen));
            default -> {
                if (inOmen) {
                    yield Component.translatable("gui.trisolaris_eras.almanac.overview.timer_imminent");
                }
                if (ClientEraState.isChaosTelemetryUnlocked()) {
                    float ratio = rem / (float) tot;
                    if (ratio > 0.66f) yield Component.translatable("gui.trisolaris_eras.almanac.overview.timer_orrery_early");
                    if (ratio > 0.30f) yield Component.translatable("gui.trisolaris_eras.almanac.overview.timer_orrery_mid");
                    yield Component.translatable("gui.trisolaris_eras.almanac.overview.timer_orrery_late");
                }
                yield Component.translatable("gui.trisolaris_eras.almanac.overview.timer_blind");
            }
        };
    }

    private void renderOutpostsTab(GuiGraphics g, int x, int y) {
        List<AlmanacSnapshotPayload.OutpostSummary> list = snapshot.outposts();
        if (list.isEmpty()) {
            g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.outposts.empty_title"), x, y + 10, 0xFF94A3B8, false);
            g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.outposts.empty_hint"), x, y + 24, 0xFF64748B, false);
            return;
        }
        for (int row = 0; row < VISIBLE_OUTPOST_ROWS; row++) {
            int idx = outpostScroll + row;
            if (idx >= list.size()) break;
            AlmanacSnapshotPayload.OutpostSummary o = list.get(idx);
            OutpostFault fault = OutpostFault.byId(o.faultId());
            int ry = y + row * 26;

            g.fill(x - 2, ry - 2, x + 188, ry + 21, 0xFF18202C);
            g.fill(x, ry + 3, x + 5, ry + 8, fault.color());

            // Strictly truncate row text before the Share button (leftPos + 158) so they never overlap
            String titleStr = ellipsize(font, o.name() + (o.overclocked() ? " §6[OC]" : ""), OUTPOST_TEXT_MAX_W);
            g.drawString(font, titleStr, x + 8, ry + 1, 0xFFE2E8F0, false);

            String coordRaw = String.format("§8(%d,%d,%d) §r", o.pos().getX(), o.pos().getY(), o.pos().getZ())
                    + fault.displayName().getString();
            String coordStr = ellipsize(font, coordRaw, OUTPOST_TEXT_MAX_W);
            g.drawString(font, coordStr, x + 8, ry + 11, fault.color(), false);
        }
    }

    private void renderResearchTab(GuiGraphics g, int x, int y) {
        g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.research.total_flops", snapshot.totalFlops()),
                x, y, 0xFF4ADE80, false);
        g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.research.racks", snapshot.activeRacks()),
                x, y + 16, 0xFFE2E8F0, false);
        g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.research.supercomputers", snapshot.activeSupercomputers()),
                x, y + 30, 0xFF38BDF8, false);
        g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.research.unlocked",
                snapshot.unlockedResearchCount(), snapshot.totalResearchCount()), x, y + 48, 0xFFFACC15, false);

        Component activeComp = snapshot.activeResearchNameKey().isBlank()
                ? Component.translatable("gui.trisolaris_eras.almanac.research.none")
                : Component.translatable(snapshot.activeResearchNameKey());
        g.drawString(font, Component.translatable("gui.trisolaris_eras.almanac.research.active_label"), x, y + 68, 0xFF94A3B8, false);
        g.drawString(font, ellipsize(font, activeComp.getString(), CONTENT_MAX_W), x, y + 80, 0xFFC084FC, false);

        g.fill(x, y + 96, x + 180, y + 104, 0xFF0A0D12);
        int fill = Math.round(180 * Math.min(1.0f, snapshot.activeResearchPercent() / 100.0f));
        if (fill > 0) g.fill(x, y + 96, x + fill, y + 104, 0xFFA855F7);
        g.drawString(font, snapshot.activeResearchPercent() + "%", x + 82, y + 108, 0xFFE2E8F0, false);
    }

    private void renderGuideTab(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 8; i++) {
            String line = Component.translatable("gui.trisolaris_eras.almanac.guide." + (i + 1)).getString();
            g.drawString(font, ellipsize(font, line, CONTENT_MAX_W + 4), x - 2, y + i * 16, 0xFFE2E8F0, false);
        }
    }

    private static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int dotsW = font.width("..");
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - dotsW)) + "..";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * Compact deep-space vertical sidebar tab button that cleanly fits both CJK (2-char vertical stack)
     * and Latin labels without clipping inside the narrow right-side rail.
     */
    private static final class AlmanacTabButton extends AbstractButton {
        private final java.util.function.BooleanSupplier selectedSupplier;
        private final Runnable onPressAction;

        AlmanacTabButton(int x, int y, int w, int h, Component message,
                         java.util.function.BooleanSupplier selectedSupplier, Runnable onPressAction) {
            super(x, y, w, h, message);
            this.selectedSupplier = selectedSupplier;
            this.onPressAction = onPressAction;
        }

        @Override
        public void onPress() {
            this.onPressAction.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean selected = selectedSupplier.getAsBoolean();
            int bg = selected ? 0xFF0E293B : (this.isHoveredOrFocused() ? 0xFF1F2937 : 0xFF141A24);
            int border = selected ? 0xFF38BDF8 : (this.isHoveredOrFocused() ? 0xFF7DD3FC : 0xFF334155);
            int textCol = selected ? 0xFF7DD3FC : (this.isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFCBD5E1);

            g.fill(getX(), getY(), getX() + width, getY() + height, border);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, bg);

            Font font = Minecraft.getInstance().font;
            String label = getMessage().getString();
            int innerW = width - 4;
            int labelW = font.width(label);

            if (label.length() == 2 && labelW >= 14) {
                // Vertical 2-character stack for compact CJK sidebar tabs (e.g. 星/象, 矿/点, 科/研, 指/南)
                String c1 = label.substring(0, 1);
                String c2 = label.substring(1, 2);
                g.drawString(font, c1, getX() + (width - font.width(c1)) / 2, getY() + 5, textCol, false);
                g.drawString(font, c2, getX() + (width - font.width(c2)) / 2, getY() + 16, textCol, false);
            } else if (labelW <= innerW) {
                g.drawString(font, label, getX() + (width - labelW) / 2, getY() + (height - 8) / 2, textCol, false);
            } else {
                float rawScale = innerW / (float) Math.max(1, labelW);
                float scale = Math.max(0.55f, rawScale);
                String drawText = rawScale < 0.55f ? ellipsize(font, label, (int) Math.floor(innerW / scale)) : label;
                int drawW = font.width(drawText);
                g.pose().pushPose();
                float centerX = getX() + width / 2.0f;
                float centerY = getY() + height / 2.0f;
                g.pose().translate(centerX, centerY, 0.0f);
                g.pose().scale(scale, scale, 1.0f);
                g.drawString(font, drawText, -drawW / 2, -4, textCol, false);
                g.pose().popPose();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
