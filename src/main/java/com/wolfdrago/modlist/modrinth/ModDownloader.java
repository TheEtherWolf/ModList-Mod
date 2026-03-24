package com.wolfdrago.modlist.modrinth;

import com.wolfdrago.modlist.ModListMod;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class ModDownloader {

    private static final String USER_AGENT = "Ether/ModMatcher/1.1.0";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ModMatcher-Download");
        t.setDaemon(true);
        return t;
    });

    public record DownloadProgress(int completed, int total, String currentMod) {}

    public static CompletableFuture<Path> downloadMod(ModrinthResult result, Path modsDir) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (result.downloadUrl() == null) {
                    throw new RuntimeException("No download URL for " + result.name());
                }
                if (!result.downloadUrl().startsWith("https://cdn.modrinth.com/")) {
                    throw new RuntimeException("Untrusted download URL for " + result.name());
                }
                String fileName = result.fileName();
                if (fileName == null || !fileName.endsWith(".jar")) {
                    throw new RuntimeException("Invalid filename for " + result.name());
                }

                Path target = modsDir.resolve(fileName);
                Path temp = modsDir.resolve(fileName + ".tmp");

                HttpURLConnection conn = (HttpURLConnection) new URL(result.downloadUrl()).openConnection();
                conn.setRequestProperty("User-Agent", USER_AGENT);
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(true);

                try (InputStream in = conn.getInputStream()) {
                    Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    conn.disconnect();
                }

                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                ModListMod.LOGGER.info("Downloaded: {}", fileName);
                return target;
            } catch (Exception e) {
                ModListMod.LOGGER.error("Download failed for {}: {}", result.name(), e.getMessage());
                throw new RuntimeException("Download failed: " + result.name(), e);
            }
        }, EXECUTOR);
    }

    public static CompletableFuture<List<Path>> downloadAll(
            List<ModrinthResult> mods, Path modsDir, Consumer<DownloadProgress> progressCallback) {
        return CompletableFuture.supplyAsync(() -> {
            List<Path> downloaded = new ArrayList<>();
            int total = mods.size();
            for (int i = 0; i < total; i++) {
                ModrinthResult mod = mods.get(i);
                if (mod.downloadUrl() == null) continue;
                try {
                    Path path = downloadMod(mod, modsDir).join();
                    downloaded.add(path);
                } catch (Exception e) {
                    ModListMod.LOGGER.error("Failed to download {}: {}", mod.name(), e.getMessage());
                }
                int completed = i + 1;
                if (progressCallback != null) {
                    net.minecraft.client.Minecraft.getInstance().execute(
                        () -> progressCallback.accept(new DownloadProgress(completed, total, mod.name()))
                    );
                }
            }
            return downloaded;
        }, EXECUTOR);
    }
}
