package com.aisa.sdk.capability;

import com.aisa.sdk.identity.AgentIdentity;
import com.aisa.sdk.identity.AgentIdentityProvider;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/agent/capabilities")
public class CapabilityResource {

    @Inject
    AgentIdentityProvider identityProvider;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public CapabilityDescriptor getCapabilities() {
        AgentIdentity identity = identityProvider.getIdentity();
        return new CapabilityDescriptor(identity.name(), identity.capabilities());
    }
}
