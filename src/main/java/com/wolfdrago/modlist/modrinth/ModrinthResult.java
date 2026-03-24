package com.wolfdrago.modlist.modrinth;

public record ModrinthResult(
    String projectId,
    String slug,
    String name,
    String pageUrl,
    String downloadUrl,
    String fileName
) {}
