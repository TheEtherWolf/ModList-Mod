package com.wolfdrago.modlist.screen;

import com.wolfdrago.modlist.ModListComparer;
import javax.annotation.Nonnull;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class CompareResultScreen extends Screen {

    private final Screen parent;
    private final ModListComparer.CompareResult result;
    private ModEntryList entryList;

    public CompareResultScreen(Screen parent, ModListComparer.CompareResult result) {
        super(Component.literal("Comparison Results"));
        this.parent = parent;
        this.result = result;
    }

    @Override
    protected void init() {
        super.init();

        entryList = new ModEntryList(minecraft, width, height, 40, height - 50, 14);

        // Matched section
        if (!result.matched().isEmpty()) {
            entryList.addEntry(new ModEntry("--- Matched (" + result.matched().size() + ") ---", 0x55FF55));
            for (String mod : result.matched()) {
                entryList.addEntry(new ModEntry("  " + mod, 0x88DD88));
            }
            entryList.addEntry(new ModEntry("", 0));
        }

        // You are missing section
        if (!result.youAreMissing().isEmpty()) {
            entryList.addEntry(new ModEntry("--- You Are Missing (" + result.youAreMissing().size() + ") ---", 0xFF5555));
            for (String mod : result.youAreMissing()) {
                entryList.addEntry(new ModEntry("  " + mod, 0xFF8888));
            }
            entryList.addEntry(new ModEntry("", 0));
        }

        // They are missing section
        if (!result.theyAreMissing().isEmpty()) {
            entryList.addEntry(new ModEntry("--- They Are Missing (" + result.theyAreMissing().size() + ") ---", 0xFFFF55));
            for (String mod : result.theyAreMissing()) {
                entryList.addEntry(new ModEntry("  " + mod, 0xDDDD88));
            }
        }

        addRenderableWidget(entryList);

        // Back button
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            Minecraft.getInstance().setScreen(parent);
        }).pos(width / 2 - 50, height - 40).size(100, 20).build());
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(font, title, width / 2, 12, 0xD8A0FF);

        String summary = "Matched: " + result.matched().size()
            + "  |  You Missing: " + result.youAreMissing().size()
            + "  |  They Missing: " + result.theyAreMissing().size();
        graphics.drawCenteredString(font, summary, width / 2, 26, 0xCCCCCC);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // Scrollable list widget
    private class ModEntryList extends ObjectSelectionList<ModEntry> {
        public ModEntryList(Minecraft mc, int width, int height, int y0, int y1, int itemHeight) {
            super(mc, width, height, y0, y1, itemHeight);
        }

        @Override
        public int addEntry(@Nonnull ModEntry entry) {
            return super.addEntry(entry);
        }

        @Override
        public int getRowWidth() {
            return width - 40;
        }

        @Override
        protected int getScrollbarPosition() {
            return width - 10;
        }
    }

    // Individual entry in the list
    private class ModEntry extends ObjectSelectionList.Entry<ModEntry> {
        private final String text;
        private final int color;

        public ModEntry(String text, int color) {
            this.text = text;
            this.color = color;
        }

        @Override
        public void render(@Nonnull GuiGraphics graphics, int index, int top, int left, int entryWidth, int entryHeight,
                          int mouseX, int mouseY, boolean hovered, float partialTick) {
            if (!text.isEmpty()) {
                graphics.drawString(font, text, left + 4, top + 2, color);
            }
        }

        @Nonnull
        @Override
        public Component getNarration() {
            return Component.literal(text);
        }
    }
}
