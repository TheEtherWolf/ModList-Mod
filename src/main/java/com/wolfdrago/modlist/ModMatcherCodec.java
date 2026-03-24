package com.wolfdrago.modlist;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

public class ModMatcherCodec {

    private static final String PREFIX = "MM1|";

    public record ModEntry(String modId, String name, String version) {}

    public static String encode(List<ModEntry> entries) {
        StringBuilder sb = new StringBuilder();
        for (ModEntry e : entries) {
            sb.append(e.modId).append('|').append(e.name).append('|').append(e.version).append('\n');
        }
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            DeflaterOutputStream dos = new DeflaterOutputStream(baos, new Deflater(Deflater.BEST_COMPRESSION));
            dos.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            dos.close();
            return PREFIX + Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode mod list", e);
        }
    }

    public static List<ModEntry> decode(String code) {
        if (!code.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Invalid mod matcher code (missing MM1| prefix)");
        }
        String data = code.substring(PREFIX.length()).trim();
        try {
            byte[] compressed = Base64.getDecoder().decode(data);
            InflaterInputStream iis = new InflaterInputStream(new ByteArrayInputStream(compressed), new Inflater());
            String text = new String(iis.readAllBytes(), StandardCharsets.UTF_8);
            iis.close();

            List<ModEntry> entries = new ArrayList<>();
            for (String line : text.split("\n")) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\|", 3);
                if (parts.length >= 3) {
                    entries.add(new ModEntry(parts[0], parts[1], parts[2]));
                }
            }
            return entries;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to decode mod list", e);
        }
    }
}
