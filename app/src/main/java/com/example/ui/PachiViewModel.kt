package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HitRecord
import com.example.data.Machine
import com.example.data.PachiRepository
import com.example.data.PlaySession
import com.example.data.UiState
import com.example.data.catalog.CatalogMachineEntity
import com.example.data.catalog.CatalogRepository
import com.example.data.encodeHitLog
import com.example.data.parseHitLog
import com.example.domain.PachinkoCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

class PachiViewModel(
    private val repository: PachiRepository,
    private val catalogRepository: CatalogRepository,
    private val currentUserId: String
) : ViewModel() {

    init {
        viewModelScope.launch {
            try {
                catalogRepository.ensureSeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to seed catalog database", e)
            }
        }
    }

    val catalogMachines: StateFlow<List<CatalogMachineEntity>> =
        catalogRepository.observeCatalogMachines()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    private val _pendingCounterOverrides = MutableStateFlow<Map<String, Machine>>(emptyMap())
    private val counterJobs = mutableMapOf<String, Job>()
    private val counterMutationSeq = mutableMapOf<String, Long>()

    private val remoteMachinesState: StateFlow<UiState<List<Machine>>> =
        repository.observeMachines(currentUserId)
            .map<List<Machine>, UiState<List<Machine>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing machines", rootError)
                emit(UiState.Error(friendlyErrorMessage(rootError, "機種データの読み込みに失敗しました")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val machinesState: StateFlow<UiState<List<Machine>>> =
        combine(remoteMachinesState, _pendingCounterOverrides) { state, overrides ->
            if (state is UiState.Success && overrides.isNotEmpty()) {
                UiState.Success(
                    state.data.map { machine ->
                        val override = overrides[machine.id]
                        if (override != null) {
                            machine.copy(
                                startSpins = override.startSpins,
                                currentSpins = override.currentSpins,
                                accumulatedNormalSpins = override.accumulatedNormalSpins,
                                hitSpins = override.hitSpins,
                                hitLog = override.hitLog,
                                investedYen = override.investedYen,
                                investedBalls = override.investedBalls,
                                outputBalls = override.outputBalls,
                                yuTimeRemaining = override.yuTimeRemaining,
                                memo = override.memo
                            )
                        } else {
                            machine
                        }
                    }
                )
            } else {
                state
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val sessionsState: StateFlow<UiState<List<PlaySession>>> = repository.observeSessions(currentUserId)
        .map<List<PlaySession>, UiState<List<PlaySession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing sessions", rootError)
            emit(UiState.Error(friendlyErrorMessage(rootError, "稼働履歴の読み込みに失敗しました")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedMachineId = MutableStateFlow<String?>(null)
    val selectedMachineId: StateFlow<String?> = _selectedMachineId.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var activeSaveOps = 0
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private fun beginSaving() {
        activeSaveOps += 1
        _isSaving.value = true
    }

    private fun endSaving() {
        activeSaveOps = (activeSaveOps - 1).coerceAtLeast(0)
        _isSaving.value = activeSaveOps > 0
    }

    fun selectMachine(machineId: String) {
        _selectedMachineId.value = machineId
    }

    fun importFromCatalog(
        item: CatalogMachineEntity,
        exchangeRate: Double,
        selectAfterImport: Boolean,
        onReady: () -> Unit = {}
    ) {
        val adjustedBorder = item.borderForExchangeRate(exchangeRate)
        val currentList = (machinesState.value as? UiState.Success)?.data.orEmpty()
        val existing = currentList.firstOrNull { it.name == item.name }
        if (existing != null) {
            val needsRateSync = abs(existing.exchangeRate - exchangeRate) > 0.05 ||
                abs(existing.border - adjustedBorder) > 0.05
            if (!needsRateSync) {
                if (selectAfterImport) {
                    _selectedMachineId.value = existing.id
                    _snackbarMessages.tryEmit("「${existing.name}」を選択しました")
                    onReady()
                } else {
                    _snackbarMessages.tryEmit("「${existing.name}」はすでにマイ機種に登録済みです")
                }
                return
            }

            viewModelScope.launch {
                beginSaving()
                val result = try {
                    repository.updateMachineSettings(
                        machineId = existing.id,
                        name = existing.name,
                        border = adjustedBorder,
                        exchangeRate = exchangeRate,
                        hasYuTime = existing.hasYuTime,
                        yuTimeCeiling = existing.yuTimeCeiling,
                        currentYuTimeRemaining = existing.yuTimeRemaining,
                        memo = existing.memo,
                        previouslyHadYuTime = existing.hasYuTime
                    )
                } finally {
                    endSaving()
                }
                result.onSuccess {
                    val rateLabel = String.format(Locale.US, "%.1f玉 / B%.1f", exchangeRate, adjustedBorder)
                    if (selectAfterImport) {
                        _selectedMachineId.value = existing.id
                        _snackbarMessages.tryEmit("「${existing.name}」を $rateLabel に更新して選択しました")
                        onReady()
                    } else {
                        _snackbarMessages.tryEmit("「${existing.name}」の交換率を $rateLabel に更新しました")
                    }
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(friendlyErrorMessage(err, "機種の交換率更新に失敗しました"))
                }
            }
            return
        }

        viewModelScope.launch {
            beginSaving()
            val result = try {
                repository.addMachine(
                    name = item.name,
                    border = adjustedBorder,
                    exchangeRate = exchangeRate,
                    hasYuTime = item.hasYuTime,
                    yuTimeCeiling = item.yuTimeCeiling,
                    memo = "${item.releaseYear}年 ${item.probabilityLabel}"
                )
            } finally {
                endSaving()
            }
            result.onSuccess { newId ->
                if (selectAfterImport) {
                    _selectedMachineId.value = newId
                    _snackbarMessages.tryEmit("「${item.name}」で計測準備完了！")
                    onReady()
                } else {
                    _snackbarMessages.tryEmit("「${item.name}」をマイ機種に追加しました")
                }
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "機種の追加に失敗しました"))
            }
        }
    }

    fun addMachine(
        name: String,
        border: Double,
        exchangeRate: Double,
        hasYuTime: Boolean,
        yuTimeCeiling: Int
    ) {
        viewModelScope.launch {
            beginSaving()
            val result = try {
                repository.addMachine(
                    name = name,
                    border = border,
                    exchangeRate = exchangeRate,
                    hasYuTime = hasYuTime,
                    yuTimeCeiling = yuTimeCeiling
                )
            } finally {
                endSaving()
            }
            result.onSuccess { newId ->
                _selectedMachineId.value = newId
                _snackbarMessages.tryEmit("「$name」を登録しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "機種の登録に失敗しました"))
            }
        }
    }

    fun updateMachineSettings(
        machine: Machine,
        name: String,
        border: Double,
        exchangeRate: Double,
        hasYuTime: Boolean,
        yuTimeCeiling: Int
    ) {
        viewModelScope.launch {
            beginSaving()
            val result = try {
                repository.updateMachineSettings(
                    machineId = machine.id,
                    name = name,
                    border = border,
                    exchangeRate = exchangeRate,
                    hasYuTime = hasYuTime,
                    yuTimeCeiling = yuTimeCeiling,
                    currentYuTimeRemaining = machine.yuTimeRemaining,
                    memo = machine.memo,
                    previouslyHadYuTime = machine.hasYuTime
                )
            } finally {
                endSaving()
            }
            result.onSuccess {
                _snackbarMessages.tryEmit("「$name」の設定を更新しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "機種設定の更新に失敗しました"))
            }
        }
    }

    fun deleteMachine(machine: Machine) {
        viewModelScope.launch {
            val result = repository.deleteMachine(machine.id)
            result.onSuccess {
                if (_selectedMachineId.value == machine.id) {
                    _selectedMachineId.value = null
                }
                _snackbarMessages.tryEmit("「${machine.name}」を削除しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "機種の削除に失敗しました"))
            }
        }
    }

    fun setSpinCounts(machine: Machine, startSpins: Int, endSpins: Int) {
        val safeStart = startSpins.coerceIn(0, 100_000)
        val safeEnd = endSpins.coerceIn(0, 100_000)
        val nextRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            (machine.yuTimeCeiling - safeEnd).coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }
        updateCounter(
            machine = machine,
            startSpins = safeStart,
            currentSpins = safeEnd,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = nextRemaining,
            memo = machine.memo
        )
    }

    fun recordJackpot(
        machine: Machine,
        hitSpinCount: Int,
        postHitStartSpins: Int,
        bonusBalls: Int
    ) {
        val safeStart = machine.startSpins.coerceIn(0, 100_000)
        val safeHitSpin = hitSpinCount.coerceIn(0, 100_000)
        val safePostStart = postHitStartSpins.coerceIn(0, 100_000)
        val safeBonusBalls = bonusBalls.coerceIn(0, 1_000_000)
        val cycleNormalSpins = (safeHitSpin - safeStart).coerceAtLeast(0)
        val nextAccumulated = (machine.accumulatedNormalSpins + cycleNormalSpins).coerceIn(0, 100_000)
        val nextHitSpins = (machine.hitSpins + safeHitSpin).takeLast(20)
        val existingRecords = parseHitLog(machine.hitLog)
        val nextRecords = (existingRecords + HitRecord(safeStart, safeHitSpin, safeBonusBalls)).takeLast(20)
        val nextHitLog = encodeHitLog(nextRecords)
        val nextOutputBalls = (machine.outputBalls + safeBonusBalls).coerceIn(0, 1_000_000)
        val nextYuTimeRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            (machine.yuTimeCeiling - safePostStart).coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }

        val successMessage = if (safePostStart > 0) {
            "大当たり(${safeHitSpin}G)を記録・次回${safePostStart}G〜に設定しました"
        } else {
            "大当たり(${safeHitSpin}G)を記録しました（累計通常 ${nextAccumulated}G）"
        }

        updateCounterInternal(
            machine = machine,
            startSpins = safePostStart,
            currentSpins = safePostStart,
            accumulatedNormalSpins = nextAccumulated,
            hitSpins = nextHitSpins,
            hitLog = nextHitLog,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = nextOutputBalls,
            yuTimeRemaining = nextYuTimeRemaining,
            memo = machine.memo,
            successMessage = successMessage
        )
    }

    fun removeLastJackpot(machine: Machine) {
        if (machine.hitSpins.isEmpty()) return
        val lastHitSpin = machine.hitSpins.last().coerceIn(0, 100_000)
        val nextHitSpins = machine.hitSpins.dropLast(1)
        val existingRecords = parseHitLog(machine.hitLog)
        val matchedRecord = existingRecords.lastOrNull()?.takeIf { it.hitSpins == lastHitSpin }

        val removedCycle: Int
        val restoredStart: Int
        val restoredOutputBalls: Int
        val nextHitLog: String

        if (matchedRecord != null) {
            removedCycle = (matchedRecord.hitSpins - matchedRecord.startSpins).coerceAtLeast(0)
            restoredStart = matchedRecord.startSpins.coerceIn(0, lastHitSpin)
            restoredOutputBalls = (machine.outputBalls - matchedRecord.bonusBalls).coerceAtLeast(0)
            nextHitLog = encodeHitLog(existingRecords.dropLast(1))
        } else {
            removedCycle = if (nextHitSpins.isEmpty()) {
                machine.accumulatedNormalSpins.coerceIn(0, lastHitSpin)
            } else {
                minOf(machine.accumulatedNormalSpins, lastHitSpin)
            }
            restoredStart = (lastHitSpin - removedCycle).coerceIn(0, lastHitSpin)
            restoredOutputBalls = machine.outputBalls
            nextHitLog = encodeHitLog(existingRecords.dropLast(1))
        }

        val nextAccumulated = (machine.accumulatedNormalSpins - removedCycle).coerceIn(0, 100_000)
        val nextYuTimeRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            (machine.yuTimeCeiling - lastHitSpin).coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }

        updateCounterInternal(
            machine = machine,
            startSpins = restoredStart,
            currentSpins = lastHitSpin,
            accumulatedNormalSpins = nextAccumulated,
            hitSpins = nextHitSpins,
            hitLog = nextHitLog,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = restoredOutputBalls,
            yuTimeRemaining = nextYuTimeRemaining,
            memo = machine.memo,
            successMessage = "直近の大当たり記録(${lastHitSpin}G)を取り消しました"
        )
    }

    fun saveStartSpins(machine: Machine, startSpins: Int) {
        val safeStart = startSpins.coerceIn(0, 100_000)
        val hasNotSpunYet = machine.currentSpins == machine.startSpins
        val nextCurrent = if (hasNotSpunYet || machine.currentSpins < safeStart) {
            safeStart
        } else {
            machine.currentSpins
        }
        val nextRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            (machine.yuTimeCeiling - nextCurrent).coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }
        updateCounterInternal(
            machine = machine,
            startSpins = safeStart,
            currentSpins = nextCurrent,
            accumulatedNormalSpins = machine.accumulatedNormalSpins,
            hitSpins = machine.hitSpins,
            hitLog = machine.hitLog,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = nextRemaining,
            memo = machine.memo,
            successMessage = "開始回転数を ${safeStart}G で保存しました"
        )
    }

    fun applyNextSpin(
        machine: Machine,
        nextCurrentSpins: Int,
        addCashYen: Int = 0,
        addHeldBalls: Int = 0
    ) {
        val safeCurrent = nextCurrentSpins.coerceIn(machine.startSpins, 100_000)
        val safeYen = (machine.investedYen + addCashYen).coerceIn(0, 10_000_000)
        val safeBalls = (machine.investedBalls + addHeldBalls).coerceIn(0, 1_000_000)
        val nextRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            (machine.yuTimeCeiling - safeCurrent).coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }
        val deltaSpins = safeCurrent - machine.currentSpins
        val deltaLabel = if (deltaSpins >= 0) "+${deltaSpins}G" else "${deltaSpins}G"
        val message = when {
            addCashYen > 0 -> "${safeCurrent}G ($deltaLabel) ・ +¥${addCashYen}を反映しました"
            addHeldBalls > 0 -> "${safeCurrent}G ($deltaLabel) ・ +${addHeldBalls}玉を反映しました"
            else -> "現在回転数を ${safeCurrent}G ($deltaLabel) に反映しました"
        }

        updateCounterInternal(
            machine = machine,
            startSpins = machine.startSpins,
            currentSpins = safeCurrent,
            accumulatedNormalSpins = machine.accumulatedNormalSpins,
            hitSpins = machine.hitSpins,
            hitLog = machine.hitLog,
            investedYen = safeYen,
            investedBalls = safeBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = nextRemaining,
            memo = machine.memo,
            successMessage = message
        )
    }

    fun setPostHitStartSpins(machine: Machine, postHitStartSpins: Int) {
        saveStartSpins(machine, postHitStartSpins)
    }

    fun adjustCashInvestment(machine: Machine, deltaYen: Int) {
        val nextYen = (machine.investedYen + deltaYen).coerceIn(0, 10_000_000)
        updateCounter(
            machine = machine,
            startSpins = machine.startSpins,
            currentSpins = machine.currentSpins,
            investedYen = nextYen,
            investedBalls = machine.investedBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = machine.yuTimeRemaining,
            memo = machine.memo
        )
    }

    fun adjustHeldBalls(machine: Machine, deltaBalls: Int) {
        val nextBalls = (machine.investedBalls + deltaBalls).coerceIn(0, 1_000_000)
        updateCounter(
            machine = machine,
            startSpins = machine.startSpins,
            currentSpins = machine.currentSpins,
            investedYen = machine.investedYen,
            investedBalls = nextBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = machine.yuTimeRemaining,
            memo = machine.memo
        )
    }

    fun adjustOutputBalls(machine: Machine, deltaBalls: Int) {
        val nextOutput = (machine.outputBalls + deltaBalls).coerceIn(0, 1_000_000)
        updateCounter(
            machine = machine,
            startSpins = machine.startSpins,
            currentSpins = machine.currentSpins,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = nextOutput,
            yuTimeRemaining = machine.yuTimeRemaining,
            memo = machine.memo
        )
    }

    fun adjustYuTimeRemaining(machine: Machine, delta: Int) {
        if (!machine.hasYuTime || machine.yuTimeCeiling <= 0) return
        val nextRemaining = (machine.yuTimeRemaining + delta).coerceIn(0, machine.yuTimeCeiling)
        updateCounter(
            machine = machine,
            startSpins = machine.startSpins,
            currentSpins = machine.currentSpins,
            investedYen = machine.investedYen,
            investedBalls = machine.investedBalls,
            outputBalls = machine.outputBalls,
            yuTimeRemaining = nextRemaining,
            memo = machine.memo
        )
    }

    private fun nextMutationToken(machineId: String): Long {
        val next = (counterMutationSeq[machineId] ?: 0L) + 1L
        counterMutationSeq[machineId] = next
        return next
    }

    private fun clearOverrideIfLatest(machineId: String, token: Long) {
        if (counterMutationSeq[machineId] == token) {
            _pendingCounterOverrides.update { it - machineId }
        }
    }

    fun updateCounter(
        machine: Machine,
        startSpins: Int,
        currentSpins: Int,
        investedYen: Int,
        investedBalls: Int,
        outputBalls: Int,
        yuTimeRemaining: Int,
        memo: String,
        accumulatedNormalSpins: Int = machine.accumulatedNormalSpins
    ) {
        updateCounterInternal(
            machine = machine,
            startSpins = startSpins,
            currentSpins = currentSpins,
            accumulatedNormalSpins = accumulatedNormalSpins,
            hitSpins = machine.hitSpins,
            hitLog = machine.hitLog,
            investedYen = investedYen,
            investedBalls = investedBalls,
            outputBalls = outputBalls,
            yuTimeRemaining = yuTimeRemaining,
            memo = memo
        )
    }

    private fun updateCounterInternal(
        machine: Machine,
        startSpins: Int,
        currentSpins: Int,
        accumulatedNormalSpins: Int,
        hitSpins: List<Int>,
        hitLog: String,
        investedYen: Int,
        investedBalls: Int,
        outputBalls: Int,
        yuTimeRemaining: Int,
        memo: String,
        successMessage: String? = null
    ) {
        val safeStart = startSpins.coerceIn(0, 100_000)
        val safeCurrent = currentSpins.coerceIn(0, 100_000)
        val safeAccumulated = accumulatedNormalSpins.coerceIn(0, 100_000)
        val safeHitSpins = hitSpins.map { it.coerceIn(0, 100_000) }.takeLast(20)
        val safeHitLog = encodeHitLog(parseHitLog(hitLog))
        val safeYen = investedYen.coerceIn(0, 10_000_000)
        val safeBalls = investedBalls.coerceIn(0, 1_000_000)
        val safeOutput = outputBalls.coerceIn(0, 1_000_000)
        val safeRemaining = if (machine.hasYuTime && machine.yuTimeCeiling > 0) {
            yuTimeRemaining.coerceIn(0, machine.yuTimeCeiling)
        } else {
            0
        }
        val cleanMemo = memo.trim().take(200)

        counterJobs[machine.id]?.cancel()
        val token = nextMutationToken(machine.id)
        val optimistic = machine.copy(
            startSpins = safeStart,
            currentSpins = safeCurrent,
            accumulatedNormalSpins = safeAccumulated,
            hitSpins = safeHitSpins,
            hitLog = safeHitLog,
            investedYen = safeYen,
            investedBalls = safeBalls,
            outputBalls = safeOutput,
            yuTimeRemaining = safeRemaining,
            memo = cleanMemo
        )
        _pendingCounterOverrides.update { it + (machine.id to optimistic) }

        counterJobs[machine.id] = viewModelScope.launch {
            val result = repository.updateMachineCounter(
                machineId = machine.id,
                startSpins = safeStart,
                currentSpins = safeCurrent,
                accumulatedNormalSpins = safeAccumulated,
                hitSpins = safeHitSpins,
                hitLog = safeHitLog,
                investedYen = safeYen,
                investedBalls = safeBalls,
                outputBalls = safeOutput,
                yuTimeRemaining = safeRemaining,
                memo = cleanMemo
            )
            clearOverrideIfLatest(machine.id, token)
            result.onSuccess {
                if (successMessage != null) {
                    _snackbarMessages.tryEmit(successMessage)
                }
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "カウンターの更新に失敗しました"))
            }
        }
    }

    fun resetCounter(machine: Machine, onSuccess: () -> Unit = {}) {
        val resetRemaining = if (machine.hasYuTime) {
            machine.yuTimeCeiling.coerceIn(0, 3_000)
        } else {
            0
        }

        // Cancel any pending counter update so a stale write cannot overwrite the reset
        counterJobs[machine.id]?.cancel()
        val token = nextMutationToken(machine.id)
        val resetMachine = machine.copy(
            startSpins = 0,
            currentSpins = 0,
            accumulatedNormalSpins = 0,
            hitSpins = emptyList(),
            hitLog = "",
            investedYen = 0,
            investedBalls = 0,
            outputBalls = 0,
            yuTimeRemaining = resetRemaining,
            memo = ""
        )
        _pendingCounterOverrides.update { it + (machine.id to resetMachine) }

        counterJobs[machine.id] = viewModelScope.launch {
            val result = repository.updateMachineCounter(
                machineId = machine.id,
                startSpins = 0,
                currentSpins = 0,
                accumulatedNormalSpins = 0,
                hitSpins = emptyList(),
                hitLog = "",
                investedYen = 0,
                investedBalls = 0,
                outputBalls = 0,
                yuTimeRemaining = resetRemaining,
                memo = ""
            )
            clearOverrideIfLatest(machine.id, token)
            result.onSuccess {
                onSuccess()
                _snackbarMessages.tryEmit("すべての数値をリセットしました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "リセットに失敗しました"))
            }
        }
    }

    fun saveSession(
        machine: Machine,
        memo: String,
        resetCounterAfterSave: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        var resetToken: Long? = null
        if (resetCounterAfterSave) {
            // Cancel any in-flight counter write so it cannot race with reset,
            // but NEVER store the saveSession job in counterJobs so subsequent taps cannot abort saving.
            counterJobs.remove(machine.id)?.cancel()
            val token = nextMutationToken(machine.id)
            resetToken = token
            val resetRemaining = if (machine.hasYuTime) {
                machine.yuTimeCeiling.coerceIn(0, 3_000)
            } else {
                0
            }
            val resetMachine = machine.copy(
                startSpins = 0,
                currentSpins = 0,
                accumulatedNormalSpins = 0,
                hitSpins = emptyList(),
                hitLog = "",
                investedYen = 0,
                investedBalls = 0,
                outputBalls = 0,
                yuTimeRemaining = resetRemaining,
                memo = ""
            )
            _pendingCounterOverrides.update { it + (machine.id to resetMachine) }
        }

        viewModelScope.launch {
            beginSaving()
            val result = try {
                val metrics = PachinkoCalculator.calculateMachineMetrics(machine)
                repository.saveSession(
                    machine = machine,
                    metrics = metrics,
                    memo = memo,
                    resetCounterAfterSave = resetCounterAfterSave
                )
            } finally {
                endSaving()
                resetToken?.let { clearOverrideIfLatest(machine.id, it) }
            }
            result.onSuccess {
                onSuccess()
                _snackbarMessages.tryEmit("稼働履歴を保存しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "履歴の保存に失敗しました"))
            }
        }
    }

    fun deleteSession(session: PlaySession) {
        viewModelScope.launch {
            val result = repository.deleteSession(session.id)
            result.onSuccess {
                _snackbarMessages.tryEmit("履歴を削除しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "履歴の削除に失敗しました"))
            }
        }
    }

    fun updateSessionMemo(session: PlaySession, memo: String) {
        viewModelScope.launch {
            val result = repository.updateSessionMemo(session.id, memo)
            result.onSuccess {
                _snackbarMessages.tryEmit("メモを更新しました")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(friendlyErrorMessage(err, "メモの更新に失敗しました"))
            }
        }
    }

    private fun friendlyErrorMessage(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError != null) {
            return when (firestoreError.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "アクセス権限がありません。ログイン状態をご確認ください。"
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "再ログインが必要です。"
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "通信エラーが発生しました。接続をご確認のうえ再度お試しください。"
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    "サーバーの利用上限に達しました。しばらくしてからお試しください。"
                else -> fallback
            }
        }
        return when (error) {
            is IllegalArgumentException, is IllegalStateException ->
                error.message?.takeIf { it.isNotBlank() && it.length <= 80 } ?: fallback
            else -> fallback
        }
    }

    private companion object {
        const val TAG = "PachiViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
