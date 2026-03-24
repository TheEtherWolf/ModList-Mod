package com.wolfdrago.modlist;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ModListExporter {

    private static final Set<String> FILTERED_MODS = Set.of("minecraft", "forge", "modlistmod");

    public static Path getModListDir() throws IOException {
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("modlists");
        Files.createDirectories(dir);
        return dir;
    }

    public static Path getModsDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("mods");
    }

    public static List<ModMatcherCodec.ModEntry> getModEntries() {
        return ModList.get().getMods().stream()
            .filter(mod -> !FILTERED_MODS.contains(mod.getModId()))
            .map(mod -> new ModMatcherCodec.ModEntry(
                mod.getModId(),
                mod.getDisplayName(),
                mod.getVersion().toString()
            ))
            .sorted((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()))
            .collect(Collectors.toList());
    }

    public static int exportModList(Path outputFile) throws IOException {
        List<ModMatcherCodec.ModEntry> entries = getModEntries();
        List<String> lines = entries.stream()
            .map(e -> e.name() + " (" + e.modId() + ") v" + e.version())
            .collect(Collectors.toList());
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
        return entries.size();
    }

    public static String exportToClipboard() {
        List<ModMatcherCodec.ModEntry> entries = getModEntries();
        String code = ModMatcherCodec.encode(entries);
        StringSelection selection = new StringSelection(code);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, null);
        return entries.size() + " mods copied to clipboard";
    }

    public static List<ModMatcherCodec.ModEntry> importFromClipboard() throws Exception {
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        String text = (String) clipboard.getData(DataFlavor.stringFlavor);
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Clipboard is empty");
        }
        text = text.trim();
        if (text.startsWith("MM1|")) {
            return ModMatcherCodec.decode(text);
        }
        throw new IllegalArgumentException("No valid Mod Matcher code found in clipboard. Ask your friend to use Export to Clipboard.");
    }

    public static List<String> readModListFile(Path inputFile) throws IOException {
        return Files.readAllLines(inputFile, StandardCharsets.UTF_8).stream()
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toList());
    }

    public static List<String> getCurrentModNames() {
        return ModList.get().getMods().stream()
            .filter(mod -> !FILTERED_MODS.contains(mod.getModId()))
            .map(IModInfo::getDisplayName)
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.toList());
    }
}
