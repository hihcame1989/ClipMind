package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ClipMindAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ClipMindAiRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(description = "Catchy short title summarizing the source video"),
            "summary" to Schema.string(description = "Concise 2-sentence summary of the source video content"),
            "clips" to Schema.array(
                description = "Extracted viral short-form clip highlights",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short punchy clip title"),
                        "hookText" to Schema.string(description = "Opening 3-second hook spoken to grab attention"),
                        "transcriptExcerpt" to Schema.string(description = "Suggested transcript highlight for the clip"),
                        "startTimeSec" to Schema.integer(description = "Start timestamp in seconds (>= 0)"),
                        "endTimeSec" to Schema.integer(description = "End timestamp in seconds (> startTimeSec)"),
                        "viralScore" to Schema.integer(description = "Predicted viral score between 65 and 99"),
                        "viralReason" to Schema.string(description = "One-sentence explanation of why this clip will perform well"),
                        "hashtags" to Schema.array(
                            items = Schema.string(),
                            description = "3 to 6 relevant hashtags starting with #"
                        ),
                        "platforms" to Schema.array(
                            items = Schema.string(),
                            description = "Best matching platforms among TikTok, Instagram Reels, YouTube Shorts"
                        )
                    )
                )
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "You are ClipMind AI, an expert short-form viral video strategist specializing in " +
                "converting long YouTube videos and podcasts into high-retention TikTok, Instagram Reels, " +
                "and YouTube Shorts clips. Generate realistic, actionable, non-repetitive timestamps, " +
                "punchy 3-second hooks, excerpts, hashtags, and realistic Viral Scores (65-99). " +
                "Respond strictly in the requested output language."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    private fun formatCauseChain(e: Throwable): String {
        val parts = mutableListOf<String>()
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 5) {
            parts.add("${cur.javaClass.simpleName}: ${cur.message.orEmpty()}")
            cur = cur.cause
            depth++
        }
        return parts.joinToString(" -> ")
    }

    private fun isNonTransientErrorMessage(e: Throwable): Boolean {
        val full = formatCauseChain(e).lowercase()
        return "app check" in full || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(full)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isNonTransientErrorMessage(e)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val className = e.javaClass.simpleName
        if (className == "UnknownException") {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun collectStreamOrUnary(
        model: GenerativeModel,
        prompt: String,
        allowUnaryFallback: Boolean
    ): String {
        return try {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (allowUnaryFallback && !isNonTransientErrorMessage(e) &&
                e.javaClass.simpleName == "UnknownException"
            ) {
                Log.w(
                    TAG,
                    "Streaming threw UnknownException (${formatCauseChain(e)}); retrying unary generateContent"
                )
                model.generateContent(prompt).text.orEmpty()
            } else {
                throw e
            }
        }
    }

    private suspend fun <T> runWithFallback(
        primaryBlock: suspend (GenerativeModel) -> T,
        fallbackBlock: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { primaryBlock(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(
                TAG,
                "Primary model hit recoverable error (${formatCauseChain(e)}); falling back to gemini-3.5-flash-lite",
                e
            )
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { fallbackBlock(fallbackModel) }
    }

    suspend fun analyzeVideoForClips(
        sourceUrl: String,
        topicHint: String,
        clipCount: Int,
        targetDurationSec: Int,
        language: AppLanguage,
        sourceDurationSec: Long? = null,
        sourceFileName: String? = null
    ): Result<AiVideoAnalysis> {
        val safeCount = clipCount.coerceIn(1, 10)
        val safeDuration = targetDurationSec.coerceIn(5, 180)
        val effectiveDuration = sourceDurationSec?.takeIf { it > 0L }?.let { total ->
            safeDuration.toLong().coerceAtMost(total.coerceAtLeast(1L)).toInt()
        } ?: safeDuration
        val languageName = when (language) {
            AppLanguage.AR -> "Arabic (natural modern Arabic suitable for Arab creators)"
            AppLanguage.EN -> "English"
            AppLanguage.FR -> "French"
        }

        val prompt = buildString {
            appendLine("Analyze this long-form video request and generate a structured clip extraction plan.")
            if (!sourceFileName.isNullOrBlank()) {
                appendLine("Actual local video file: $sourceFileName")
            }
            if (sourceUrl.isNotBlank()) {
                appendLine("Source reference: $sourceUrl")
                appendLine("Detected platform: ${SourcePlatform.detect(sourceUrl).label}")
            }
            if (topicHint.isNotBlank()) {
                appendLine("Creator context / title hint: $topicHint")
            }
            appendLine("Exact number of clips to generate: $safeCount")
            appendLine("Target duration per clip (seconds): approximately $effectiveDuration")
            appendLine("Output language for all titles, hooks, excerpts, summaries, and reasons: $languageName")
            if (sourceDurationSec != null && sourceDurationSec > 0L) {
                appendLine("CRITICAL: The REAL video total duration is EXACTLY $sourceDurationSec seconds. Every clip MUST satisfy 0 <= startTimeSec < endTimeSec <= $sourceDurationSec. Spread clips evenly across the real video timeline without exceeding $sourceDurationSec.")
            } else {
                appendLine("Ensure startTimeSec values are ascending across a realistic 15-45 minute video, and (endTimeSec - startTimeSec) stays close to $effectiveDuration seconds.")
            }
            appendLine("Keep projectTitle <= 120 chars, clip title <= 120 chars, hookText <= 280 chars, transcriptExcerpt <= 600 chars, viralReason <= 260 chars.")
        }

        return try {
            val rawJson = runWithFallback(
                primaryBlock = { model ->
                    collectStreamOrUnary(model, prompt, allowUnaryFallback = false)
                },
                fallbackBlock = { model ->
                    collectStreamOrUnary(model, prompt, allowUnaryFallback = true)
                }
            )

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI model returned an empty response."))
            }

            val parsed = parseAnalysisJson(
                rawJson = rawJson,
                targetDurationSec = effectiveDuration,
                maxDurationSec = sourceDurationSec?.takeIf { it > 0L }
            )
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI clip analysis timed out after failover", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val chain = formatCauseChain(e)
            Log.e(TAG, "AI clip analysis failed: $chain", e)
            val rootDetail = generateSequence<Throwable>(e) { it.cause }
                .lastOrNull { !it.message.isNullOrBlank() }
                ?.message
                ?: e.localizedMessage
                ?: "AI analysis failed."
            Result.failure(IllegalStateException(rootDetail, e))
        }
    }

    private fun parseAnalysisJson(
        rawJson: String,
        targetDurationSec: Int,
        maxDurationSec: Long? = null
    ): AiVideoAnalysis {
        val root = JSONObject(rawJson)
        val projectTitle = root.optString("projectTitle").take(150).ifBlank { "ClipMind Video Project" }
        val summary = root.optString("summary").take(950)
        val clipsArray = root.optJSONArray("clips") ?: org.json.JSONArray()

        val totalClips = clipsArray.length().coerceAtLeast(1)
        val clips = mutableListOf<AiClipDraft>()
        for (i in 0 until clipsArray.length()) {
            val obj = clipsArray.optJSONObject(i) ?: continue
            val rawStart: Long
            val rawEnd: Long
            if (maxDurationSec != null && maxDurationSec >= 2L) {
                val safeClipLen = targetDurationSec.toLong().coerceIn(2L, maxDurationSec)
                val maxStart = (maxDurationSec - safeClipLen).coerceAtLeast(0L)
                val suggestedStart = obj.optLong("startTimeSec", (i * maxStart) / totalClips.coerceAtLeast(1))
                val suggestedEnd = obj.optLong("endTimeSec", suggestedStart + safeClipLen)
                if (suggestedStart in 0L..maxStart && suggestedEnd > suggestedStart && suggestedEnd <= maxDurationSec) {
                    rawStart = suggestedStart
                    rawEnd = suggestedEnd
                } else {
                    // Distribute cleanly inside the real picked video's actual timeline
                    rawStart = if (totalClips == 1 || maxStart == 0L) 0L
                    else ((i.toLong() * maxStart) / (totalClips - 1).coerceAtLeast(1)).coerceIn(0L, maxStart)
                    rawEnd = (rawStart + safeClipLen).coerceIn(rawStart + 1L, maxDurationSec)
                }
            } else {
                rawStart = obj.optLong("startTimeSec", (i * 180L) + 45L).coerceIn(0L, 86000L)
                rawEnd = obj.optLong("endTimeSec", rawStart + targetDurationSec).coerceIn(rawStart + 5L, 86400L)
            }
            val duration = (rawEnd - rawStart).coerceIn(1L, 300L)
            val viralScore = obj.optLong("viralScore", 84L).coerceIn(0L, 100L)

            val tagsArr = obj.optJSONArray("hashtags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (t in 0 until minOf(tagsArr.length(), 10)) {
                        val tag = tagsArr.optString(t).trim()
                        if (tag.isNotEmpty()) {
                            add(if (tag.startsWith("#")) tag else "#$tag")
                        }
                    }
                }
            }.ifEmpty { listOf("#ClipMind", "#Shorts", "#Reels") }

            val platArr = obj.optJSONArray("platforms")
            val platforms = buildList {
                if (platArr != null) {
                    for (p in 0 until minOf(platArr.length(), 5)) {
                        val pStr = platArr.optString(p).trim()
                        if (pStr.isNotEmpty()) add(pStr)
                    }
                }
            }.ifEmpty { listOf("TikTok", "Instagram Reels", "YouTube Shorts") }

            clips.add(
                AiClipDraft(
                    title = obj.optString("title").take(150).ifBlank { "Clip #${i + 1}" },
                    hookText = obj.optString("hookText").take(380),
                    transcriptExcerpt = obj.optString("transcriptExcerpt").take(1100),
                    startTimeSec = rawStart,
                    endTimeSec = rawStart + duration,
                    durationSec = duration,
                    viralScore = viralScore,
                    viralReason = obj.optString("viralReason").take(380),
                    hashtags = tags,
                    platforms = platforms
                )
            )
        }

        if (clips.isEmpty()) {
            throw IllegalStateException("AI response did not include any extracted clips.")
        }

        return AiVideoAnalysis(
            projectTitle = projectTitle,
            summary = summary,
            clips = clips
        )
    }
}
