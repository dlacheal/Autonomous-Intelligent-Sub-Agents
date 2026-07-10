package com.aisa.sdk.identity;

import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
@DefaultBean
public class DefaultAgentIdentityProvider implements AgentIdentityProvider {

    @ConfigProperty(name = "aisa.agent.id", defaultValue = "unknown-agent")
    String agentId;

    @ConfigProperty(name = "aisa.agent.name", defaultValue = "aisa-unknown")
    String name;

    @ConfigProperty(name = "aisa.agent.version", defaultValue = "1.0.0")
    String version;

    @ConfigProperty(name = "aisa.agent.type", defaultValue = "generic")
    String type;

    @ConfigProperty(name = "aisa.agent.capabilities")
    Optional<List<String>> capabilities;

    @Override
    public AgentIdentity getIdentity() {
        return new AgentIdentity(
                agentId,
                name,
                version,
                type,
                capabilities.orElse(List.of())
        );
    }
}
