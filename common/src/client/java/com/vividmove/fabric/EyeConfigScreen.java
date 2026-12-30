package com.vividmove.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Pixel-accurate editor for the inner-layer 8x8 front face. */
public final class EyeConfigScreen extends Screen {
    private final Screen parent;
    private boolean enabled = VividMoveClientConfig.eyesEnabled();
    private VividMoveClientConfig.EyeRegion sclera = VividMoveClientConfig.sclera();
    private VividMoveClientConfig.EyeRegion pupil = VividMoveClientConfig.pupil();
    private Selection selection = Selection.SCLERA;
    private int dragX = -1, dragY = -1;
    private Button enabledButton, selectionButton;

    public EyeConfigScreen(Screen parent) {
        super(Component.translatable("config.vivid_move.eyes.editor"));
        this.parent = parent;
        VividMoveClientConfig.markEyeEditorOpened();
    }

    @Override
    protected void init() {
        int panelX = panelX();
        int panelY = panelY();
        enabledButton = addRenderableWidget(Button.builder(enabledText(), button -> {
            enabled = !enabled;
            button.setMessage(enabledText());
            persist();
        }).bounds(panelX, panelY, 150, 20).build());
        selectionButton = addRenderableWidget(Button.builder(selectionText(), button -> {
            selection = selection == Selection.SCLERA ? Selection.PUPIL : Selection.SCLERA;
            button.setMessage(selectionText());
        }).bounds(panelX, panelY + 28, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(panelX, Math.min(height - 26, panelY + 108), 150, 20).build());
    }

    private Component enabledText() {
        return Component.translatable(enabled ? "config.vivid_move.eyes.on" : "config.vivid_move.eyes.off");
    }

    private Component selectionText() {
        return Component.translatable(selection == Selection.SCLERA
                ? "config.vivid_move.eyes.select_sclera" : "config.vivid_move.eyes.select_pupil");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen#renderBackground may run the menu/world blur pass. A flat opaque
        // background keeps the enlarged skin texels visually crisp on every GUI scale.
        graphics.fill(0, 0, width, height, 0xFF101014);
        // Render widgets first. Custom pixel art and labels are submitted last so
        // no screen/widget backdrop pass can filter them afterward.
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 18, 0xFFFFFF);
        int faceSize = faceSize(), cell = faceSize / 8;
        int faceX = faceX(), faceY = faceY();
        if (minecraft.player != null) {
            var skin = minecraft.player.getSkin().texture();
            // Player skins are pixel art. Explicitly keep nearest-neighbour filtering
            // for the enlarged 8x8 editor preview.
            minecraft.getTextureManager().getTexture(skin).setFilter(false, false);
            int[] pixels = SkinPixelSampler.face(skin);
            if (pixels != null) {
                // Pure rectangles have no texture sampling at all and remain exact
                // at fractional GUI scales and on high-DPI displays.
                for (int py = 0; py < 8; py++) for (int px = 0; px < 8; px++) {
                    graphics.fill(faceX + px * cell, faceY + py * cell,
                            faceX + (px + 1) * cell, faceY + (py + 1) * cell,
                            pixels[py * 8 + px]);
                }
            } else {
                graphics.blit(skin, faceX, faceY, faceSize, faceSize,
                        8.0F, 8.0F, 8, 8, 64, 64);
            }
        } else {
            graphics.fill(faceX, faceY, faceX + faceSize, faceY + faceSize, 0xFF303030);
        }
        for (int i = 0; i <= 8; i++) {
            graphics.fill(faceX + i * cell, faceY, faceX + i * cell + 1, faceY + faceSize, 0x88FFFFFF);
            graphics.fill(faceX, faceY + i * cell, faceX + faceSize, faceY + i * cell + 1, 0x88FFFFFF);
        }
        outline(graphics, faceX, faceY, cell, sclera, 0xFF55FFFF);
        outline(graphics, faceX, faceY, cell, pupil, 0xFFFF55FF);
        int textX = panelX();
        int textY = panelY() + 62;
        graphics.drawWordWrap(font, Component.translatable("config.vivid_move.eyes.sclera_hint"),
                textX, textY, 150, 0xFF55FFFF);
        graphics.drawWordWrap(font, Component.translatable("config.vivid_move.eyes.pupil_hint"),
                textX, textY + 18, 150, 0xFFFF55FF);
        graphics.drawWordWrap(font, Component.translatable("config.vivid_move.eyes.drag_hint"),
                textX, textY + 38, 150, 0xFFB0B0B0);
    }

    private static void outline(GuiGraphics graphics, int faceX, int faceY, int cell,
                                VividMoveClientConfig.EyeRegion region, int color) {
        int x1 = faceX + region.x() * cell, y1 = faceY + region.y() * cell;
        int x2 = x1 + region.width() * cell, y2 = y1 + region.height() * cell;
        graphics.fill(x1, y1, x2, y1 + 3, color);
        graphics.fill(x1, y2 - 3, x2, y2, color);
        graphics.fill(x1, y1, x1 + 3, y2, color);
        graphics.fill(x2 - 3, y1, x2, y2, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int[] cell = cellAt(mouseX, mouseY);
        if (button == InputConstants.MOUSE_BUTTON_LEFT && cell != null) {
            dragX = cell[0]; dragY = cell[1];
            setRegion(dragX, dragY, dragX, dragY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        int[] cell = cellAt(mouseX, mouseY);
        if (button == InputConstants.MOUSE_BUTTON_LEFT && dragX >= 0 && cell != null) {
            setRegion(dragX, dragY, cell[0], cell[1]);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragX = dragY = -1;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int[] cellAt(double mouseX, double mouseY) {
        int faceX = faceX(), faceY = faceY(), faceSize = faceSize(), cell = faceSize / 8;
        if (mouseX < faceX || mouseY < faceY || mouseX >= faceX + faceSize || mouseY >= faceY + faceSize) return null;
        return new int[]{(int) (mouseX - faceX) / cell, (int) (mouseY - faceY) / cell};
    }

    private boolean compact() { return width < 590; }
    private int faceSize() {
        int available = compact() ? Math.min(width - 24, height - 202) : Math.min(width - 220, height - 58);
        return Math.max(64, Math.min(256, available) / 8 * 8);
    }
    private int faceX() { return compact() ? (width - faceSize()) / 2 : Math.max(12, width / 2 - faceSize() / 2 - 80); }
    private int faceY() { return compact() ? 32 : Math.max(30, (height - faceSize()) / 2); }
    private int panelX() { return compact() ? (width - 150) / 2 : faceX() + faceSize() + 18; }
    private int panelY() { return compact() ? faceY() + faceSize() + 8 : Math.max(32, height / 2 - 78); }

    private void setRegion(int ax, int ay, int bx, int by) {
        var region = new VividMoveClientConfig.EyeRegion(Math.min(ax, bx), Math.min(ay, by),
                Math.abs(ax - bx) + 1, Math.abs(ay - by) + 1);
        if (selection == Selection.SCLERA) sclera = region; else pupil = region;
        persist();
    }

    private void persist() {
        VividMoveClientConfig.setEyes(enabled, sclera, pupil);
    }

    @Override
    public void onClose() {
        VividMoveClientConfig.setEyes(enabled, sclera, pupil);
        minecraft.setScreen(parent);
    }

    private enum Selection { SCLERA, PUPIL }
}
