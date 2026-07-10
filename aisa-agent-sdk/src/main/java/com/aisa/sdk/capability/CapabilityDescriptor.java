package com.aisa.sdk.capability;

import java.util.List;

public record CapabilityDescriptor(
        String name,
        List<String> capabilities
) {}
