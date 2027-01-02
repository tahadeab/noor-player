package com.tahadeab.noorplayer.ai

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SrtGeneratorTest {

    @Test
    fun formatsTimestampsAndSrtBlocks() {
        assertEquals("00:00:00,000", SrtGenerator.formatTimestamp(-5L))
        assertEquals("01:02:03,045", SrtGenerator.formatTimestamp(3_723_045L))
        assertEquals("00:00:01.500", SrtGenerator.formatTimestamp(1_500L, '.'))

        val segments = listOf(
            TranscriptSegment(0L, 1_500L, "First line"),
            TranscriptSegment(1_500L, 3_000L, "   "),
            TranscriptSegment(3_000L, 4_250L, "Second line")
        )
        val srt = SrtGenerator.toSrt(segments)
        assertEquals(
            "1\n00:00:00,000 --> 00:00:01,500\nFirst line\n\n" +
                "2\n00:00:03,000 --> 00:00:04,250\nSecond line\n\n",
            srt
        )
        val vtt = SrtGenerator.toVtt(segments)
        assertTrue(vtt.startsWith("WEBVTT\n\n"))
        assertTrue(vtt.contains("00:00:00.000 --> 00:00:01.500"))
        assertTrue(vtt.contains("00:00:03.000 --> 00:00:04.250"))
        assertFalse(vtt.contains("   "))
    }

    @Test
    fun sanitizesFileNamesAndSavesSrtAndVtt() {
        val dir = Files.createTempDirectory("noor-srt-test").toFile()
        assertEquals("a_b_c", SrtGenerator.sanitizeBaseName("a/b:c"))
        assertEquals("transcript", SrtGenerator.sanitizeBaseName("   "))
        val segments = listOf(TranscriptSegment(100L, 900L, "مرحبا"))
        val srt = SrtGenerator.saveToDir(dir, "lecture/1", "SRT", segments)
        assertEquals("lecture_1.srt", srt.name)
        assertTrue(srt.readText(Charsets.UTF_8).contains("مرحبا"))

        val vtt = SrtGenerator.saveToDir(dir, "lecture/1", "VTT", segments)
        assertEquals("lecture_1.vtt", vtt.name)
        assertTrue(vtt.readText(Charsets.UTF_8).startsWith("WEBVTT"))

        val context = RuntimeEnvironment.getApplication()
        assertEquals("NoorTranscripts", SrtGenerator.outputDir(context).name)
        val saved = SrtGenerator.save(context, "demo", "SRT", segments)
        assertTrue(saved.isFile)
        saved.delete()
        dir.deleteRecursively()
    }

    @Test
    fun pipelineUsesRealPcmStageAndFakeRecognizerToWriteSrt() {
        val context = RuntimeEnvironment.getApplication()
        val fakePcm = ExtractedPcm(samples = shortArrayOf(1, 2, 3), durationMs = 2000L)
        var extractedUri: Uri? = null
        val extractor = object : PcmExtractor {
            override suspend fun extract(
                uri: Uri,
                onProgress: (Float) -> Unit,
                isCancelled: () -> Boolean
            ): ExtractedPcm {
                extractedUri = uri
                onProgress(1f)
                return fakePcm
            }
        }
        val fakeRecognizer = object : OnDeviceSpeechRecognizer {
            override val name = "fake-test-recognizer"
            override fun isAvailable() = true
            override suspend fun transcribe(
                pcm: ExtractedPcm,
                onProgress: (Float) -> Unit,
                isCancelled: () -> Boolean
            ): List<TranscriptSegment> {
                assertEquals(3, pcm.samples.size)
                onProgress(1f)
                return listOf(TranscriptSegment(0L, 2000L, "Offline transcript"))
            }
        }
        val stages = mutableListOf<TranscriptionStage>()
        val pipeline = TranscriptionPipeline(extractor, fakeRecognizer)
        val uri = Uri.parse("content://media/audio/1")
        val result = kotlinx.coroutines.runBlocking {
            pipeline.transcribe(
                context = context,
                uri = uri,
                baseName = "unit-test-transcript",
                format = "SRT",
                onStage = { stages += it },
                onProgress = {}
            )
        }
        assertTrue(result.isSuccess)
        val output = result.getOrThrow()
        assertEquals(uri, extractedUri)
        assertTrue(output.file.isFile)
        assertTrue(output.file.readText().contains("Offline transcript"))
        assertEquals(
            listOf(
                TranscriptionStage.EXTRACTING_AUDIO,
                TranscriptionStage.RECOGNIZING,
                TranscriptionStage.WRITING_SUBTITLE,
                TranscriptionStage.DONE
            ),
            stages
        )
        output.file.delete()
    }

    @Test
    fun pipelineFailsHonestlyWhenNoRecognizerBundled() {
        val context = RuntimeEnvironment.getApplication()
        val extractor = object : PcmExtractor {
            override suspend fun extract(
                uri: Uri,
                onProgress: (Float) -> Unit,
                isCancelled: () -> Boolean
            ): ExtractedPcm = error("extractor must not be called when no recognizer exists")
        }
        val pipeline = TranscriptionPipeline(extractor, UnavailableOnDeviceSpeechRecognizer)
        assertFalse(UnavailableOnDeviceSpeechRecognizer.isAvailable())
        val result = kotlinx.coroutines.runBlocking {
            pipeline.transcribe(context, Uri.parse("content://media/audio/1"), "nope")
        }
        assertTrue(result.isFailure)
        assertEquals("ON_DEVICE_SPEECH_UNAVAILABLE", result.exceptionOrNull()?.message)
        File(SrtGenerator.outputDir(context), "nope.srt").let { assertFalse(it.exists()) }
    }

    @Test
    fun downmixAndResampleConvertsStereo48kToMono16k() {
        val frames = 4800
        val stereo = ShortArray(frames * 2) { index ->
            // left = 1000, right = 3000 -> mono average 2000
            if (index % 2 == 0) 1000 else 3000
        }
        val mono = AudioPcmExtractor.downmixAndResample(stereo, 48_000, 2, 16_000)
        assertEquals(1600, mono.size)
        assertTrue(mono.all { kotlin.math.abs(it - 2000) <= 1 })
        assertTrue(AudioPcmExtractor.downmixAndResample(ShortArray(0), 44_100, 2).isEmpty())
        assertTrue(AudioPcmExtractor.downmixAndResample(ShortArray(10), 0, 2).isEmpty())
    }
}
