package com.aisa.sdk.memory;

import java.time.Instant;

public record MemoryEntry(
        String role,
        String content,
        Instant timestamp
) {}
