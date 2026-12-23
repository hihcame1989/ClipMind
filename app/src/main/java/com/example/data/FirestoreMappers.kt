package com.example.data

import com.google.firebase.firestore.DocumentSnapshot
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val DAILY_PROJECT_LIMIT = 5L
const val LIFETIME_PRICE_DZD = 1500L

const val PROJECTS_PAGE_SIZE = 15L
const val CLIPS_PAGE_SIZE = 10L
const val PAYMENTS_PAGE_SIZE = 10L
const val DELETE_CLIPS_CHUNK_SIZE = 50L

private const val REF_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val secureRandom = SecureRandom()

fun generatePaymentReference(prefix: String = "CM"): String {
    val suffix = buildString(6) {
        repeat(6) {
            append(REF_ALPHABET[secureRandom.nextInt(REF_ALPHABET.length)])
        }
    }
    return "$prefix-$suffix"
}

fun currentUtcDateString(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date())
}

fun effectiveQuotaUsed(profile: UserProfile?): Long {
    if (profile == null) return 0L
    val todayUtc = currentUtcDateString()
    return if (profile.lastQuotaDateUtc == todayUtc) profile.dailyProjectsUsed else 0L
}

data class ProjectsPageResult(
    val projects: List<VideoProject>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

internal fun parsePlanStatus(raw: Any?): String = when (raw) {
    is String -> PlanStatus.fromRaw(raw.uppercase(Locale.US)).name
    is Boolean -> if (raw) PlanStatus.LIFETIME.name else PlanStatus.FREE.name
    else -> PlanStatus.FREE.name
}

internal fun parseUserProfile(snapshot: DocumentSnapshot): UserProfile? {
    val data = snapshot.data ?: return null
    val uid = (data["userId"] as? String).takeUnless { it.isNullOrBlank() } ?: snapshot.id
    val rawLang = data["preferredLanguage"] as? String
    val rawDark = data["darkModeEnabled"] as? Boolean ?: true
    val rawUsed = (data["dailyProjectsUsed"] as? Number)?.toLong() ?: 0L
    val rawPrice = (data["lifetimePriceDzd"] as? Number)?.toLong() ?: LIFETIME_PRICE_DZD
    val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    return UserProfile(
        id = snapshot.id,
        userId = uid,
        displayName = (data["displayName"] as? String).orEmpty().ifBlank { "Creator" },
        email = (data["email"] as? String).orEmpty(),
        planStatus = parsePlanStatus(data["planStatus"]),
        preferredLanguage = AppLanguage.fromCode(rawLang).code,
        darkModeEnabled = rawDark,
        dailyProjectsUsed = rawUsed.coerceIn(0L, DAILY_PROJECT_LIMIT),
        lastQuotaDateUtc = (data["lastQuotaDateUtc"] as? String).orEmpty(),
        lifetimePriceDzd = rawPrice,
        createdAt = snapshot.getTimestamp("createdAt", est),
        updatedAt = snapshot.getTimestamp("updatedAt", est)
    )
}

internal fun parseVideoProject(snapshot: DocumentSnapshot): VideoProject? {
    val data = snapshot.data ?: return null
    val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    return VideoProject(
        id = snapshot.id,
        userId = (data["userId"] as? String).orEmpty(),
        sourceUrl = (data["sourceUrl"] as? String).orEmpty(),
        sourcePlatform = SourcePlatform.fromRaw(data["sourcePlatform"] as? String).name,
        title = (data["title"] as? String).orEmpty().ifBlank { "ClipMind Project" },
        summary = (data["summary"] as? String).orEmpty(),
        clipCount = ((data["clipCount"] as? Number)?.toLong() ?: 3L).coerceIn(1L, 10L),
        targetDurationSec = ((data["targetDurationSec"] as? Number)?.toLong() ?: 45L).coerceIn(15L, 180L),
        status = ProjectStatus.fromRaw(data["status"] as? String).name,
        externalJobId = (data["externalJobId"] as? String).orEmpty(),
        language = AppLanguage.fromCode(data["language"] as? String).code,
        createdAt = snapshot.getTimestamp("createdAt", est),
        updatedAt = snapshot.getTimestamp("updatedAt", est)
    )
}

internal fun parseGeneratedClip(snapshot: DocumentSnapshot): GeneratedClip? {
    val data = snapshot.data ?: return null
    val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    val startSec = ((data["startTimeSec"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
    val endSec = ((data["endTimeSec"] as? Number)?.toLong() ?: (startSec + 45L)).coerceAtLeast(startSec + 1L)
    val rawTags = (data["hashtags"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    val rawPlatforms = (data["platforms"] as? List<*>)?.mapNotNull { it as? String }
        ?: listOf("TikTok", "Instagram Reels", "YouTube Shorts")
    return GeneratedClip(
        id = snapshot.id,
        userId = (data["userId"] as? String).orEmpty(),
        projectId = (data["projectId"] as? String).orEmpty(),
        title = (data["title"] as? String).orEmpty().ifBlank { "Viral Clip" },
        hookText = (data["hookText"] as? String).orEmpty(),
        transcriptExcerpt = (data["transcriptExcerpt"] as? String).orEmpty(),
        startTimeSec = startSec,
        endTimeSec = endSec,
        durationSec = ((data["durationSec"] as? Number)?.toLong() ?: (endSec - startSec)).coerceAtLeast(1L),
        viralScore = ((data["viralScore"] as? Number)?.toLong() ?: 80L).coerceIn(0L, 100L),
        viralReason = (data["viralReason"] as? String).orEmpty(),
        hashtags = rawTags,
        platforms = rawPlatforms,
        videoDownloadUrl = (data["videoDownloadUrl"] as? String).orEmpty(),
        renderStatus = ClipRenderStatus.fromRaw(data["renderStatus"] as? String).name,
        createdAt = snapshot.getTimestamp("createdAt", est),
        updatedAt = snapshot.getTimestamp("updatedAt", est)
    )
}

internal fun parsePaymentRecord(snapshot: DocumentSnapshot): PaymentRecord? {
    val data = snapshot.data ?: return null
    val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    return PaymentRecord(
        id = snapshot.id,
        userId = (data["userId"] as? String).orEmpty(),
        provider = (data["provider"] as? String).orEmpty().ifBlank { PaymentProvider.CHARGILY_PAY.code },
        paymentMethod = (data["paymentMethod"] as? String).orEmpty().ifBlank { PaymentMethodType.EDAHABIA.code },
        amountDzd = (data["amountDzd"] as? Number)?.toLong() ?: LIFETIME_PRICE_DZD,
        status = (data["status"] as? String).orEmpty().ifBlank { "PENDING" },
        referenceCode = (data["referenceCode"] as? String).orEmpty(),
        transactionReference = (data["transactionReference"] as? String).orEmpty(),
        receiptNote = (data["receiptNote"] as? String).orEmpty(),
        checkoutUrl = (data["checkoutUrl"] as? String).orEmpty(),
        externalCheckoutId = (data["externalCheckoutId"] as? String).orEmpty(),
        createdAt = snapshot.getTimestamp("createdAt", est),
        updatedAt = snapshot.getTimestamp("updatedAt", est)
    )
}
