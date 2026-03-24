package com.wolfdrago.modlist.screen;

import com.wolfdrago.modlist.ModListComparer;
import com.wolfdrago.modlist.ModListExporter;
import com.wolfdrago.modlist.ModListMod;
import javax.annotation.Nonnull;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ModListScreen extends Screen {

    private final Screen parent;
    private EditBox filenameBox;
    private String statusText = "";
    private int statusColor = 0xFFFFFF;

    public ModListScreen(Screen parent) {
        super(Component.literal("Mod List Manager"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        int cx = width / 2;
        int startY = height / 2 - 60;

        // Export button
        addRenderableWidget(Button.builder(Component.literal("Export My Mod List"), btn -> {
            try {
                Path dir = ModListExporter.getModListDir();
                Path file = dir.resolve("my_mods.txt");
                int count = ModListExporter.exportModList(file);
                statusText = "Exported " + count + " mods to modlists/my_mods.txt";
                statusColor = 0x55FF55;
            } catch (Exception e) {
                statusText = "Export failed: " + e.getMessage();
                statusColor = 0xFF5555;
                ModListMod.LOGGER.error("Failed to export mod list", e);
            }
        }).pos(cx - 100, startY).size(200, 20).build());

        // Open folder button
        addRenderableWidget(Button.builder(Component.literal("Open Modlists Folder"), btn -> {
            try {
                Path dir = ModListExporter.getModListDir();
                Util.getPlatform().openUri(dir.toUri());
            } catch (Exception e) {
                statusText = "Could not open folder: " + e.getMessage();
                statusColor = 0xFF5555;
            }
        }).pos(cx - 100, startY + 26).size(200, 20).build());

        // Filename input
        filenameBox = new EditBox(font, cx - 100, startY + 62, 200, 20, Component.literal("Filename"));
        filenameBox.setMaxLength(128);
        filenameBox.setHint(Component.literal("filename (e.g. friends_mods.txt)"));
        addRenderableWidget(filenameBox);

        // Import & Compare button
        addRenderableWidget(Button.builder(Component.literal("Import & Compare"), btn -> {
            String filename = filenameBox.getValue().trim();
            if (filename.isEmpty()) {
                statusText = "Enter a filename first!";
                statusColor = 0xFFAA00;
                return;
            }
            try {
                Path dir = ModListExporter.getModListDir();
                Path importFile = dir.resolve(filename);
                if (!Files.exists(importFile)) {
                    statusText = "File not found: modlists/" + filename;
                    statusColor = 0xFF5555;
                    return;
                }

                List<String> theirMods = ModListExporter.readModListFile(importFile);
                List<String> yourMods = ModListExporter.getCurrentModNames();
                ModListComparer.CompareResult result = ModListComparer.compare(yourMods, theirMods);

                // Save comparison result
                Path resultFile = dir.resolve("comparison_result.txt");
                ModListComparer.writeCompareResult(result, resultFile);

                Minecraft.getInstance().setScreen(new CompareResultScreen(this, result));
            } catch (Exception e) {
                statusText = "Compare failed: " + e.getMessage();
                statusColor = 0xFF5555;
                ModListMod.LOGGER.error("Failed to compare mod lists", e);
            }
        }).pos(cx - 100, startY + 88).size(200, 20).build());

        // Back button
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            Minecraft.getInstance().setScreen(parent);
        }).pos(cx - 100, startY + 120).size(200, 20).build());
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int cx = width / 2;
        int startY = height / 2 - 60;

        graphics.drawCenteredString(font, title, cx, startY - 20, 0xD8A0FF);
        graphics.drawString(font, "Import a mod list file:", cx - 100, startY + 52, 0xAAAAAA);

        if (!statusText.isEmpty()) {
            graphics.drawCenteredString(font, statusText, cx, height - 30, statusColor);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
