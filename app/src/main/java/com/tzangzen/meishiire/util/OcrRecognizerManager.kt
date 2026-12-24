package com.tzangzen.meishiire.util

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.tzangzen.meishiire.CharBox
import com.tzangzen.meishiire.OcrLine
import com.tzangzen.meishiire.parser.TextNormalizer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object OcrRecognizerManager {

    data class OcrBatchOutput(
        val rawText: String,
        val lines: List<OcrLine>
    )

    private fun getJapaneseClient(): TextRecognizer =
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())

    private fun getChineseClient(): TextRecognizer =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    fun isChinesePreferred(preferredLang: String): Boolean {
        return preferredLang == CardLanguageHelper.LANG_ZH_CN ||
            preferredLang == CardLanguageHelper.LANG_ZH_TW
    }

    /**
     * Entry point for scan / image import:
     * - ja / en: use Japanese recognizer
     * - zh-CN / zh-TW: merge Chinese recognizer (primary) with Japanese recognizer (secondary)
     */
    fun recognizeForScan(
        image: InputImage,
        preferredLang: String,
        onSuccess: (OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (isChinesePreferred(preferredLang)) {
            runDualRecognizers(
                image = image,
                primaryClient = getChineseClient(),
                secondaryClient = getJapaneseClient(),
                primaryIsChinese = true,
                onSuccess = onSuccess,
                onFailure = onFailure
            )
        } else {
            val jaClient = getJapaneseClient()
            jaClient.process(image)
                .addOnSuccessListener { visionText ->
                    val lines = extractOcrLines(visionText)
                    val effectiveLines = if (lines.isNotEmpty()) {
                        lines
                    } else {
                        visionText.text.lines().filter { it.isNotBlank() }.map { OcrLine(text = it) }
                    }
                    val jaOutput = OcrBatchOutput(visionText.text, effectiveLines)
                    withNameArbitration(image, jaOutput, onSuccess)
                }
                .addOnFailureListener { e ->
                    onFailure(e)
                }
        }
    }

    fun recognizeVariants(src: Bitmap, onDone: (List<List<OcrLine>>) -> Unit) {
        val variants = OcrVoteConfig.VARIANTS
        val results = ArrayList<List<OcrLine>>(variants.size)
        val mainHandler = Handler(Looper.getMainLooper())

        fun deliverResult() {
            val out = results.toList()
            if (Looper.myLooper() == Looper.getMainLooper()) {
                onDone(out)
            } else {
                mainHandler.post { onDone(out) }
            }
        }

        fun step(idx: Int) {
            if (idx >= variants.size) {
                deliverResult()
                return
            }

            val name = variants[idx]
            val prepared = try {
                OcrVariantBitmaps.prepare(src, name)
            } catch (_: Throwable) {
                null
            }

            if (prepared == null) {
                results.add(emptyList())
                step(idx + 1)
                return
            }

            var advanced = false
            fun finishStep(lines: List<OcrLine>) {
                if (advanced) return
                advanced = true
                try {
                    if (prepared.bitmap !== src && !prepared.bitmap.isRecycled) {
                        prepared.bitmap.recycle()
                    }
                } catch (_: Throwable) {
                }
                results.add(lines)
                step(idx + 1)
            }

            try {
                val image = InputImage.fromBitmap(prepared.bitmap, 0)
                recognizeForScan(
                    image = image,
                    preferredLang = "ja",
                    onSuccess = { batchOut ->
                        val mapped = try {
                            batchOut.lines.map { line ->
                                OcrLine(
                                    text = line.text,
                                    left = ((line.left - prepared.padX) / prepared.scale).roundToInt(),
                                    top = ((line.top - prepared.padY) / prepared.scale).roundToInt(),
                                    right = ((line.right - prepared.padX) / prepared.scale).roundToInt(),
                                    bottom = ((line.bottom - prepared.padY) / prepared.scale).roundToInt(),
                                    charBoxes = null
                                )
                            }
                        } catch (_: Throwable) {
                            emptyList()
                        }
                        finishStep(mapped)
                    },
                    onFailure = {
                        finishStep(emptyList())
                    }
                )
            } catch (_: Throwable) {
                finishStep(emptyList())
            }
        }

        step(0)
    }

    /**
     * Auto-language scan entry point:
     * Run Japanese recognizer first to detect language; if zh-CN / zh-TW, rerun dual merge with Chinese primary (falling back to Japanese on failure).
     */
    fun recognizeForScanAuto(
        image: InputImage,
        @Suppress("UNUSED_PARAMETER") fallbackLang: String,
        onSuccess: (OcrBatchOutput, String?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val jaClient = getJapaneseClient()
        jaClient.process(image)
            .addOnSuccessListener { visionText ->
                val lines = extractOcrLines(visionText)
                val effectiveLines = if (lines.isNotEmpty()) {
                    lines
                } else {
                    visionText.text.lines().filter { it.isNotBlank() }.map { OcrLine(text = it) }
                }
                val jaOutput = OcrBatchOutput(visionText.text, effectiveLines)
                val jaText = effectiveLines.joinToString("\n") { it.text }
                val detected = CardLanguageDetector.detect(jaText)
                if (detected == CardLanguageHelper.LANG_ZH_CN || detected == CardLanguageHelper.LANG_ZH_TW) {
                    runDualRecognizers(
                        image = image,
                        primaryClient = getChineseClient(),
                        secondaryClient = getJapaneseClient(),
                        primaryIsChinese = true,
                        onSuccess = { dualOutput ->
                            onSuccess(dualOutput, detected)
                        },
                        onFailure = {
                            onSuccess(jaOutput, detected)
                        }
                    )
                } else {
                    getChineseClient().process(image)
                        .addOnSuccessListener { zhVision ->
                            val extractedZh = extractOcrLines(zhVision)
                            val zhLines = if (extractedZh.isNotEmpty()) {
                                extractedZh
                            } else {
                                zhVision.text.lines().filter { it.isNotBlank() }.map { OcrLine(text = it) }
                            }
                            val zhText = zhLines.joinToString("\n") { it.text }
                            val z = CardLanguageDetector.detectWithZh(jaText, zhText)
                            if (z != null) {
                                runDualRecognizers(
                                    image = image,
                                    primaryClient = getChineseClient(),
                                    secondaryClient = getJapaneseClient(),
                                    primaryIsChinese = true,
                                    onSuccess = { dualOutput ->
                                        onSuccess(dualOutput, z)
                                    },
                                    onFailure = {
                                        onSuccess(jaOutput, z)
                                    }
                                )
                            } else {
                                arbitrateWith(jaOutput, zhLines) { finalOutput ->
                                    onSuccess(finalOutput, detected)
                                }
                            }
                        }
                        .addOnFailureListener {
                            onSuccess(jaOutput, detected)
                        }
                }
            }
            .addOnFailureListener { e ->
                onFailure(e)
            }
    }

    private fun arbitrateWith(
        jaOutput: OcrBatchOutput,
        zhLines: List<OcrLine>,
        onDone: (OcrBatchOutput) -> Unit
    ) {
        if (!NameKanjiArbiter.ENABLED || jaOutput.lines.isEmpty()) {
            onDone(jaOutput)
            return
        }
        val arbitrated = NameKanjiArbiter.arbitrate(jaOutput.lines, zhLines)
        if (arbitrated == jaOutput.lines) {
            onDone(jaOutput)
        } else {
            onDone(
                OcrBatchOutput(
                    rawText = arbitrated.joinToString("\n") { it.text },
                    lines = arbitrated
                )
            )
        }
    }

    private fun withNameArbitration(
        image: InputImage,
        jaOutput: OcrBatchOutput,
        onDone: (OcrBatchOutput) -> Unit
    ) {
        if (!NameKanjiArbiter.ENABLED || jaOutput.lines.isEmpty()) {
            onDone(jaOutput)
            return
        }
        getChineseClient().process(image)
            .addOnSuccessListener { zhVision ->
                val zhLines = extractOcrLines(zhVision)
                arbitrateWith(jaOutput, zhLines, onDone)
            }
            .addOnFailureListener {
                onDone(jaOutput)
            }
    }

    /**
     * Re-OCR entry point:
     * Merge both recognizers, ordering primary/secondary by preferred language:
     * - zh-CN / zh-TW: Chinese primary, Japanese secondary
     * - ja / en: Japanese primary, Chinese secondary
     */
    fun recognizeForReOcr(
        image: InputImage,
        preferredLang: String,
        onSuccess: (OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val primaryIsZh = isChinesePreferred(preferredLang)
        val primary = if (primaryIsZh) getChineseClient() else getJapaneseClient()
        val secondary = if (primaryIsZh) getJapaneseClient() else getChineseClient()
        runDualRecognizers(
            image = image,
            primaryClient = primary,
            secondaryClient = secondary,
            primaryIsChinese = primaryIsZh,
            onSuccess = onSuccess,
            onFailure = onFailure
        )
    }

    private fun runDualRecognizers(
        image: InputImage,
        primaryClient: TextRecognizer,
        secondaryClient: TextRecognizer,
        primaryIsChinese: Boolean,
        onSuccess: (OcrBatchOutput) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        primaryClient.process(image)
            .addOnSuccessListener { primaryVision ->
                val primaryLines = extractOcrLines(primaryVision)
                secondaryClient.process(image)
                    .addOnSuccessListener { secondaryVision ->
                        val secondaryLines = extractOcrLines(secondaryVision)
                        val merged = mergeOcrLines(primaryLines, secondaryLines, primaryIsChinese)
                        val rawCombined = if (merged.isNotEmpty()) {
                            merged.joinToString("\n") { it.text }
                        } else {
                            primaryVision.text.ifBlank { secondaryVision.text }
                        }
                        onSuccess(OcrBatchOutput(rawCombined, merged))
                    }
                    .addOnFailureListener {
                        val fallbackLines = if (primaryLines.isNotEmpty()) {
                            primaryLines
                        } else {
                            primaryVision.text.lines().filter { it.isNotBlank() }.map { OcrLine(text = it) }
                        }
                        onSuccess(OcrBatchOutput(primaryVision.text, fallbackLines))
                    }
            }
            .addOnFailureListener { e ->
                // Fall back to secondary recognizer if primary fails
                secondaryClient.process(image)
                    .addOnSuccessListener { secVision ->
                        val secLines = extractOcrLines(secVision)
                        onSuccess(OcrBatchOutput(secVision.text, secLines))
                    }
                    .addOnFailureListener {
                        onFailure(e)
                    }
            }
    }

    /** Raw lines + Japanese literal line merge (split 「株式会社」, joint-venture names; from ocr-paddle PT44T/PT45T, eval company +6/-0). */
    fun extractOcrLines(visionText: Text): List<OcrLine> = OcrLineMerge.merge(extractRawOcrLines(visionText))

    private fun extractRawOcrLines(visionText: Text): List<OcrLine> {
        return visionText.textBlocks.flatMap { block ->
            block.lines.map { line ->
                val box = line.boundingBox
                val charBoxes = mutableListOf<CharBox>()
                for (element in line.elements) {
                    val symbols = element.symbols
                    if (symbols.isNotEmpty()) {
                        for (sym in symbols) {
                            val sBox = sym.boundingBox ?: element.boundingBox ?: box
                            val c = sym.text.firstOrNull() ?: continue
                            charBoxes.add(
                                CharBox(
                                    char = c,
                                    left = sBox?.left ?: 0,
                                    right = sBox?.right ?: 0,
                                    top = sBox?.top ?: 0,
                                    bottom = sBox?.bottom ?: 0
                                )
                            )
                        }
                    } else {
                        val elemBox = element.boundingBox ?: box
                        val elemText = element.text
                        val eWidth = ((elemBox?.right ?: 0) - (elemBox?.left ?: 0)).coerceAtLeast(0)
                        val charW = if (elemText.isNotEmpty()) eWidth / elemText.length else 0
                        var curX = elemBox?.left ?: 0
                        for (c in elemText) {
                            charBoxes.add(
                                CharBox(
                                    char = c,
                                    left = curX,
                                    right = curX + charW,
                                    top = elemBox?.top ?: 0,
                                    bottom = elemBox?.bottom ?: 0
                                )
                            )
                            curX += charW
                        }
                    }
                }
                val l = box?.left ?: 0
                val t = box?.top ?: 0
                val r = box?.right ?: 0
                val b = box?.bottom ?: (t + 20)
                OcrLine(
                    text = line.text,
                    left = l,
                    top = t,
                    right = r,
                    bottom = b,
                    charBoxes = if (charBoxes.isNotEmpty()) charBoxes else null
                )
            }
        }
    }

    /**
     * Merge primary and secondary recognizer lines:
     * 1. Use primary recognizer lines as the base.
     * 2. When a secondary line overlaps heavily with a primary line:
     *    - If primary is Chinese and secondary (Japanese) reads hiragana/katakana on that line, take secondary.
     *    - If primary line is blank or pure noise, take secondary.
     *    - Otherwise keep primary.
     * 3. Any secondary line that does not overlap any primary line is added and sorted by vertical position.
     */
    fun mergeOcrLines(
        primaryLines: List<OcrLine>,
        secondaryLines: List<OcrLine>,
        primaryIsChinese: Boolean
    ): List<OcrLine> {
        if (primaryLines.isEmpty()) return secondaryLines
        if (secondaryLines.isEmpty()) return primaryLines

        val merged = primaryLines.toMutableList()
        val matchedSecondaryIndices = mutableSetOf<Int>()

        for (i in merged.indices) {
            val pLine = merged[i]
            val matchIdx = secondaryLines.indices
                .filter { it !in matchedSecondaryIndices }
                .firstOrNull { sIdx -> isSameVisualLine(pLine, secondaryLines[sIdx]) }

            if (matchIdx != null) {
                matchedSecondaryIndices.add(matchIdx)
                val sLine = secondaryLines[matchIdx]
                val pNorm = TextNormalizer.normalize(pLine.text)
                val sNorm = TextNormalizer.normalize(sLine.text)

                val secKanaCount = sNorm.count { TextNormalizer.isHiragana(it) || TextNormalizer.isKatakana(it) }
                val secNonBlankCount = sNorm.count { !it.isWhitespace() }
                val secHasEnoughKana = secNonBlankCount > 0 &&
                    secKanaCount >= 2 &&
                    (secKanaCount.toDouble() / secNonBlankCount.toDouble()) >= 0.3
                val priHasKana = pNorm.any { TextNormalizer.isHiragana(it) || TextNormalizer.isKatakana(it) }

                val shouldUseSecondary = when {
                    pNorm.isBlank() || TextNormalizer.isNoiseLine(pNorm) -> sNorm.isNotBlank()
                    primaryIsChinese && secHasEnoughKana && !priHasKana -> true
                    else -> false
                }
                if (shouldUseSecondary) {
                    merged[i] = sLine
                }
            }
        }

        for (sIdx in secondaryLines.indices) {
            if (sIdx !in matchedSecondaryIndices) {
                val sLine = secondaryLines[sIdx]
                val sNorm = TextNormalizer.normalize(sLine.text)
                if (sNorm.isNotBlank() && !TextNormalizer.isNoiseLine(sNorm)) {
                    merged.add(sLine)
                }
            }
        }

        return merged.sortedWith(compareBy<OcrLine> { it.top }.thenBy { it.left })
    }

    private fun isSameVisualLine(a: OcrLine, b: OcrLine): Boolean {
        val aH = (a.bottom - a.top).coerceAtLeast(1)
        val bH = (b.bottom - b.top).coerceAtLeast(1)
        val overlapY = (min(a.bottom, b.bottom) - max(a.top, b.top)).coerceAtLeast(0)
        val minH = min(aH, bH).toDouble()
        if (overlapY / minH < 0.5) return false

        val aW = (a.right - a.left).coerceAtLeast(1)
        val bW = (b.right - b.left).coerceAtLeast(1)
        val overlapX = (min(a.right, b.right) - max(a.left, b.left)).coerceAtLeast(0)
        val minW = min(aW, bW).toDouble()
        return (overlapX / minW) >= 0.3
    }
}
