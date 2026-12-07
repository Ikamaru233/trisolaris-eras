package com.trisolaris.client.screen;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.client.ClientEraState;
import com.trisolaris.client.ClientResearchState;
import com.trisolaris.feature.research.ResearchLabMenu;
import com.trisolaris.feature.research.ResearchNode;
import com.trisolaris.network.ResearchSelectPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Matrix Research Mainframe Screen (246x196):
 * Left: 5 color-coded matrix cube slots.
 * Right: mouse-draggable interactive research tree canvas with connector lines and 4 visual node states.
 * Bottom: node detail panel + matrix progress + FLOPS threshold + [Start Research] button.
 */
public class ResearchTreeScreen extends AbstractContainerScreen<ResearchLabMenu> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "textures/gui/research_tree.png");

    private static final int CANVAS_X = 33;
    private static final int CANVAS_Y = 24;
    private static final int CANVAS_W = 204;
    private static final int CANVAS_H = 96;
    private static final int NODE_W = 54;
    private static final int NODE_H = 22;

    private double panX = 10.0;
    private double panY = 8.0;
    private boolean dragging = false;
    private double lastDragX;
    private double lastDragY;

    @Nullable
    private ResourceLocation selectedNodeId = null;
    private Button startBtn;

    public ResearchTreeScreen(ResearchLabMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 246;
        this.imageHeight = 252;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        if (selectedNodeId == null) {
            selectedNodeId = ClientResearchState.getActiveId();
            if (selectedNodeId == null) {
                List<ResearchNode> nodes = ClientResearchState.getNodes();
                if (!nodes.isEmpty()) selectedNodeId = nodes.get(0).id();
            }
        }
        this.startBtn = Button.builder(Component.translatable("gui.trisolaris_eras.research_lab.start"), btn -> {
            if (selectedNodeId != null) {
                PacketDistributor.sendToServer(new ResearchSelectPayload(selectedNodeId));
            }
        }).bounds(leftPos + 178, topPos + 144, 56, 16).build();
        this.addRenderableWidget(startBtn);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cx0 = leftPos + CANVAS_X;
        int cy0 = topPos + CANVAS_Y;
        if (button == 0 && mouseX >= cx0 && mouseX <= cx0 + CANVAS_W && mouseY >= cy0 && mouseY <= cy0 + CANVAS_H) {
            // Check node click first
            for (ResearchNode node : ClientResearchState.getNodes()) {
                int nx = cx0 + (int) Math.round(node.x() + panX);
                int ny = cy0 + (int) Math.round(node.y() + panY);
                if (mouseX >= nx && mouseX <= nx + NODE_W && mouseY >= ny && mouseY <= ny + NODE_H) {
                    this.selectedNodeId = node.id();
                    return true;
                }
            }
            this.dragging = true;
            this.lastDragX = mouseX;
            this.lastDragY = mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && button == 0) {
            panX = Mth.clamp(panX + (mouseX - lastDragX), -420.0, 20.0);
            panY = Mth.clamp(panY + (mouseY - lastDragY), -60.0, 20.0);
            lastDragX = mouseX;
            lastDragY = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(TEX, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos;
        int y = topPos;

        int cx0 = x + CANVAS_X;
        int cy0 = y + CANVAS_Y;

        // Clipped draggable research tree canvas
        g.enableScissor(cx0, cy0, cx0 + CANVAS_W, cy0 + CANVAS_H);
        List<ResearchNode> nodes = ClientResearchState.getNodes();

        // 1. Draw orthogonal connector lines between prerequisites and child nodes
        for (ResearchNode node : nodes) {
            int childX = cx0 + (int) Math.round(node.x() + panX);
            int childMidY = cy0 + (int) Math.round(node.y() + panY) + NODE_H / 2;
            for (ResourceLocation prereqId : node.prerequisites()) {
                ResearchNode parent = ClientResearchState.getNode(prereqId);
                if (parent == null) continue;
                int parentRightX = cx0 + (int) Math.round(parent.x() + panX) + NODE_W;
                int parentMidY = cy0 + (int) Math.round(parent.y() + panY) + NODE_H / 2;
                int midX = (parentRightX + childX) / 2;

                boolean lit = ClientResearchState.isUnlocked(prereqId);
                int lineCol = lit ? 0xFF38BDF8 : 0xFF334155;
                drawHLine(g, parentRightX, midX, parentMidY, lineCol);
                drawVLine(g, midX, parentMidY, childMidY, lineCol);
                drawHLine(g, midX, childX, childMidY, lineCol);
            }
        }

        // 2. Draw nodes with 4 clear visual states
        boolean pulse = ((System.currentTimeMillis() / 350) % 2) == 0;
        ResourceLocation activeId = ClientResearchState.getActiveId();

        for (ResearchNode node : nodes) {
            int nx = cx0 + (int) Math.round(node.x() + panX);
            int ny = cy0 + (int) Math.round(node.y() + panY);
            boolean unlocked = ClientResearchState.isUnlocked(node.id());
            boolean active = node.id().equals(activeId);
            boolean available = ClientResearchState.isAvailable(node);
            boolean selected = node.id().equals(selectedNodeId);

            int borderCol;
            int fillCol;
            int textCol;
            if (unlocked) {
                borderCol = 0xFF38BDF8;
                fillCol = 0xFF0E293B;
                textCol = 0xFF7DD3FC;
            } else if (active) {
                borderCol = pulse ? 0xFFF59E0B : 0xFFFDE047;
                fillCol = 0xFF2E220D;
                textCol = 0xFFFDE047;
            } else if (available) {
                borderCol = 0xFFF8FAFC;
                fillCol = 0xFF1F2937;
                textCol = 0xFFF8FAFC;
            } else {
                borderCol = 0xFF334155;
                fillCol = 0xFF131720;
                textCol = 0xFF64748B;
            }

            if (selected) {
                g.fill(nx - 1, ny - 1, nx + NODE_W + 1, ny + NODE_H + 1, 0xFFFFFFFF);
            }
            g.fill(nx, ny, nx + NODE_W, ny + NODE_H, borderCol);
            g.fill(nx + 1, ny + 1, nx + NODE_W - 1, ny + NODE_H - 1, fillCol);

            String label = ellipsize(node.displayName().getString(), NODE_W - 6);
            g.drawString(font, label, nx + 3, ny + 3, textCol, false);
            g.drawString(font, "T" + node.tier() + " " + node.minFlops() + "F", nx + 3, ny + 12, 0xFF94A3B8, false);
        }
        g.disableScissor();

        // 3. Bottom detail panel (32, 123, 206, 42) — cleanly separated from the right-hand Start Research button
        ResearchNode sel = selectedNodeId != null ? ClientResearchState.getNode(selectedNodeId) : null;
        if (sel != null) {
            boolean unlocked = ClientResearchState.isUnlocked(sel.id());
            boolean active = sel.id().equals(activeId);
            boolean available = ClientResearchState.isAvailable(sel);

            int titleMaxW = 198;
            int detailMaxW = 138;
            g.drawString(font, ellipsize(sel.displayName().getString(), titleMaxW), x + 36, y + 125, 0xFF38BDF8, false);

            String matrixSummary = buildMatrixSummary(sel, active);
            g.drawString(font, ellipsize(matrixSummary, detailMaxW), x + 36, y + 135, 0xFFE2E8F0, false);

            int curFlops = ClientEraState.getTotalFlops();
            String flopsLine = Component.translatable("gui.trisolaris_eras.research_lab.min_flops", sel.minFlops(), curFlops).getString();
            g.drawString(font, ellipsize(flopsLine, detailMaxW), x + 36, y + 144, curFlops >= sel.minFlops() ? 0xFF4ADE80 : 0xFFF87171, false);

            // Dedicated full-width progress bar (x+36..x+172, y+154..y+163) — never obscured by the button at x+178!
            int barX = x + 36;
            int barY = y + 154;
            int barW = 136;
            int barH = 9;
            g.fill(barX, barY, barX + barW, barY + barH, 0xFF0A0D12);
            g.fill(barX, barY, barX + barW, barY + 1, 0xFF334155);
            g.fill(barX, barY + barH - 1, barX + barW, barY + barH, 0xFF334155);

            float ratio;
            int barColor;
            String barText;
            if (unlocked) {
                ratio = 1.0f;
                barColor = 0xFF22C55E;
                barText = "100%";
            } else if (active) {
                int totalNeeded = sel.computeWork();
                int totalDone = Math.min(sel.computeWork(), ClientResearchState.getComputeProgress());
                int[] sub = ClientResearchState.getSubmitted();
                for (int i = 0; i < 5; i++) {
                    totalNeeded += sel.matrixCosts()[i] * 25;
                    totalDone += Math.min(sel.matrixCosts()[i], sub[i]) * 25;
                }
                ratio = totalNeeded <= 0 ? 1.0f : Mth.clamp(totalDone / (float) totalNeeded, 0.0f, 1.0f);
                barColor = 0xFF38BDF8;
                barText = Math.round(ratio * 100.0f) + "%";
            } else {
                ratio = 0.0f;
                barColor = 0xFF475569;
                barText = "0%";
            }
            int fillW = Math.round((barW - 2) * ratio);
            if (fillW > 0) {
                g.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, barColor);
            }
            int pctW = font.width(barText);
            g.drawString(font, barText, barX + (barW - pctW) / 2, barY + 1, 0xFFFFFFFF, false);

            startBtn.active = available && !active;
            if (unlocked) startBtn.setMessage(Component.translatable("gui.trisolaris_eras.research_lab.unlocked"));
            else if (active) startBtn.setMessage(Component.translatable("gui.trisolaris_eras.research_lab.active"));
            else if (!available) startBtn.setMessage(Component.translatable("gui.trisolaris_eras.research_lab.locked"));
            else startBtn.setMessage(Component.translatable("gui.trisolaris_eras.research_lab.start"));
        } else {
            startBtn.active = false;
        }
    }

    private static String buildMatrixSummary(ResearchNode node, boolean active) {
        String[] matrixKeys = {
                "gui.trisolaris_eras.research_lab.matrix.blue",
                "gui.trisolaris_eras.research_lab.matrix.cryo",
                "gui.trisolaris_eras.research_lab.matrix.corona",
                "gui.trisolaris_eras.research_lab.matrix.gravity",
                "gui.trisolaris_eras.research_lab.matrix.unified"
        };
        StringBuilder sb = new StringBuilder();
        int[] sub = active ? ClientResearchState.getSubmitted() : new int[5];
        for (int i = 0; i < 5; i++) {
            if (node.matrixCosts()[i] > 0) {
                if (!sb.isEmpty()) sb.append(" ");
                sb.append(Component.translatable(matrixKeys[i]).getString())
                        .append(active ? (sub[i] + "/" + node.matrixCosts()[i]) : node.matrixCosts()[i]);
            }
        }
        return sb.toString();
    }

    private String ellipsize(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int dotsW = font.width("..");
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - dotsW)) + "..";
    }

    private static void drawHLine(GuiGraphics g, int x1, int x2, int y, int col) {
        g.fill(Math.min(x1, x2), y, Math.max(x1, x2) + 1, y + 1, col);
    }

    private static void drawVLine(GuiGraphics g, int x, int y1, int y2, int col) {
        g.fill(x, Math.min(y1, y2), x + 1, Math.max(y1, y2) + 1, col);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xFFE2E8F0, false);
        Component hint = Component.translatable("gui.trisolaris_eras.research_lab.drag_hint", ClientEraState.getTotalFlops());
        g.drawString(font, hint, imageWidth - font.width(hint) - 8, 6, 0xFF94A3B8, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        // Hover tooltip on canvas nodes showing full description
        int cx0 = leftPos + CANVAS_X;
        int cy0 = topPos + CANVAS_Y;
        if (mouseX >= cx0 && mouseX <= cx0 + CANVAS_W && mouseY >= cy0 && mouseY <= cy0 + CANVAS_H) {
            for (ResearchNode node : ClientResearchState.getNodes()) {
                int nx = cx0 + (int) Math.round(node.x() + panX);
                int ny = cy0 + (int) Math.round(node.y() + panY);
                if (mouseX >= nx && mouseX <= nx + NODE_W && mouseY >= ny && mouseY <= ny + NODE_H) {
                    boolean active = node.id().equals(ClientResearchState.getActiveId());
                    String matLine = buildMatrixSummary(node, active);
                    g.renderComponentTooltip(font, List.of(node.displayName(), node.description(), Component.literal(matLine)), mouseX, mouseY);
                    return;
                }
            }
        }
        this.renderTooltip(g, mouseX, mouseY);
    }
}
