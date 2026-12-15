package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.MachineMetrics
import com.example.domain.PachinkoCalculator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class PachiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || !isValidDocumentId(uid)) {
            throw IllegalStateException("Googleアカウントでログインしてください。")
        }
        return uid
    }

    private fun requireValidId(id: String, label: String): String {
        require(isValidDocumentId(id)) { "${label}が不正です。" }
        return id
    }

    fun observeMachines(userId: String): Flow<List<Machine>> = flow {
        val safeUserId = requireValidId(userId, "ユーザーID")
        val signedInUid = requireUserId()
        check(signedInUid == safeUserId) { "アカウントセッションが一致しません。" }
        val path = "users/$safeUserId/machines"
        emitAll(
            db.collection("users")
                .document(safeUserId)
                .collection("machines")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Machine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == safeUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<PlaySession>> = flow {
        val safeUserId = requireValidId(userId, "ユーザーID")
        val signedInUid = requireUserId()
        check(signedInUid == safeUserId) { "アカウントセッションが一致しません。" }
        val path = "users/$safeUserId/sessions"
        emitAll(
            db.collection("users")
                .document(safeUserId)
                .collection("sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PlaySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == safeUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMachine(
        name: String,
        border: Double,
        exchangeRate: Double,
        hasYuTime: Boolean,
        yuTimeCeiling: Int,
        memo: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/machines"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "機種名を入力してください。" }
            require(border.isFinite()) { "ボーダーラインの数値が不正です。" }
            require(exchangeRate.isFinite()) { "交換率の数値が不正です。" }
            val safeBorder = border.coerceIn(1.0, 100.0)
            val safeRate = exchangeRate.coerceIn(10.0, 100.0)
            val safeCeiling = if (hasYuTime) yuTimeCeiling.coerceIn(1, 3000) else 0
            val cleanMemo = memo.trim().take(200)

            val docRef = db.collection("users").document(uid).collection("machines").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "border" to safeBorder,
                "exchangeRate" to safeRate,
                "hasYuTime" to hasYuTime,
                "yuTimeCeiling" to safeCeiling,
                "startSpins" to 0,
                "currentSpins" to 0,
                "accumulatedNormalSpins" to 0,
                "hitSpins" to emptyList<Int>(),
                "hitLog" to "",
                "investedYen" to 0,
                "investedBalls" to 0,
                "outputBalls" to 0,
                "yuTimeRemaining" to safeCeiling,
                "memo" to cleanMemo,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Populates Firestore with real pachinko machines released over the past 12 months
     * without overwriting any existing user machines or counters.
     */
    suspend fun seedRecentYearMachinesIfMissing(use28Exchange: Boolean = false): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/machines"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("machines")
            docPath = colRef.path

            val existingSnap = colRef.get().await()
            val existingIds = existingSnap.documents.map { it.id }.toSet()
            val existingNames = existingSnap.documents.mapNotNull { it.getString("name") }.toSet()

            val toCreate = PresetMachinesCatalog.recentYearMachines.filter { preset ->
                preset.idKey !in existingIds && preset.name !in existingNames
            }
            if (toCreate.isEmpty()) {
                return Result.success(0)
            }

            val batch = db.batch()
            val rate = if (use28Exchange) 28.0 else 25.0
            for (preset in toCreate) {
                val docRef = colRef.document(preset.idKey)
                val border28Exact = ((preset.equalBorder * (28.0 / 25.0)) * 10.0).roundToInt() / 10.0
                val border = (if (use28Exchange) border28Exact else preset.equalBorder).coerceIn(1.0, 100.0)
                val ceiling = if (preset.hasYuTime) preset.yuTimeCeiling.coerceIn(1, 3000) else 0
                val payload = mapOf(
                    "userId" to uid,
                    "name" to preset.name.trim().take(60),
                    "border" to border,
                    "exchangeRate" to rate,
                    "hasYuTime" to preset.hasYuTime,
                    "yuTimeCeiling" to ceiling,
                    "startSpins" to 0,
                    "currentSpins" to 0,
                    "accumulatedNormalSpins" to 0,
                    "hitSpins" to emptyList<Int>(),
                    "hitLog" to "",
                    "investedYen" to 0,
                    "investedBalls" to 0,
                    "outputBalls" to 0,
                    "yuTimeRemaining" to ceiling,
                    "memo" to preset.specSummary.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(toCreate.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMachineSettings(
        machineId: String,
        name: String,
        border: Double,
        exchangeRate: Double,
        hasYuTime: Boolean,
        yuTimeCeiling: Int,
        currentYuTimeRemaining: Int,
        memo: String,
        previouslyHadYuTime: Boolean = hasYuTime
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/machines/$machineId"
        return try {
            val uid = requireUserId()
            val safeMachineId = requireValidId(machineId, "機種ID")
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "機種名を入力してください。" }
            require(border.isFinite()) { "ボーダーラインの数値が不正です。" }
            require(exchangeRate.isFinite()) { "交換率の数値が不正です。" }
            val safeBorder = border.coerceIn(1.0, 100.0)
            val safeRate = exchangeRate.coerceIn(10.0, 100.0)
            val safeCeiling = if (hasYuTime) yuTimeCeiling.coerceIn(1, 3000) else 0
            val safeRemaining = if (hasYuTime) {
                if (!previouslyHadYuTime) {
                    safeCeiling
                } else {
                    currentYuTimeRemaining.coerceIn(0, safeCeiling)
                }
            } else {
                0
            }
            val cleanMemo = memo.trim().take(200)

            val docRef = db.collection("users").document(uid).collection("machines").document(safeMachineId)
            docPath = docRef.path

            // Action 1 allowlist: specs only (preserves immutable userId & createdAt)
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "border" to safeBorder,
                    "exchangeRate" to safeRate,
                    "hasYuTime" to hasYuTime,
                    "yuTimeCeiling" to safeCeiling,
                    "yuTimeRemaining" to safeRemaining,
                    "memo" to cleanMemo,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMachineCounter(
        machineId: String,
        startSpins: Int,
        currentSpins: Int,
        investedYen: Int,
        investedBalls: Int,
        outputBalls: Int,
        yuTimeRemaining: Int,
        memo: String,
        accumulatedNormalSpins: Int = 0,
        hitSpins: List<Int> = emptyList(),
        hitLog: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/machines/$machineId"
        return try {
            val uid = requireUserId()
            val safeMachineId = requireValidId(machineId, "機種ID")

            val docRef = db.collection("users").document(uid).collection("machines").document(safeMachineId)
            docPath = docRef.path

            val safeHitSpins = hitSpins.takeLast(20).map { it.coerceIn(0, 100_000) }
            val safeHitLog = encodeHitLog(parseHitLog(hitLog))

            // Action 2 allowlist: counter telemetry & jackpot spins
            docRef.update(
                mapOf(
                    "startSpins" to startSpins.coerceIn(0, 100_000),
                    "currentSpins" to currentSpins.coerceIn(0, 100_000),
                    "accumulatedNormalSpins" to accumulatedNormalSpins.coerceIn(0, 100_000),
                    "hitSpins" to safeHitSpins,
                    "hitLog" to safeHitLog,
                    "investedYen" to investedYen.coerceIn(0, 10_000_000),
                    "investedBalls" to investedBalls.coerceIn(0, 1_000_000),
                    "outputBalls" to outputBalls.coerceIn(0, 1_000_000),
                    "yuTimeRemaining" to yuTimeRemaining.coerceIn(0, 3_000),
                    "memo" to memo.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMachine(machineId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/machines/$machineId"
        return try {
            val uid = requireUserId()
            val safeMachineId = requireValidId(machineId, "機種ID")
            val docRef = db.collection("users").document(uid).collection("machines").document(safeMachineId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSession(
        machine: Machine,
        metrics: MachineMetrics,
        memo: String,
        resetCounterAfterSave: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val safeMachineId = requireValidId(machine.id, "機種ID")
            val cleanName = machine.name.trim().take(60)
            require(cleanName.isNotEmpty()) { "機種名が不正です。" }

            val sessionRef = db.collection("users").document(uid).collection("sessions").document()
            docPath = sessionRef.path

            val safeRawRate = if (metrics.rotationRate.isFinite()) metrics.rotationRate else 0.0
            val safeRawBorder = if (metrics.effectiveBorder.isFinite()) metrics.effectiveBorder else 18.0
            val safeRawExchange = if (machine.exchangeRate.isFinite()) machine.exchangeRate else 28.0

            val roundedRate = ((safeRawRate * 100.0).roundToInt() / 100.0).coerceIn(0.0, 200.0)
            val roundedBorder = ((safeRawBorder * 100.0).roundToInt() / 100.0).coerceIn(1.0, 100.0)
            val safeRate = safeRawExchange.coerceIn(10.0, 100.0)
            val cleanMemo = memo.trim().take(200)

            val sessionPayload = mapOf(
                "userId" to uid,
                "machineId" to safeMachineId,
                "machineName" to cleanName,
                "normalSpins" to metrics.normalSpins.coerceIn(0, 100_000),
                "investedYen" to machine.investedYen.coerceIn(0, 10_000_000),
                "investedBalls" to machine.investedBalls.coerceIn(0, 1_000_000),
                "outputBalls" to machine.outputBalls.coerceIn(0, 1_000_000),
                "rotationRate" to roundedRate,
                "border" to roundedBorder,
                "exchangeRate" to safeRate,
                "expectedValueYen" to metrics.expectedWorkValueYen.coerceIn(-10_000_000, 10_000_000),
                "actualProfitYen" to metrics.actualProfitYen.coerceIn(-10_000_000, 10_000_000),
                "hasYuTime" to machine.hasYuTime,
                "yuTimeRemainingAtStart" to PachinkoCalculator.calculateYuTimeRemainingAtStart(machine).coerceIn(0, 3_000),
                "hitCount" to machine.hitSpins.size.coerceIn(0, 100),
                "memo" to cleanMemo,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (resetCounterAfterSave) {
                val machineRef = db.collection("users").document(uid).collection("machines").document(safeMachineId)
                val batch = db.batch()
                batch.set(sessionRef, sessionPayload)
                batch.update(
                    machineRef,
                    mapOf(
                        "startSpins" to 0,
                        "currentSpins" to 0,
                        "accumulatedNormalSpins" to 0,
                        "hitSpins" to emptyList<Int>(),
                        "hitLog" to "",
                        "investedYen" to 0,
                        "investedBalls" to 0,
                        "outputBalls" to 0,
                        "yuTimeRemaining" to if (machine.hasYuTime) machine.yuTimeCeiling.coerceIn(0, 3_000) else 0,
                        "memo" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                sessionRef.set(sessionPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSessionMemo(sessionId: String, memo: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val safeSessionId = requireValidId(sessionId, "履歴ID")
            val docRef = db.collection("users").document(uid).collection("sessions").document(safeSessionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "memo" to memo.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val safeSessionId = requireValidId(sessionId, "履歴ID")
            val docRef = db.collection("users").document(uid).collection("sessions").document(safeSessionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

        fun isValidDocumentId(id: String): Boolean = VALID_ID_REGEX.matches(id)
    }
}
