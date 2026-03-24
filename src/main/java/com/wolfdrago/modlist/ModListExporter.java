package com.wolfdrago.modlist;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ModListExporter {

    private static final Set<String> FILTERED_MODS = Set.of("minecraft", "forge");

    public static Path getModListDir() throws IOException {
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("modlists");
        Files.createDirectories(dir);
        return dir;
    }

    public static int exportModList(Path outputFile) throws IOException {
        List<String> names = ModList.get().getMods().stream()
            .filter(mod -> !FILTERED_MODS.contains(mod.getModId()))
            .map(IModInfo::getDisplayName)
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.toList());
        Files.write(outputFile, names, StandardCharsets.UTF_8);
        return names.size();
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
