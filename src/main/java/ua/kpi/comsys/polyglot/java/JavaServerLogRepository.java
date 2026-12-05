package ua.kpi.comsys.polyglot.java;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import org.jspecify.annotations.Nullable;

public class JavaServerLogRepository {
    private static final Map<String, Map<Integer, String>> LOGS = Map.of(
            "edge-01", Map.of(
                    0, "INFO link-ready\nERROR frame-dropped\nwarn retry-planned",
                    1, "WARN queue-growing\nerror timeout\nWARN retry-limit",
                    3, "DEBUG error_rate=0.02\nINFO previous=WARNING",
                    5, "ERROR session-closed\nWARN backoff"),
            "edge-02", Map.of(0, "INFO ready\nWARN clock-drift"));

    public @Nullable String fetchLogChunk(String serverId, int chunkIndex) {
        Objects.requireNonNull(serverId, "Server ID required");
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(150, 251));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new UncheckedIOException(new IOException("Log read interrupted", e));
        }
        return LOGS.getOrDefault(serverId, Map.of()).get(chunkIndex);
    }

    public String getClusterRegion() {
        return "EU-WEST-COMSYS";
    }
}
