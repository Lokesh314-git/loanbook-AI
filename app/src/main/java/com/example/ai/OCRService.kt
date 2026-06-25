package com.example.ai

import android.graphics.Bitmap
import android.graphics.Matrix
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable

class OCRService : Closeable {

    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognizeBest(bitmap: Bitmap): ReceiptOcrText = withContext(Dispatchers.IO) {
        val rotationCandidates = listOf(0, -2, 2, -4, 4)
        var best: ReceiptOcrText? = null

        for (rotation in rotationCandidates) {
            val candidateBitmap = if (rotation == 0) bitmap else rotateBitmap(bitmap, rotation.toFloat())
            val result = recognizeOnce(candidateBitmap)
            val structuredLines = buildStructuredLines(result)
            val score = scoreText(result.text, structuredLines)
            val candidate = ReceiptOcrText(
                rawText = structuredLines.joinToString("\n").trim().ifBlank { result.text.trim() },
                structuredLines = structuredLines,
                selectedRotationDegrees = rotation,
                score = score
            )
            val currentBest = best
            if (currentBest == null || candidate.score > currentBest.score) {
                best = candidate
            }
            if (score >= 220) {
                break
            }
        }

        best ?: ReceiptOcrText(
            rawText = "",
            structuredLines = emptyList(),
            selectedRotationDegrees = 0,
            score = 0
        )
    }

    private fun recognizeOnce(bitmap: Bitmap): Text {
        val image = InputImage.fromBitmap(bitmap, 0)
        return Tasks.await(recognizer.process(image))
    }

    private fun buildStructuredLines(text: Text): List<String> {
        val lines = mutableListOf<String>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val normalized = line.text.trim()
                if (normalized.isNotBlank()) {
                    lines.add(normalized)
                }
            }
        }
        return if (lines.isNotEmpty()) lines else text.text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
    }

    private fun scoreText(text: String, structuredLines: List<String>): Int {
        val lineCount = structuredLines.size
        val digitCount = text.count(Char::isDigit)
        val letterCount = text.count(Char::isLetter)
        val amountMatches = Regex("""\b\d[\d,]*(?:\.\d+)?\b""").findAll(text).count()
        val dateMatches = Regex("""\b\d{1,4}[/-]\d{1,2}[/-]\d{1,4}\b""").findAll(text).count()
        val phoneMatches = Regex("""\b(?:\+?91[\s-]?)?[6-9]\d{9}\b""").findAll(text).count()

        return text.length +
            lineCount * 24 +
            digitCount * 2 +
            letterCount +
            amountMatches * 50 +
            dateMatches * 30 +
            phoneMatches * 25
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    override fun close() {
        try {
            recognizer.close()
        } catch (_: Exception) {
        }
    }
}
