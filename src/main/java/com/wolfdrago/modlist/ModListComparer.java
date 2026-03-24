package com.wolfdrago.modlist;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ModListComparer {

    public record CompareResult(
        List<String> matched,
        List<String> youAreMissing,
        List<String> theyAreMissing
    ) {}

    public static CompareResult compare(List<String> yourMods, List<String> theirMods) {
        Set<String> yourSet = yourMods.stream()
            .map(String::toLowerCase)
            .collect(Collectors.toSet());
        Set<String> theirSet = theirMods.stream()
            .map(String::toLowerCase)
            .collect(Collectors.toSet());

        List<String> matched = yourMods.stream()
            .filter(m -> theirSet.contains(m.toLowerCase()))
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.toList());
        List<String> youAreMissing = theirMods.stream()
            .filter(m -> !yourSet.contains(m.toLowerCase()))
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.toList());
        List<String> theyAreMissing = yourMods.stream()
            .filter(m -> !theirSet.contains(m.toLowerCase()))
            .sorted(String.CASE_INSENSITIVE_ORDER)
            .collect(Collectors.toList());

        return new CompareResult(matched, youAreMissing, theyAreMissing);
    }

    public static void writeCompareResult(CompareResult result, Path outputFile) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("=== MOD LIST COMPARISON ===");
        lines.add("");
        lines.add("--- MATCHED (" + result.matched().size() + ") ---");
        result.matched().forEach(lines::add);
        lines.add("");
        lines.add("--- YOU ARE MISSING (" + result.youAreMissing().size() + ") ---");
        result.youAreMissing().forEach(lines::add);
        lines.add("");
        lines.add("--- THEY ARE MISSING (" + result.theyAreMissing().size() + ") ---");
        result.theyAreMissing().forEach(lines::add);
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
    }
}
