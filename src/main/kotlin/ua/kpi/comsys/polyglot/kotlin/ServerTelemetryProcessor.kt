package ua.kpi.comsys.polyglot.kotlin

import java.io.IOException
import java.io.UncheckedIOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import kotlinx.coroutines.runInterruptible
import ua.kpi.comsys.polyglot.java.JavaServerLogRepository
import ua.kpi.comsys.polyglot.java.LogAnalysisReport
import ua.kpi.comsys.polyglot.java.LogChunkRequest

class ServerTelemetryProcessor(
    private val repository: JavaServerLogRepository
) : AutoCloseable {
    private val loomDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + loomDispatcher)
    private val whitespace = Regex("\\s+")

    suspend fun analyzeServerLogs(request: LogChunkRequest): LogAnalysisReport = coroutineScope {
        val start = System.nanoTime()
        val counts = (request.startChunk()..request.endChunk()).map { index ->
            async(loomDispatcher) {
                val chunk: String = runInterruptible {
                    try {
                        repository.fetchLogChunk(request.serverId(), index) ?: ""
                    } catch (failure: UncheckedIOException) {
                        throw failure.cause ?: failure
                    }
                }
                val words = chunk.split(whitespace)
                val errors = words.count { it.equals("ERROR", ignoreCase = true) }
                val warnings = words.count { it.equals("WARN", ignoreCase = true) }
                errors to warnings
            }
        }.awaitAll()

        LogAnalysisReport(
            request.serverId(),
            counts.sumOf { it.first },
            counts.sumOf { it.second },
            TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
        )
    }

    @JvmOverloads
    @Throws(IOException::class)
    fun analyzeLogsAsync(
        serverId: String,
        startChunk: Int = 0,
        endChunk: Int = 5
    ): CompletableFuture<LogAnalysisReport> {
        val request = LogChunkRequest(serverId, startChunk, endChunk)
        return scope.future { analyzeServerLogs(request) }
    }

    override fun close() {
        scope.cancel()
        loomDispatcher.close()
    }

    companion object {
        @JvmStatic
        @JvmOverloads
        @Throws(IOException::class)
        fun analyzeLogsAsync(
            service: ServerTelemetryProcessor,
            serverId: String,
            startChunk: Int = 0,
            endChunk: Int = 5
        ): CompletableFuture<LogAnalysisReport> =
            service.analyzeLogsAsync(serverId, startChunk, endChunk)
    }
}
