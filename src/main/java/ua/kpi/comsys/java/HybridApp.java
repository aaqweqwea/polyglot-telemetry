package ua.kpi.comsys.java;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import ua.kpi.comsys.polyglot.java.JavaServerLogRepository;
import ua.kpi.comsys.polyglot.java.LogAnalysisReport;
import ua.kpi.comsys.polyglot.kotlin.ServerTelemetryProcessor;
import ua.kpi.comsys.polyglot.kotlin.TelemetryExtensionsKt;

public class HybridApp {
    public static void main(String[] args) throws IOException {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");
        var repository = new JavaServerLogRepository();
        System.out.println("Extension Result: " + TelemetryExtensionsKt.clusterBadge(repository));

        try (var service = new ServerTelemetryProcessor(repository)) {
            CompletableFuture<LogAnalysisReport> future =
                    ServerTelemetryProcessor.analyzeLogsAsync(service, "edge-01");
            try {
                System.out.println("Processed result: " + future.join());
            } catch (CompletionException e) {
                if (e.getCause() instanceof IOException failure) {
                    throw failure;
                }
                throw e;
            }
        }
    }
}
