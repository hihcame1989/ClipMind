package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ClipMindRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else parseUserProfile(snapshot)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        defaultLanguage: AppLanguage,
        defaultDarkMode: Boolean
    ): Result<UserProfile> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = currentUser.uid
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val rawPlan = snap.data?.get("planStatus")
                val profile = parseUserProfile(snap)
                if (profile != null) {
                    if (rawPlan is Boolean) {
                        // One-time safe migration of legacy boolean planStatus to canonical String
                        try {
                            docRef.update(
                                mapOf(
                                    "planStatus" to profile.planStatus,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.UPDATE, path)
                        }
                    }
                    return Result.success(profile)
                }
            }
            val safeName = (currentUser.displayName?.trim().takeUnless { it.isNullOrBlank() }
                ?: currentUser.email?.substringBefore("@")
                ?: "Creator").take(80)
            val safeEmail = currentUser.email.orEmpty().take(120)
            val todayUtc = currentUtcDateString()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to safeEmail,
                "planStatus" to PlanStatus.FREE.name,
                "preferredLanguage" to defaultLanguage.code,
                "darkModeEnabled" to defaultDarkMode,
                "dailyProjectsUsed" to 0L,
                "lastQuotaDateUtc" to todayUtc,
                "lifetimePriceDzd" to LIFETIME_PRICE_DZD,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    email = safeEmail,
                    planStatus = PlanStatus.FREE.name,
                    preferredLanguage = defaultLanguage.code,
                    darkModeEnabled = defaultDarkMode,
                    dailyProjectsUsed = 0L,
                    lastQuotaDateUtc = todayUtc,
                    lifetimePriceDzd = LIFETIME_PRICE_DZD
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        language: AppLanguage,
        darkModeEnabled: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "preferredLanguage" to language.code,
                    "darkModeEnabled" to darkModeEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Realtime listener bounded strictly to the newest [pageSize] projects.
     * Queries [pageSize] + 1 documents so [ProjectsPageResult.hasMore] is exact
     * without scanning the entire collection.
     */
    fun observeProjectsHead(
        uid: String,
        pageSize: Long = PROJECTS_PAGE_SIZE
    ): Flow<ProjectsPageResult> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/projects"
        val safeLimit = pageSize.coerceIn(1L, 50L)
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit + 1L)
                .snapshots()
                .map { snapshot ->
                    val docs = snapshot.documents
                    val hasMore = docs.size > safeLimit
                    val pageDocs = if (hasMore) docs.take(safeLimit.toInt()) else docs
                    ProjectsPageResult(
                        projects = pageDocs.mapNotNull { parseVideoProject(it) },
                        lastSnapshot = pageDocs.lastOrNull(),
                        hasMore = hasMore
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Fetches the next older page of projects using cursor-based [startAfter]
     * so previously loaded projects are never re-read.
     */
    suspend fun fetchProjectsPageAfter(
        uid: String,
        cursor: DocumentSnapshot,
        pageSize: Long = PROJECTS_PAGE_SIZE
    ): Result<ProjectsPageResult> {
        val path = "users/$uid/projects"
        return try {
            require(uid.isNotBlank()) { "UID must not be blank" }
            val safeLimit = pageSize.coerceIn(1L, 50L)
            val snapshot = db.collection("users").document(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(cursor)
                .limit(safeLimit + 1L)
                .get()
                .await()
            val docs = snapshot.documents
            val hasMore = docs.size > safeLimit
            val pageDocs = if (hasMore) docs.take(safeLimit.toInt()) else docs
            Result.success(
                ProjectsPageResult(
                    projects = pageDocs.mapNotNull { parseVideoProject(it) },
                    lastSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /**
     * Bounded listener on project clips (at most [CLIPS_PAGE_SIZE] clips per project).
     */
    fun observeClips(
        uid: String,
        projectId: String,
        limit: Long = CLIPS_PAGE_SIZE
    ): Flow<List<GeneratedClip>> = flow {
        require(uid.isNotBlank() && projectId.isNotBlank()) { "UID and projectId must not be blank" }
        val path = "users/$uid/projects/$projectId/clips"
        emitAll(
            db.collection("users").document(uid)
                .collection("projects").document(projectId)
                .collection("clips")
                .orderBy("viralScore", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1L, 20L))
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { parseGeneratedClip(it) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Atomically checks the live daily UTC quota on `users/{uid}`, creates the project
     * and up to 10 clips, and increments the counter inside a single Firestore transaction.
     * Prevents stale in-memory state or concurrent devices from bypassing the 5/day limit.
     */
    suspend fun createProjectWithClips(
        sourceUrl: String,
        analysis: AiVideoAnalysis,
        clipCount: Int,
        targetDurationSec: Int,
        language: AppLanguage
    ): Result<String> {
        var path = "users/unauthenticated/projects"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val projectsCol = userRef.collection("projects")
            val todayUtc = currentUtcDateString()

            val cleanUrl = sourceUrl.trim().take(500)
            val safeTitle = analysis.projectTitle.trim().take(160).ifBlank { "ClipMind Project" }
            val safeSummary = analysis.summary.trim().take(1000)
            val clippedDrafts = analysis.clips.take(10)

            val createdProjectId = db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("USER_PROFILE_MISSING")
                }
                val liveDate = userSnap.getString("lastQuotaDateUtc").orEmpty()
                val liveUsed = (userSnap.get("dailyProjectsUsed") as? Number)?.toLong() ?: 0L
                val usedToday = if (liveDate == todayUtc) {
                    liveUsed.coerceIn(0L, DAILY_PROJECT_LIMIT)
                } else {
                    0L
                }
                if (usedToday >= DAILY_PROJECT_LIMIT) {
                    throw IllegalStateException("DAILY_QUOTA_EXHAUSTED")
                }

                val projectRef = projectsCol.document()
                path = projectRef.path

                transaction.set(
                    projectRef,
                    mapOf(
                        "userId" to uid,
                        "sourceUrl" to cleanUrl,
                        "sourcePlatform" to SourcePlatform.detect(cleanUrl).name,
                        "title" to safeTitle,
                        "summary" to safeSummary,
                        "clipCount" to clipCount.coerceIn(1, 10).toLong(),
                        "targetDurationSec" to targetDurationSec.coerceIn(15, 180).toLong(),
                        "status" to ProjectStatus.COMPLETED.name,
                        "language" to language.code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                clippedDrafts.forEach { draft ->
                    val clipRef = projectRef.collection("clips").document()
                    val startSec = draft.startTimeSec.coerceIn(0L, 86000L)
                    val endSec = draft.endTimeSec.coerceIn(startSec + 1L, 86400L)
                    val durSec = draft.durationSec.coerceIn(1L, 300L)
                    transaction.set(
                        clipRef,
                        mapOf(
                            "userId" to uid,
                            "projectId" to projectRef.id,
                            "title" to draft.title.trim().take(160).ifBlank { "Viral Clip" },
                            "hookText" to draft.hookText.trim().take(400),
                            "transcriptExcerpt" to draft.transcriptExcerpt.trim().take(1200),
                            "startTimeSec" to startSec,
                            "endTimeSec" to endSec,
                            "durationSec" to durSec,
                            "viralScore" to draft.viralScore.coerceIn(0L, 100L),
                            "viralReason" to draft.viralReason.trim().take(400),
                            "hashtags" to draft.hashtags.take(10),
                            "platforms" to draft.platforms.take(5),
                            "renderStatus" to ClipRenderStatus.AI_READY.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.update(
                    userRef,
                    mapOf(
                        "dailyProjectsUsed" to (usedToday + 1L).coerceAtMost(DAILY_PROJECT_LIMIT),
                        "lastQuotaDateUtc" to todayUtc,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                projectRef.id
            }.await()

            Result.success(createdProjectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a project's clips in bounded chunks of [DELETE_CLIPS_CHUNK_SIZE] documents
     * before deleting the parent project document, staying safe for Firestore batch limits.
     */
    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/unauthenticated/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID cannot be blank" }
            val projectRef = db.collection("users").document(uid).collection("projects").document(projectId)
            path = projectRef.path
            val clipsCol = projectRef.collection("clips")

            while (true) {
                val chunk = clipsCol.limit(DELETE_CLIPS_CHUNK_SIZE).get().await()
                if (chunk.isEmpty) break
                val batch = db.batch()
                chunk.documents.forEach { batch.delete(it.reference) }
                if (chunk.size() < DELETE_CLIPS_CHUNK_SIZE) {
                    batch.delete(projectRef)
                    batch.commit().await()
                    return Result.success(Unit)
                }
                batch.commit().await()
            }

            projectRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordChargilyCheckoutIntent(
        method: PaymentMethodType,
        referenceCode: String,
        checkoutUrl: String? = null,
        externalCheckoutId: String? = null
    ): Result<String> {
        var path = "users/unauthenticated/payments"
        return try {
            require(method == PaymentMethodType.EDAHABIA || method == PaymentMethodType.CIB) {
                "Chargily Pay supports EDAHABIA or CIB only."
            }
            val uid = requireUserId()
            val cleanRef = referenceCode.trim().take(40).ifBlank { generatePaymentReference("CM") }
            val paymentRef = db.collection("users").document(uid).collection("payments").document()
            path = paymentRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "provider" to PaymentProvider.CHARGILY_PAY.code,
                "paymentMethod" to method.code,
                "amountDzd" to LIFETIME_PRICE_DZD,
                "status" to "PENDING",
                "referenceCode" to cleanRef,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!checkoutUrl.isNullOrBlank()) {
                payload["checkoutUrl"] = checkoutUrl.take(600)
            }
            if (!externalCheckoutId.isNullOrBlank()) {
                payload["externalCheckoutId"] = externalCheckoutId.take(128)
            }
            paymentRef.set(payload).await()
            Result.success(paymentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitBaridiMobPayment(
        referenceCode: String,
        transactionReference: String,
        receiptNote: String
    ): Result<String> {
        var path = "users/unauthenticated/payments"
        return try {
            val uid = requireUserId()
            val cleanRef = referenceCode.trim().take(40)
            val cleanTx = transactionReference.trim().take(80)
            val cleanNote = receiptNote.trim().take(240)
            require(cleanRef.length >= 4) { "Reference code must be at least 4 characters." }
            require(cleanTx.length >= 4) { "Transaction reference must be at least 4 characters." }

            val paymentRef = db.collection("users").document(uid).collection("payments").document()
            path = paymentRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "provider" to PaymentProvider.BARIDIMOB.code,
                "paymentMethod" to PaymentMethodType.BARIDIMOB.code,
                "amountDzd" to LIFETIME_PRICE_DZD,
                "status" to "AWAITING_VERIFICATION",
                "referenceCode" to cleanRef,
                "transactionReference" to cleanTx,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNote.isNotEmpty()) {
                payload["receiptNote"] = cleanNote
            }
            paymentRef.set(payload).await()
            Result.success(paymentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Bounded listener returning only the most recent [limit] payment records.
     */
    fun observePayments(
        uid: String,
        limit: Long = PAYMENTS_PAGE_SIZE
    ): Flow<List<PaymentRecord>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid/payments"
        emitAll(
            db.collection("users").document(uid).collection("payments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit.coerceIn(1L, 30L))
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { parsePaymentRecord(it) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }
}
