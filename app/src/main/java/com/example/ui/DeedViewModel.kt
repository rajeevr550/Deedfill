package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppCheckTokenDiagnostic
import com.example.data.AutoFillResult
import com.example.data.DeedAiExtractor
import com.example.data.DeedExtractionInput
import com.example.data.DeedRepository
import com.example.data.OnDeviceDeedOcrExtractor
import com.example.data.PortalPresets
import com.example.data.PortalTemplate
import com.example.data.RegisteredDeed
import com.example.data.getActiveAppCheckProviderLabel
import com.example.data.testAppCheckToken
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DeedViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ExtractionState {
    data object Idle : ExtractionState
    data class Working(val statusMessage: String) : ExtractionState
    data class Error(
        val message: String,
        val canUseOfflineOcr: Boolean = false
    ) : ExtractionState
}

class DeedViewModel(
    private val repository: DeedRepository,
    private val currentUserId: String,
    private val aiExtractor: DeedAiExtractor = DeedAiExtractor(),
    private val ocrExtractor: OnDeviceDeedOcrExtractor = OnDeviceDeedOcrExtractor()
) : ViewModel() {

    val deedsState: StateFlow<UiState<List<RegisteredDeed>>> =
        repository.observeDeeds(currentUserId)
            .map<List<RegisteredDeed>, UiState<List<RegisteredDeed>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing deeds", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved deeds."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val templatesState: StateFlow<UiState<List<PortalTemplate>>> =
        repository.observeTemplates(currentUserId)
            .map<List<PortalTemplate>, UiState<List<PortalTemplate>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing templates", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load templates."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _extractionState = MutableStateFlow<ExtractionState>(ExtractionState.Idle)
    val extractionState: StateFlow<ExtractionState> = _extractionState.asStateFlow()

    private val _editingDeed = MutableStateFlow<RegisteredDeed?>(null)
    val editingDeed: StateFlow<RegisteredDeed?> = _editingDeed.asStateFlow()

    private val _selectedDeedForFill = MutableStateFlow<RegisteredDeed?>(null)
    val selectedDeedForFill: StateFlow<RegisteredDeed?> = _selectedDeedForFill.asStateFlow()

    private val _targetUrl = MutableStateFlow(PortalPresets.BIHAR_BHUMI_URL)
    val targetUrl: StateFlow<String> = _targetUrl.asStateFlow()

    private val _lastAutoFillResult = MutableStateFlow<AutoFillResult?>(null)
    val lastAutoFillResult: StateFlow<AutoFillResult?> = _lastAutoFillResult.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var lastFailedInput: DeedExtractionInput? = null

    fun extractDeed(
        context: Context,
        input: DeedExtractionInput,
        preferOfflineOcr: Boolean = false,
        onExtracted: (RegisteredDeed) -> Unit
    ) {
        if (preferOfflineOcr) {
            extractDeedOffline(context, input, onExtracted)
            return
        }
        viewModelScope.launch {
            _extractionState.value = ExtractionState.Working("Preparing document...")
            try {
                val deed = aiExtractor.extractDeed(
                    context = context.applicationContext,
                    input = input,
                    onProgress = { msg -> _extractionState.value = ExtractionState.Working(msg) }
                )
                lastFailedInput = null
                _extractionState.value = ExtractionState.Idle
                _editingDeed.value = deed
                _selectedDeedForFill.value = deed
                onExtracted(deed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI deed extraction timed out", e)
                lastFailedInput = input
                _extractionState.value = ExtractionState.Error(
                    message = "Reading the deed took too long. You can retry with Offline OCR or upload fewer pages.",
                    canUseOfflineOcr = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI deed extraction failed", e)
                lastFailedInput = input
                val appContext = context.applicationContext
                val fullError = generateSequence<Throwable>(e) { it.cause }
                    .mapNotNull { it.localizedMessage ?: it.message }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" → ")
                    .ifBlank { e::class.java.simpleName }

                val isAppCheckError = fullError.contains("App Check", ignoreCase = true) ||
                    fullError.contains("attest", ignoreCase = true) ||
                    fullError.contains("403", ignoreCase = true)

                val userMessage = if (isAppCheckError) {
                    val providerLabel = getActiveAppCheckProviderLabel(appContext)
                    val tokenCheck = when (val diag = testAppCheckToken(forceRefresh = false)) {
                        is AppCheckTokenDiagnostic.Valid -> diag.summary
                        is AppCheckTokenDiagnostic.Failed -> "Token error: ${diag.reason}"
                    }
                    "AI server ne App Check attestation reject kiya ($providerLabel).\n\n" +
                        "Details: $fullError\n" +
                        "Check: $tokenCheck\n\n" +
                        "Abhi niche 'Offline OCR' button dabakar bina cloud AI ke Hindi/English deed scan kar sakte hain, ya 'Enter Manually' use karein."
                } else {
                    fullError
                }
                _extractionState.value = ExtractionState.Error(
                    message = userMessage,
                    canUseOfflineOcr = true
                )
            }
        }
    }

    fun retryLastInputWithOfflineOcr(
        context: Context,
        onExtracted: (RegisteredDeed) -> Unit
    ) {
        val pendingInput = lastFailedInput ?: return
        extractDeedOffline(context, pendingInput, onExtracted)
    }

    fun extractDeedOffline(
        context: Context,
        input: DeedExtractionInput,
        onExtracted: (RegisteredDeed) -> Unit
    ) {
        viewModelScope.launch {
            _extractionState.value = ExtractionState.Working("Running offline Hindi/English OCR...")
            try {
                val deed = ocrExtractor.extractDeed(
                    context = context.applicationContext,
                    input = input,
                    onProgress = { msg -> _extractionState.value = ExtractionState.Working(msg) }
                )
                lastFailedInput = null
                _extractionState.value = ExtractionState.Idle
                _editingDeed.value = deed
                _selectedDeedForFill.value = deed
                onExtracted(deed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Offline OCR deed extraction failed", e)
                _extractionState.value = ExtractionState.Error(
                    message = e.localizedMessage ?: "Offline OCR could not read this document. Try sharper pages or Enter Manually.",
                    canUseOfflineOcr = false
                )
            }
        }
    }

    fun dismissExtractionError() {
        _extractionState.value = ExtractionState.Idle
    }

    fun startNewManualDeed(): RegisteredDeed {
        val blank = RegisteredDeed()
        _editingDeed.value = blank
        return blank
    }

    fun openDeedForEdit(deed: RegisteredDeed) {
        _editingDeed.value = deed
        _selectedDeedForFill.value = deed
    }

    fun updateEditingDeed(deed: RegisteredDeed) {
        _editingDeed.value = deed
    }

    fun saveEditingDeed(onSaved: (RegisteredDeed) -> Unit = {}) {
        val current = _editingDeed.value ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveDeed(current)
            _isSaving.value = false
            result.onSuccess { newId ->
                val saved = current.copy(id = newId)
                _editingDeed.value = saved
                _selectedDeedForFill.value = saved
                _events.tryEmit("Deed saved to your vault.")
                onSaved(saved)
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save deed.")
            }
        }
    }

    fun deleteDeed(deedId: String, onDeleted: () -> Unit = {}) {
        if (deedId.isBlank()) {
            _editingDeed.value = null
            onDeleted()
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteDeed(deedId)
            _isSaving.value = false
            result.onSuccess {
                if (_selectedDeedForFill.value?.id == deedId) {
                    _selectedDeedForFill.value = null
                }
                if (_editingDeed.value?.id == deedId) {
                    _editingDeed.value = null
                }
                _events.tryEmit("Deed removed.")
                onDeleted()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete deed.")
            }
        }
    }

    fun selectDeedForFill(deed: RegisteredDeed) {
        _selectedDeedForFill.value = deed
        _lastAutoFillResult.value = null
    }

    fun setTargetUrl(rawUrl: String): Boolean {
        if (rawUrl == PortalPresets.DEMO_URL) {
            _targetUrl.value = PortalPresets.DEMO_URL
            _lastAutoFillResult.value = null
            return true
        }
        val normalized = DeedRepository.normalizeHttpUrl(rawUrl)
        return if (normalized != null) {
            _targetUrl.value = normalized
            _lastAutoFillResult.value = null
            true
        } else {
            _events.tryEmit("Enter a valid http:// or https:// website URL.")
            false
        }
    }

    fun recordAutoFillResult(result: AutoFillResult) {
        _lastAutoFillResult.value = result
    }

    fun clearAutoFillResult() {
        _lastAutoFillResult.value = null
    }

    fun saveTemplate(template: PortalTemplate, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveTemplate(template)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("Portal template saved.")
                onSaved()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not save template.")
            }
        }
    }

    fun deleteTemplate(templateId: String) {
        viewModelScope.launch {
            val result = repository.deleteTemplate(templateId)
            result.onSuccess {
                _events.tryEmit("Template deleted.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Could not delete template.")
            }
        }
    }

    fun matchingTemplateForUrl(url: String, templates: List<PortalTemplate>): PortalTemplate? {
        val domain = DeedRepository.extractDomain(url)
        if (domain.isBlank()) return null
        return templates.firstOrNull { tpl ->
            val tplDomain = tpl.domain.lowercase().removePrefix("www.")
            tplDomain.isNotBlank() && (domain == tplDomain || domain.endsWith(".$tplDomain"))
        }
    }
}
