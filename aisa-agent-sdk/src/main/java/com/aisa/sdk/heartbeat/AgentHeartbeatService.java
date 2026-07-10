package com.aisa.sdk.heartbeat;

import com.aisa.sdk.identity.AgentIdentityProvider;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.jboss.logging.Logger;

import java.lang.management.ManagementFactory;
import com.sun.management.OperatingSystemMXBean;

@ApplicationScoped
public class AgentHeartbeatService {

    private static final Logger LOG = Logger.getLogger(AgentHeartbeatService.class);

    @Inject
    AgentIdentityProvider identityProvider;

    @Inject
    MeterRegistry meterRegistry;

    @Inject
    @Channel("aisa-agent-heartbeat")
    Emitter<HeartbeatEvent> heartbeatEmitter;

    @Scheduled(every = "30s", delayed = "10s")
    public void sendHeartbeat() {
        try {
            String agentId = identityProvider.getIdentity().agentId();
            String status = "UP";

            // Estimate local operation latency in ms (approx)
            long start = System.nanoTime();
            Runtime.getRuntime().freeMemory();
            long latencyMs = (System.nanoTime() - start) / 1_000_000;
            if (latencyMs <= 0) {
                latencyMs = 1; // standard lower bound for precision
            }

            // Memory usage (Heap used memory in MB)
            long memoryUsage = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024);

            // CPU Usage
            double cpuUsage = getCpuUsage();

            HeartbeatEvent heartbeat = new HeartbeatEvent(
                    agentId,
                    status,
                    latencyMs,
                    memoryUsage,
                    cpuUsage
            );

            LOG.infof("Publishing heartbeat for agent '%s' to Kafka: %s", agentId, heartbeat);
            heartbeatEmitter.send(heartbeat);
        } catch (Exception e) {
            LOG.error("Failed to generate and emit agent heartbeat", e);
        }
    }

    private double getCpuUsage() {
        try {
            var cpuMetric = meterRegistry.get("process.cpu.usage").gauge();
            if (cpuMetric != null) {
                double val = cpuMetric.value();
                if (!Double.isNaN(val) && val >= 0.0) {
                    return val;
                }
            }
        } catch (Exception e) {
            // fallback
        }

        try {
            var osBean = ManagementFactory.getOperatingSystemMXBean();
            if (osBean instanceof OperatingSystemMXBean sunOsBean) {
                double val = sunOsBean.getProcessCpuLoad();
                if (val >= 0.0) {
                    return val;
                }
            }
        } catch (Exception e) {
            // ignore
        }
        return 0.0;
    }
}
