package com.tahadeab.noorplayer.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AiModelManagerTest {
    private fun tempDir(): File = Files.createTempDirectory("noor-model-test").toFile()

    @Test
    fun unavailableRuntimeReportsHonestly() {
        val runtime: OnDeviceAiRuntime = UnavailableAiRuntime
        assertTrue(runtime.availability() is AiAvailability.Unavailable)
        assertTrue(runtime.loadedModels().isEmpty())
    }

    @Test
    fun importsListsAndDeletesAllowedModels() {
        val dir = tempDir()
        val source = File(dir, "tiny.gguf").apply { writeText("model-bytes") }
        val manager = AiModelManager(File(dir, "models"))
        val result = manager.importModel(source)
        assertTrue(result.isSuccess)
        val info = result.getOrThrow()
        assertEquals(64, info.sha256.length)
        assertEquals("tiny", info.displayName)
        assertEquals(1, manager.listModels().size)
        assertTrue(manager.deleteModel("tiny.gguf"))
        assertTrue(manager.listModels().isEmpty())
        assertFalse(manager.deleteModel("../tiny.gguf"))
        dir.deleteRecursively()
    }

    @Test
    fun rejectsUnsupportedAndOversizedModels() {
        val dir = tempDir()
        val manager = AiModelManager(File(dir, "models"))
        val apk = File(dir, "bad.apk").apply { writeText("x") }
        assertTrue(manager.importModel(apk).isFailure)
        val big = File(dir, "big.gguf").apply { writeBytes(ByteArray(2048)) }
        assertTrue(manager.importModel(big, maxBytes = 1024).isFailure)
        dir.deleteRecursively()
    }
}
