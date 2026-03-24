package com.wolfdrago.modlist.screen;

import com.wolfdrago.modlist.ModListComparer;
import com.wolfdrago.modlist.ModListExporter;
import com.wolfdrago.modlist.ModListMod;
import com.wolfdrago.modlist.ModMatcherCodec;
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
        super(Component.literal("Mod Matcher"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        int cx = width / 2;
        int startY = 50;

        // === EXPORT SECTION ===
        addRenderableWidget(Button.builder(Component.literal("Export to Clipboard"), btn -> {
            try {
                String msg = ModListExporter.exportToClipboard();
                statusText = msg + " - share this code with your friend!";
                statusColor = 0x55FF55;
            } catch (Exception e) {
                statusText = "Export failed: " + e.getMessage();
                statusColor = 0xFF5555;
                ModListMod.LOGGER.error("Failed to export to clipboard", e);
            }
        }).pos(cx - 100, startY).size(200, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Export to File"), btn -> {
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
        }).pos(cx - 100, startY + 24).size(200, 20).build());

        // === IMPORT SECTION ===
        int importY = startY + 60;

        addRenderableWidget(Button.builder(Component.literal("Import from Clipboard"), btn -> {
            try {
                List<ModMatcherCodec.ModEntry> theirMods = ModListExporter.importFromClipboard();
                List<ModMatcherCodec.ModEntry> yourMods = ModListExporter.getModEntries();
                ModListComparer.EnhancedCompareResult result = ModListComparer.compareEntries(yourMods, theirMods);

                Path dir = ModListExporter.getModListDir();
                ModListComparer.writeEnhancedResult(result, dir.resolve("comparison_result.txt"));

                Minecraft.getInstance().setScreen(new CompareResultScreen(this, result));
            } catch (IllegalArgumentException e) {
                statusText = e.getMessage();
                statusColor = 0xFFAA00;
            } catch (Exception e) {
                statusText = "Import failed: " + e.getMessage();
                statusColor = 0xFF5555;
                ModListMod.LOGGER.error("Failed to import from clipboard", e);
            }
        }).pos(cx - 100, importY).size(200, 20).build());

        // File import section
        filenameBox = new EditBox(font, cx - 100, importY + 38, 200, 20, Component.literal("Filename"));
        filenameBox.setMaxLength(128);
        filenameBox.setHint(Component.literal("filename (e.g. friends_mods)"));
        addRenderableWidget(filenameBox);

        addRenderableWidget(Button.builder(Component.literal("Import from File"), btn -> {
            String filename = filenameBox.getValue().trim();
            if (filename.isEmpty()) {
                statusText = "Enter a filename first!";
                statusColor = 0xFFAA00;
                return;
            }
            if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
                statusText = "Invalid filename!";
                statusColor = 0xFF5555;
                return;
            }
            if (!filename.endsWith(".txt")) {
                filename = filename + ".txt";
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

                Path resultFile = dir.resolve("comparison_result.txt");
                ModListComparer.writeCompareResult(result, resultFile);

                Minecraft.getInstance().setScreen(new LegacyCompareResultScreen(this, result));
            } catch (Exception e) {
                statusText = "Compare failed: " + e.getMessage();
                statusColor = 0xFF5555;
                ModListMod.LOGGER.error("Failed to compare mod lists", e);
            }
        }).pos(cx - 100, importY + 62).size(200, 20).build());

        // === UTILITY SECTION ===
        int utilY = importY + 96;

        addRenderableWidget(Button.builder(Component.literal("Open Modlists Folder"), btn -> {
            try {
                Path dir = ModListExporter.getModListDir();
                Util.getPlatform().openUri(dir.toUri());
            } catch (Exception e) {
                statusText = "Could not open folder: " + e.getMessage();
                statusColor = 0xFF5555;
            }
        }).pos(cx - 100, utilY).size(200, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            Minecraft.getInstance().setScreen(parent);
        }).pos(cx - 100, utilY + 24).size(200, 20).build());
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int cx = width / 2;

        graphics.drawCenteredString(font, title, cx, 30, 0xD8A0FF);
        graphics.drawCenteredString(font, "--- Import & Compare ---", cx, 50 + 48, 0x888888);
        graphics.drawString(font, "Or import from file:", cx - 100, 50 + 88, 0xAAAAAA);

        if (!statusText.isEmpty()) {
            graphics.drawCenteredString(font, statusText, cx, height - 20, statusColor);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
