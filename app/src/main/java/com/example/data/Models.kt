package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val nativeLabel: String, val flag: String) {
    AR("ar", "العربية", "🇩🇿"),
    EN("en", "English", "🇬🇧"),
    FR("fr", "Français", "🇫🇷");

    val isRtl: Boolean get() = this == AR

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AR
    }
}

enum class AppDestination {
    LANDING,
    DEMO,
    WORKSPACE,
    PROJECTS,
    SETTINGS,
    PRICING,
    AUTH
}

enum class SourcePlatform(val label: String) {
    YOUTUBE("YouTube"),
    PODCAST("Podcast"),
    TIKTOK("TikTok"),
    OTHER("Video");

    companion object {
        fun detect(url: String): SourcePlatform {
            val lower = url.lowercase()
            return when {
                "youtube.com" in lower || "youtu.be" in lower -> YOUTUBE
                "tiktok.com" in lower -> TIKTOK
                "spotify.com" in lower || "podcast" in lower || "apple.com" in lower -> PODCAST
                else -> OTHER
            }
        }

        fun fromRaw(raw: String?): SourcePlatform =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PlanStatus {
    FREE,
    LIFETIME;

    companion object {
        fun fromRaw(raw: String?): PlanStatus =
            entries.firstOrNull { it.name == raw } ?: FREE
    }
}

enum class ProjectStatus {
    ANALYZING,
    PROCESSING_API,
    COMPLETED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: ANALYZING
    }
}

enum class ClipRenderStatus {
    AI_READY,
    RENDERING,
    MP4_READY;

    companion object {
        fun fromRaw(raw: String?): ClipRenderStatus =
            entries.firstOrNull { it.name == raw } ?: AI_READY
    }
}

enum class PaymentProvider(val code: String) {
    CHARGILY_PAY("CHARGILY_PAY"),
    BARIDIMOB("BARIDIMOB");

    companion object {
        fun fromRaw(raw: String?): PaymentProvider =
            entries.firstOrNull { it.code == raw } ?: CHARGILY_PAY
    }
}

enum class PaymentMethodType(val code: String, val provider: PaymentProvider) {
    EDAHABIA("EDAHABIA", PaymentProvider.CHARGILY_PAY),
    CIB("CIB", PaymentProvider.CHARGILY_PAY),
    BARIDIMOB("BARIDIMOB", PaymentProvider.BARIDIMOB)
}

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val planStatus: String = PlanStatus.FREE.name,
    val preferredLanguage: String = AppLanguage.AR.code,
    val darkModeEnabled: Boolean = true,
    val dailyProjectsUsed: Long = 0L,
    val lastQuotaDateUtc: String = "",
    val lifetimePriceDzd: Long = 1500L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPlan: PlanStatus get() = PlanStatus.fromRaw(planStatus)
    val parsedLanguage: AppLanguage get() = AppLanguage.fromCode(preferredLanguage)
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceUrl: String = "",
    val sourcePlatform: String = SourcePlatform.YOUTUBE.name,
    val title: String = "",
    val summary: String = "",
    val clipCount: Long = 3L,
    val targetDurationSec: Long = 45L,
    val status: String = ProjectStatus.ANALYZING.name,
    val externalJobId: String = "",
    val language: String = AppLanguage.AR.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPlatform: SourcePlatform get() = SourcePlatform.fromRaw(sourcePlatform)
    val parsedStatus: ProjectStatus get() = ProjectStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class GeneratedClip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val hookText: String = "",
    val transcriptExcerpt: String = "",
    val startTimeSec: Long = 0L,
    val endTimeSec: Long = 45L,
    val durationSec: Long = 45L,
    val viralScore: Long = 80L,
    val viralReason: String = "",
    val hashtags: List<String> = emptyList(),
    val platforms: List<String> = listOf("TikTok", "Instagram Reels", "YouTube Shorts"),
    val videoDownloadUrl: String = "",
    val renderStatus: String = ClipRenderStatus.AI_READY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRenderStatus: ClipRenderStatus get() = ClipRenderStatus.fromRaw(renderStatus)

    fun formattedTimeRange(): String = "${formatSeconds(startTimeSec)} – ${formatSeconds(endTimeSec)}"
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provider: String = PaymentProvider.CHARGILY_PAY.code,
    val paymentMethod: String = PaymentMethodType.EDAHABIA.code,
    val amountDzd: Long = 1500L,
    val status: String = "PENDING",
    val referenceCode: String = "",
    val transactionReference: String = "",
    val receiptNote: String = "",
    val checkoutUrl: String = "",
    val externalCheckoutId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedProvider: PaymentProvider get() = PaymentProvider.fromRaw(provider)
}

data class AiClipDraft(
    val title: String,
    val hookText: String,
    val transcriptExcerpt: String,
    val startTimeSec: Long,
    val endTimeSec: Long,
    val durationSec: Long,
    val viralScore: Long,
    val viralReason: String,
    val hashtags: List<String>,
    val platforms: List<String>
)

data class AiVideoAnalysis(
    val projectTitle: String,
    val summary: String,
    val clips: List<AiClipDraft>
)

fun formatSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
}
