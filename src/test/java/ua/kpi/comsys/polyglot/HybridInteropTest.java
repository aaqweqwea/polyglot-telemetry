package ua.kpi.comsys.polyglot;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ua.kpi.comsys.polyglot.java.JavaServerLogRepository;
import ua.kpi.comsys.polyglot.java.LogChunkRequest;
import ua.kpi.comsys.polyglot.kotlin.ServerTelemetryProcessor;
import ua.kpi.comsys.polyglot.kotlin.TelemetryExtensionsKt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HybridInteropTest {
    @Test
    @Timeout(5)
    void javaCallsStaticExtensionAndFacadeWithKotlinDefaults() throws IOException {
        var repository = new JavaServerLogRepository();
        assertEquals("=== CLUSTER: EU-WEST-COMSYS ===", TelemetryExtensionsKt.clusterBadge(repository));
        try (var service = new ServerTelemetryProcessor(repository)) {
            var result = ServerTelemetryProcessor.analyzeLogsAsync(service, "edge-01").join();
            assertEquals("edge-01", result.serverId());
            assertEquals(3, result.totalErrors());
            assertEquals(4, result.totalWarnings());
            assertTrue(result.durationMs() >= 150);

            var partial = service.analyzeLogsAsync("edge-01", 5, 5).join();
            assertEquals(1, partial.totalErrors());
            assertEquals(1, partial.totalWarnings());
        }
    }

    @Test
    @Timeout(5)
    void allChunksRunConcurrentlyOnVirtualThreadsAndMissingChunkAddsZero() throws IOException {
        var rendezvous = new CyclicBarrier(3);
        Set<Integer> visited = ConcurrentHashMap.newKeySet();
        var repository = new JavaServerLogRepository() {
            @Override
            public @Nullable String fetchLogChunk(String serverId, int index) {
                assertEquals("node-test", serverId);
                assertTrue(Thread.currentThread().isVirtual());
                visited.add(index);
                try {
                    rendezvous.await(2, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new AssertionError("Three chunk reads must overlap", e);
                }
                return switch (index) {
                    case 1 -> "eRrOr ERROR_CODE warn";
                    case 2 -> null;
                    case 3 -> "WARN warning ERROR";
                    default -> throw new AssertionError("Unexpected index");
                };
            }
        };

        try (var service = new ServerTelemetryProcessor(repository)) {
            var result = ServerTelemetryProcessor.analyzeLogsAsync(service, "node-test", 1, 3).join();
            assertEquals(Set.of(1, 2, 3), visited);
            assertEquals(2, result.totalErrors());
            assertEquals(2, result.totalWarnings());
        }
    }

    @Test
    @Timeout(5)
    void checkedIoFailureIsAvailableAsTheFutureCause() throws IOException {
        var repository = new JavaServerLogRepository() {
            @Override
            public @Nullable String fetchLogChunk(String serverId, int index) {
                throw new UncheckedIOException(new IOException("test read failure"));
            }
        };
        try (var service = new ServerTelemetryProcessor(repository)) {
            var future = service.analyzeLogsAsync("node-test", 0, 0);
            var failure = assertThrows(CompletionException.class, future::join);
            assertEquals("test read failure", assertInstanceOf(IOException.class, failure.getCause()).getMessage());
        }
    }

    @Test
    void validatesRequestRecordAndJavaFacadeBoundaries() {
        assertThrows(NullPointerException.class, () -> new LogChunkRequest(null, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> new LogChunkRequest("node-test", -1, 0));
        try (var service = new ServerTelemetryProcessor(new JavaServerLogRepository())) {
            assertThrows(IllegalArgumentException.class,
                    () -> ServerTelemetryProcessor.analyzeLogsAsync(service, "node-test", 2, 1));
        }
    }
}
