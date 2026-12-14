package nl.r1a.grassmaps.core

import kotlinx.coroutines.test.runTest
import nl.r1a.grassmaps.plugin.api.contract.PluginId
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.manifest.ProviderDeclaration
import nl.r1a.grassmaps.plugin.api.model.ProviderState
import nl.r1a.grassmaps.plugin.api.service.LogLevel
import nl.r1a.grassmaps.plugin.api.service.Logger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderRegistryTest {
    @Test
    fun throwingProviderIsDisabledAfterThreeFailures() =
        runTest {
            val provider = ThrowingTestProvider()
            val manifest =
                testManifest(
                    providers = listOf(ProviderDeclaration(contract = "test.throwing", version = "1.0.0")),
                )
            val host =
                testHost(testScheduler, manifest) {
                    TestPlugin(providers = listOf(provider))
                }
            val registry = ProviderRegistry(host)

            repeat(3) {
                val result =
                    registry.invoke(PluginId(TEST_PLUGIN_ID), provider.contract) { current ->
                        (current as ThrowingTestProvider).fail()
                    }
                assertEquals(
                    Outcome.Failure(AppError.PluginFailed(PluginId(TEST_PLUGIN_ID))),
                    result,
                )
            }

            assertEquals(3, provider.calls)
            val status = registry.statusOf(PluginId(TEST_PLUGIN_ID), provider.contract)
            assertNotNull(status)
            assertEquals(ProviderState.DISABLED, status?.state)
            assertEquals(3, status?.failures)

            val fourth =
                registry.invoke(PluginId(TEST_PLUGIN_ID), provider.contract) { current ->
                    (current as ThrowingTestProvider).fail()
                }

            assertEquals(
                Outcome.Failure(AppError.NotReady),
                fourth,
            )
            assertEquals(3, provider.calls)
        }

    @Test
    fun switchingThePluginBackOnClearsTheBreaker() =
        runTest {
            val provider = ThrowingTestProvider()
            val id = PluginId(TEST_PLUGIN_ID)
            val manifest =
                testManifest(
                    providers = listOf(ProviderDeclaration(contract = "test.throwing", version = "1.0.0")),
                )
            var activations = 0
            val host =
                testHost(testScheduler, manifest, enabledStore = MemoryEnabledStore(), switchable = setOf(id)) {
                    activations += 1
                    TestPlugin(providers = listOf(provider))
                }
            val registry = ProviderRegistry(host)
            repeat(ProviderRegistry.DEFAULT_FAILURE_LIMIT) {
                registry.invoke(id, provider.contract) { current -> (current as ThrowingTestProvider).fail() }
            }
            assertEquals(Outcome.Failure(AppError.NotReady), registry.invoke(id, provider.contract) { 0 })

            host.setEnabled(id, enabled = false)
            host.setEnabled(id, enabled = true)

            assertEquals(Outcome.Success(SEVEN), registry.invoke(id, provider.contract) { SEVEN })
            assertEquals(2, activations)
            assertEquals(ProviderState.ACTIVE, registry.statusOf(id, provider.contract)?.state)
        }

    /** A failed provider call leaves a log record naming the cause, not only PluginFailed. */
    @Test
    fun aThrowingProviderLeavesALogRecord() =
        runTest {
            val provider = ThrowingTestProvider()
            val manifest =
                testManifest(
                    providers = listOf(ProviderDeclaration(contract = "test.throwing", version = "1.0.0")),
                )
            val host =
                testHost(testScheduler, manifest) {
                    TestPlugin(providers = listOf(provider))
                }
            val logger = RecordingLogger()
            val registry = ProviderRegistry(host, logger = logger)

            registry.invoke(PluginId(TEST_PLUGIN_ID), provider.contract) { current ->
                (current as ThrowingTestProvider).fail()
            }

            assertTrue(logger.records.any { it.second == LogLevel.WARN && "IllegalStateException" in it.third })
        }

    /** A sink that throws (an unmocked platform log on the JVM) must not break the reported call. */
    @Test
    fun aThrowingLoggerDoesNotBreakTheFailedCall() =
        runTest {
            val provider = ThrowingTestProvider()
            val manifest =
                testManifest(
                    providers = listOf(ProviderDeclaration(contract = "test.throwing", version = "1.0.0")),
                )
            val host =
                testHost(testScheduler, manifest) {
                    TestPlugin(providers = listOf(provider))
                }
            val registry = ProviderRegistry(host, logger = ThrowingLogger())

            val result =
                registry.invoke(PluginId(TEST_PLUGIN_ID), provider.contract) { current ->
                    (current as ThrowingTestProvider).fail()
                }

            assertEquals(Outcome.Failure(AppError.PluginFailed(PluginId(TEST_PLUGIN_ID))), result)
        }

    private class ThrowingLogger : Logger {
        override fun log(
            level: LogLevel,
            tag: String,
            message: String,
        ): Unit = throw RuntimeException("log sink unavailable")
    }

    private class RecordingLogger : Logger {
        val records = mutableListOf<Triple<String, LogLevel, String>>()

        override fun log(
            level: LogLevel,
            tag: String,
            message: String,
        ) {
            records += Triple(tag, level, message)
        }
    }

    private companion object {
        const val SEVEN = 7
    }
}
