package com.wolfdrago.modlist;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class ModListComparer {

    public record CompareResult(
        List<String> matched,
        List<String> youAreMissing,
        List<String> theyAreMissing
    ) {}

    public record EnhancedCompareResult(
        List<MatchedEntry> matched,
        List<VersionMismatch> versionMismatch,
        List<ModMatcherCodec.ModEntry> youAreMissing,
        List<ModMatcherCodec.ModEntry> theyAreMissing
    ) {}

    public record MatchedEntry(String name, String version) {}
    public record VersionMismatch(String name, String yourVersion, String theirVersion) {}

    public static EnhancedCompareResult compareEntries(
            List<ModMatcherCodec.ModEntry> yours, List<ModMatcherCodec.ModEntry> theirs) {
        Map<String, ModMatcherCodec.ModEntry> yourMap = yours.stream()
            .collect(Collectors.toMap(e -> e.modId().toLowerCase(), e -> e, (a, b) -> a));
        Map<String, ModMatcherCodec.ModEntry> theirMap = theirs.stream()
            .collect(Collectors.toMap(e -> e.modId().toLowerCase(), e -> e, (a, b) -> a));

        List<MatchedEntry> matched = new ArrayList<>();
        List<VersionMismatch> versionMismatch = new ArrayList<>();
        List<ModMatcherCodec.ModEntry> youAreMissing = new ArrayList<>();
        List<ModMatcherCodec.ModEntry> theyAreMissing = new ArrayList<>();

        for (ModMatcherCodec.ModEntry their : theirs) {
            ModMatcherCodec.ModEntry your = yourMap.get(their.modId().toLowerCase());
            if (your != null) {
                if (your.version().equals(their.version())) {
                    matched.add(new MatchedEntry(your.name(), your.version()));
                } else {
                    versionMismatch.add(new VersionMismatch(your.name(), your.version(), their.version()));
                }
            } else {
                youAreMissing.add(their);
            }
        }

        for (ModMatcherCodec.ModEntry your : yours) {
            if (!theirMap.containsKey(your.modId().toLowerCase())) {
                theyAreMissing.add(your);
            }
        }

        matched.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
        versionMismatch.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
        youAreMissing.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
        theyAreMissing.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));

        return new EnhancedCompareResult(matched, versionMismatch, youAreMissing, theyAreMissing);
    }

    public static void writeEnhancedResult(EnhancedCompareResult result, Path outputFile) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("=== MOD MATCHER COMPARISON ===");
        lines.add("");
        lines.add("--- MATCHED (" + result.matched().size() + ") ---");
        result.matched().forEach(m -> lines.add(m.name() + " v" + m.version()));
        lines.add("");
        lines.add("--- VERSION MISMATCH (" + result.versionMismatch().size() + ") ---");
        result.versionMismatch().forEach(m -> lines.add(m.name() + ": yours v" + m.yourVersion() + " / theirs v" + m.theirVersion()));
        lines.add("");
        lines.add("--- YOU'RE MISSING (" + result.youAreMissing().size() + ") ---");
        result.youAreMissing().forEach(m -> lines.add(m.name() + " v" + m.version()));
        lines.add("");
        lines.add("--- THEY'RE MISSING (" + result.theyAreMissing().size() + ") ---");
        result.theyAreMissing().forEach(m -> lines.add(m.name() + " v" + m.version()));
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
    }

    // Legacy support for old text-only files
    public static CompareResult compare(List<String> yourMods, List<String> theirMods) {
        Set<String> yourSet = yourMods.stream().map(String::toLowerCase).collect(Collectors.toSet());
        Set<String> theirSet = theirMods.stream().map(String::toLowerCase).collect(Collectors.toSet());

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
        lines.add("--- YOU'RE MISSING (" + result.youAreMissing().size() + ") ---");
        result.youAreMissing().forEach(lines::add);
        lines.add("");
        lines.add("--- THEY'RE MISSING (" + result.theyAreMissing().size() + ") ---");
        result.theyAreMissing().forEach(lines::add);
        Files.write(outputFile, lines, StandardCharsets.UTF_8);
    }
}
