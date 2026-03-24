package com.wolfdrago.modlist.screen;

import com.wolfdrago.modlist.ModListComparer;
import com.wolfdrago.modlist.ModListExporter;
import com.wolfdrago.modlist.ModListMod;
import com.wolfdrago.modlist.ModMatcherCodec;
import com.wolfdrago.modlist.modrinth.ModDownloader;
import com.wolfdrago.modlist.modrinth.ModrinthApi;
import com.wolfdrago.modlist.modrinth.ModrinthResult;
import javax.annotation.Nonnull;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class CompareResultScreen extends Screen {

    private final Screen parent;
    private final ModListComparer.EnhancedCompareResult result;
    private ModEntryList entryList;

    // Modrinth state
    private Map<String, ModrinthResult> modrinthResults = new LinkedHashMap<>();
    private boolean lookupStarted = false;
    private boolean lookupDone = false;
    private int lookupProgress = 0;
    private int lookupTotal = 0;

    // Download state
    private boolean downloading = false;
    private String downloadStatus = "";
    private boolean downloadsDone = false;
    private int downloadedCount = 0;

    private Button downloadBtn;
    private Button selectAllBtn;
    private Button modrinthBtn;

    // Track checkable missing mod entries
    private final List<ModEntry> missingEntries = new ArrayList<>();

    public CompareResultScreen(Screen parent, ModListComparer.EnhancedCompareResult result) {
        super(Component.literal("Comparison Results"));
        this.parent = parent;
        this.result = result;
    }

    @Override
    protected void init() {
        super.init();

        entryList = new ModEntryList(minecraft, width, height, 42, height - 62, 18);
        missingEntries.clear();

        // Matched
        if (!result.matched().isEmpty()) {
            entryList.addEntry(new ModEntry("--- Matched (" + result.matched().size() + ") ---", 0x55FF55, null, false));
            for (ModListComparer.MatchedEntry m : result.matched()) {
                entryList.addEntry(new ModEntry("  " + m.name() + " v" + m.version(), 0x88DD88, null, false));
            }
            entryList.addEntry(new ModEntry("", 0, null, false));
        }

        // Version mismatch
        if (!result.versionMismatch().isEmpty()) {
            entryList.addEntry(new ModEntry("--- Version Mismatch (" + result.versionMismatch().size() + ") ---", 0xFFAA00, null, false));
            for (ModListComparer.VersionMismatch m : result.versionMismatch()) {
                entryList.addEntry(new ModEntry("  " + m.name() + ": yours v" + m.yourVersion() + " -> theirs v" + m.theirVersion(), 0xDDAA44, null, false));
            }
            entryList.addEntry(new ModEntry("", 0, null, false));
        }

        // You're missing (with checkboxes)
        if (!result.youAreMissing().isEmpty()) {
            entryList.addEntry(new ModEntry("--- You're Missing (" + result.youAreMissing().size() + ") ---", 0xFF5555, null, false));
            for (ModMatcherCodec.ModEntry m : result.youAreMissing()) {
                ModEntry entry = new ModEntry("  " + m.name() + " v" + m.version(), 0xFF8888, m.name(), true);
                entryList.addEntry(entry);
                missingEntries.add(entry);
            }
            entryList.addEntry(new ModEntry("", 0, null, false));
        }

        // They're missing
        if (!result.theyAreMissing().isEmpty()) {
            entryList.addEntry(new ModEntry("--- They're Missing (" + result.theyAreMissing().size() + ") ---", 0xFFFF55, null, false));
            for (ModMatcherCodec.ModEntry m : result.theyAreMissing()) {
                entryList.addEntry(new ModEntry("  " + m.name() + " v" + m.version(), 0xDDDD88, null, false));
            }
        }

        addRenderableWidget(entryList);

        // Buttons
        int btnY = height - 52;
        int btnSpacing = 4;
        int totalWidth = 400;
        int startX = width / 2 - totalWidth / 2;

        selectAllBtn = addRenderableWidget(Button.builder(
            Component.literal("Select All"), btn -> toggleSelectAll()
        ).pos(startX, btnY).size(80, 20).build());
        selectAllBtn.active = !missingEntries.isEmpty();

        downloadBtn = addRenderableWidget(Button.builder(
            Component.literal("Download Selected"), btn -> startDownloads()
        ).pos(startX + 80 + btnSpacing, btnY).size(120, 20).build());
        downloadBtn.active = false;

        modrinthBtn = addRenderableWidget(Button.builder(
            Component.literal("View on Modrinth"), btn -> openSelectedOnModrinth()
        ).pos(startX + 200 + btnSpacing * 2, btnY).size(120, 20).build());
        modrinthBtn.active = false;

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            Minecraft.getInstance().setScreen(parent);
        }).pos(startX + 320 + btnSpacing * 3, btnY).size(80, 20).build());

        // Start Modrinth lookups if there are missing mods
        if (!result.youAreMissing().isEmpty() && !lookupStarted) {
            lookupStarted = true;
            lookupTotal = result.youAreMissing().size();
            List<String> names = result.youAreMissing().stream()
                .map(ModMatcherCodec.ModEntry::name)
                .collect(Collectors.toList());
            ModrinthApi.lookupMissing(names, progress -> {
                lookupProgress = progress;
            }).thenAccept(results -> {
                Minecraft.getInstance().execute(() -> {
                    modrinthResults = results;
                    lookupDone = true;
                    // Auto-check all mods that have download URLs
                    for (ModEntry entry : missingEntries) {
                        if (entry.modName != null) {
                            ModrinthResult mr = modrinthResults.get(entry.modName);
                            if (mr != null && mr.downloadUrl() != null) {
                                entry.checked = true;
                            }
                        }
                    }
                    updateDownloadButton();
                    if (!results.isEmpty()) {
                        modrinthBtn.active = true;
                    }
                });
            });
        }
    }

    private void toggleSelectAll() {
        // If any downloadable are unchecked, check all. Otherwise uncheck all.
        boolean anyUnchecked = missingEntries.stream()
            .filter(e -> e.modName != null && modrinthResults.containsKey(e.modName)
                && modrinthResults.get(e.modName).downloadUrl() != null)
            .anyMatch(e -> !e.checked);

        for (ModEntry entry : missingEntries) {
            if (entry.modName != null && modrinthResults.containsKey(entry.modName)
                && modrinthResults.get(entry.modName).downloadUrl() != null) {
                entry.checked = anyUnchecked;
            }
        }
        updateDownloadButton();
    }

    private void updateDownloadButton() {
        long checkedCount = missingEntries.stream()
            .filter(e -> e.checked && e.modName != null && modrinthResults.containsKey(e.modName)
                && modrinthResults.get(e.modName).downloadUrl() != null)
            .count();
        downloadBtn.active = checkedCount > 0 && !downloading;
        downloadBtn.setMessage(Component.literal("Download " + checkedCount + " Selected"));
    }

    private void openSelectedOnModrinth() {
        ModEntry selected = entryList.getSelected();
        if (selected != null && selected.modName != null) {
            ModrinthResult mr = modrinthResults.get(selected.modName);
            if (mr != null && mr.pageUrl() != null) {
                Util.getPlatform().openUri(mr.pageUrl());
            }
        }
    }

    private void startDownloads() {
        if (downloading || modrinthResults.isEmpty()) return;
        downloading = true;
        downloadBtn.active = false;
        selectAllBtn.active = false;
        downloadBtn.setMessage(Component.literal("Downloading..."));

        List<ModrinthResult> toDownload = missingEntries.stream()
            .filter(e -> e.checked && e.modName != null && modrinthResults.containsKey(e.modName))
            .map(e -> modrinthResults.get(e.modName))
            .filter(r -> r.downloadUrl() != null)
            .collect(Collectors.toList());

        Path modsDir = ModListExporter.getModsDir();

        ModDownloader.downloadAll(toDownload, modsDir, progress -> {
            downloadStatus = "Downloading " + progress.completed() + "/" + progress.total() + ": " + progress.currentMod();
        }).thenAccept(paths -> {
            Minecraft.getInstance().execute(() -> {
                downloadedCount = paths.size();
                downloadsDone = true;
                downloadStatus = "Downloaded " + downloadedCount + " mods! Restart Minecraft to load them.";
                downloadBtn.setMessage(Component.literal("Done!"));
            });
        }).exceptionally(e -> {
            Minecraft.getInstance().execute(() -> {
                downloadStatus = "Some downloads failed. Check logs.";
                downloadBtn.setMessage(Component.literal("Done (with errors)"));
            });
            return null;
        });
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);

        int cx = width / 2;
        graphics.drawCenteredString(font, title, cx, 6, 0xD8A0FF);

        // Summary line
        String summary = "Matched: " + result.matched().size()
            + "  |  Version Diff: " + result.versionMismatch().size()
            + "  |  You're Missing: " + result.youAreMissing().size()
            + "  |  They're Missing: " + result.theyAreMissing().size();
        graphics.drawCenteredString(font, summary, cx, 18, 0xCCCCCC);

        // Modrinth/download status
        int statusY = height - 32;
        if (downloading || downloadsDone) {
            int color = downloadsDone ? 0x55FF55 : 0xFFFF55;
            graphics.drawCenteredString(font, downloadStatus, cx, statusY, color);
        } else if (!lookupDone && lookupStarted) {
            graphics.drawCenteredString(font, "Looking up mods on Modrinth... " + lookupProgress + "/" + lookupTotal, cx, statusY, 0xAAAAFF);
        } else if (lookupDone) {
            long found = modrinthResults.values().stream().filter(r -> r.downloadUrl() != null).count();
            graphics.drawCenteredString(font, "Found " + found + "/" + lookupTotal + " on Modrinth", cx, statusY, 0x88FF88);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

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

    private class ModEntry extends ObjectSelectionList.Entry<ModEntry> {
        private final String text;
        private final int color;
        private final String modName;
        private final boolean checkable;
        private boolean checked = false;

        public ModEntry(String text, int color, String modName, boolean checkable) {
            this.text = text;
            this.color = color;
            this.modName = modName;
            this.checkable = checkable;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (checkable && button == 0) {
                // Only toggle if there's a downloadable result
                if (modName != null && modrinthResults.containsKey(modName)
                    && modrinthResults.get(modName).downloadUrl() != null) {
                    checked = !checked;
                    updateDownloadButton();
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        @Override
        public void render(@Nonnull GuiGraphics graphics, int index, int top, int left, int entryWidth, int entryHeight,
                          int mouseX, int mouseY, boolean hovered, float partialTick) {
            if (!text.isEmpty()) {
                int textX = left + 4;

                // Draw checkbox for missing entries
                if (checkable && modName != null) {
                    boolean canDownload = modrinthResults.containsKey(modName)
                        && modrinthResults.get(modName).downloadUrl() != null;
                    if (canDownload) {
                        // Checkbox
                        int cbX = left + 2;
                        int cbY = top + 2;
                        int cbSize = 10;
                        // Box outline
                        graphics.fill(cbX, cbY, cbX + cbSize, cbY + cbSize, 0xFFAAAAAA);
                        graphics.fill(cbX + 1, cbY + 1, cbX + cbSize - 1, cbY + cbSize - 1, 0xFF333333);
                        if (checked) {
                            // Checkmark (filled green square)
                            graphics.fill(cbX + 2, cbY + 2, cbX + cbSize - 2, cbY + cbSize - 2, 0xFF55FF55);
                        }
                        textX = left + 16;
                    }
                }

                graphics.drawString(font, text.trim(), textX, top + 3, color);

                // Modrinth status indicator
                if (modName != null && modrinthResults.containsKey(modName)) {
                    ModrinthResult mr = modrinthResults.get(modName);
                    if (mr.downloadUrl() != null) {
                        graphics.drawString(font, "[Modrinth]", left + entryWidth - 60, top + 3, 0x55FF55);
                    } else if (mr.pageUrl() != null) {
                        graphics.drawString(font, "[Page Only]", left + entryWidth - 68, top + 3, 0xAAAAFF);
                    }
                }
            }
        }

        @Nonnull
        @Override
        public Component getNarration() {
            return Component.literal(text);
        }
    }
}
