package com.wolfdrago.modlist.modrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wolfdrago.modlist.ModListMod;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class ModrinthApi {

    private static final String BASE_URL = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "Ether/ModMatcher/1.1.0";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ModMatcher-Modrinth");
        t.setDaemon(true);
        return t;
    });

    private static final Map<String, Optional<ModrinthResult>> CACHE = new HashMap<>();

    public static CompletableFuture<Optional<ModrinthResult>> searchByName(String modName) {
        if (CACHE.containsKey(modName.toLowerCase())) {
            return CompletableFuture.completedFuture(CACHE.get(modName.toLowerCase()));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                String encoded = URLEncoder.encode(modName, StandardCharsets.UTF_8);
                String facets = URLEncoder.encode("[[\"versions:1.20.1\"],[\"loaders:forge\"],[\"project_type:mod\"]]", StandardCharsets.UTF_8);
                String url = BASE_URL + "/search?query=" + encoded + "&facets=" + facets + "&limit=5";

                JsonObject response = httpGet(url);
                JsonArray hits = response.getAsJsonArray("hits");
                if (hits == null || hits.isEmpty()) {
                    CACHE.put(modName.toLowerCase(), Optional.empty());
                    return Optional.empty();
                }

                // Find best match — prefer exact title match
                JsonObject bestHit = null;
                for (JsonElement hit : hits) {
                    JsonObject obj = hit.getAsJsonObject();
                    String title = obj.get("title").getAsString();
                    if (title.equalsIgnoreCase(modName)) {
                        bestHit = obj;
                        break;
                    }
                }
                if (bestHit == null) {
                    bestHit = hits.get(0).getAsJsonObject();
                }

                String projectId = bestHit.get("project_id").getAsString();
                String slug = bestHit.get("slug").getAsString();
                String name = bestHit.get("title").getAsString();
                String pageUrl = "https://modrinth.com/mod/" + slug;

                // Get version files for 1.20.1 forge
                Optional<ModrinthResult> result = fetchDownloadUrl(projectId, slug, name, pageUrl);
                CACHE.put(modName.toLowerCase(), result);
                return result;
            } catch (Exception e) {
                ModListMod.LOGGER.warn("Modrinth lookup failed for '{}': {}", modName, e.getMessage());
                CACHE.put(modName.toLowerCase(), Optional.empty());
                return Optional.empty();
            }
        }, EXECUTOR);
    }

    private static Optional<ModrinthResult> fetchDownloadUrl(String projectId, String slug, String name, String pageUrl) {
        try {
            String url = BASE_URL + "/project/" + projectId + "/version"
                + "?loaders=" + URLEncoder.encode("[\"forge\"]", StandardCharsets.UTF_8)
                + "&game_versions=" + URLEncoder.encode("[\"1.20.1\"]", StandardCharsets.UTF_8);

            JsonArray versions = httpGetArray(url);
            if (versions == null || versions.isEmpty()) {
                return Optional.of(new ModrinthResult(projectId, slug, name, pageUrl, null, null));
            }

            // Get the first (latest) version's primary file
            JsonObject version = versions.get(0).getAsJsonObject();
            JsonArray files = version.getAsJsonArray("files");
            for (JsonElement fileEl : files) {
                JsonObject file = fileEl.getAsJsonObject();
                boolean primary = file.has("primary") && file.get("primary").getAsBoolean();
                if (primary || files.size() == 1) {
                    String downloadUrl = file.get("url").getAsString();
                    String fileName = file.get("filename").getAsString();
                    if (downloadUrl.startsWith("https://cdn.modrinth.com/")) {
                        return Optional.of(new ModrinthResult(projectId, slug, name, pageUrl, downloadUrl, fileName));
                    }
                }
            }
            // Fallback: first file
            JsonObject file = files.get(0).getAsJsonObject();
            String downloadUrl = file.get("url").getAsString();
            String fileName = file.get("filename").getAsString();
            if (downloadUrl.startsWith("https://cdn.modrinth.com/")) {
                return Optional.of(new ModrinthResult(projectId, slug, name, pageUrl, downloadUrl, fileName));
            }
            return Optional.of(new ModrinthResult(projectId, slug, name, pageUrl, null, null));
        } catch (Exception e) {
            ModListMod.LOGGER.warn("Failed to fetch download URL for {}: {}", name, e.getMessage());
            return Optional.of(new ModrinthResult(projectId, slug, name, pageUrl, null, null));
        }
    }

    public static CompletableFuture<Map<String, ModrinthResult>> lookupMissing(
            List<String> modNames, Consumer<Integer> progressCallback) {
        return CompletableFuture.supplyAsync(() -> {
            Map<String, ModrinthResult> results = new LinkedHashMap<>();
            int done = 0;
            for (String name : modNames) {
                try {
                    Optional<ModrinthResult> result = searchByName(name).join();
                    result.ifPresent(r -> results.put(name, r));
                } catch (Exception e) {
                    ModListMod.LOGGER.warn("Lookup failed for {}: {}", name, e.getMessage());
                }
                done++;
                if (progressCallback != null) {
                    int finalDone = done;
                    net.minecraft.client.Minecraft.getInstance().execute(() -> progressCallback.accept(finalDone));
                }
                // Small delay to be nice to Modrinth
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
            }
            return results;
        }, EXECUTOR);
    }

    private static JsonObject httpGet(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } finally {
            conn.disconnect();
        }
    }

    private static JsonArray httpGetArray(String urlStr) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        try (InputStreamReader reader = new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonArray();
        } finally {
            conn.disconnect();
        }
    }
}
