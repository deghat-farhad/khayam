package com.vuxur.khayyam.ui.pages.poemList.view.viewModel

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vuxur.khayyam.di.UtilityModule
import com.vuxur.khayyam.domain.usecase.poems.getPoems.GetPoems
import com.vuxur.khayyam.domain.usecase.poems.getPoems.GetPoemsParams
import com.vuxur.khayyam.domain.usecase.settings.lastVositedPoem.getLastVisitedPoem.GetLastVisitedPoem
import com.vuxur.khayyam.domain.usecase.settings.lastVositedPoem.setLastVisitedPoem.SetLastVisitedPoem
import com.vuxur.khayyam.domain.usecase.settings.lastVositedPoem.setLastVisitedPoem.SetLastVisitedPoemParams
import com.vuxur.khayyam.domain.usecase.settings.translation.getSelectedTranslationOption.GetSelectedTranslationOption
import com.vuxur.khayyam.domain.usecase.settings.translation.getSelectedTranslationOption.GetSelectedTranslationOptionParams
import com.vuxur.khayyam.domain.usecase.settings.translation.useMatchingSystemLanguageTranslation.UseMatchSystemLanguageTranslation
import com.vuxur.khayyam.domain.usecase.settings.translation.useUntranslated.UseUntranslated
import com.vuxur.khayyam.mapper.PoemItemMapper
import com.vuxur.khayyam.mapper.TranslationOptionsItemMapper
import com.vuxur.khayyam.model.PoemItem
import com.vuxur.khayyam.model.TranslationItem
import com.vuxur.khayyam.model.TranslationOptionsItem
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Named
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@HiltViewModel
class PoemListViewModel @Inject constructor(
    private val getPoems: GetPoems,
    private val poemItemMapper: PoemItemMapper,
    private val getSelectedTranslationOption: GetSelectedTranslationOption,
    private val translationOptionsItemMapper: TranslationOptionsItemMapper,
    private val searchManager: SearchManager,
    private val setLastVisitedPoem: SetLastVisitedPoem,
    private val getLastVisitedPoem: GetLastVisitedPoem,
    private val imageFileOutputStreamProvider: ImageFileOutputStreamProvider,
    @param:Named(UtilityModule.DI_NAME_IMAGE_FILE)
    private val imageFile: File,
    private val shareIntentProvider: ShareIntentProvider,
    private val useMatchSystemLanguageTranslation: UseMatchSystemLanguageTranslation,
    private val useUntranslated: UseUntranslated,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val initialPoemId: Int? = savedStateHandle["initial_poem_id"]
    private var initialPriorityActive = false
    private val selectionWriteMutex = Mutex()
    private fun lastVisitedStream() = flow {
        emitAll(getLastVisitedPoem().map { Result.success(it) })
    }.onEmpty { emit(Result.success(null)) }
        .catch { e ->
            if (e is CancellationException) throw e
            emit(Result.failure(e))
        }.shareIn(viewModelScope, SharingStarted.Lazily, replay = 1)
    private lateinit var lastVisited: kotlinx.coroutines.flow.SharedFlow<Result<com.vuxur.khayyam.domain.model.Poem?>>
    private var lastVisitedObserver: Job? = null
    private var readFailed = false
    private var saveFailurePending = false
    private var ready = false
    private var loadInProgress = false
    private var loadGeneration = 0
    private var lastTranslationOption: TranslationOptionsItem? = null
    private var currentLocale: Locale? = null
    private var translationObserver: Job? = null

    private val _uiState: MutableStateFlow<UiState> =
        MutableStateFlow(UiState.Loading(isTranslationOptionSelected = true))
    val uiState: StateFlow<UiState> = _uiState
    private val poemList get() = (_uiState.value as UiState.Loaded).poems

    fun viewIsReady(deviceLocale: Locale) {
        if (ready) {
            if (currentLocale != deviceLocale) {
                currentLocale = deviceLocale
                translationObserver?.cancel()
                loadGeneration++
                loadInProgress = false
                if (readFailed) {
                    lastVisitedObserver?.cancel()
                    lastVisited = lastVisitedStream()
                    observeLastVisited()
                    readFailed = false
                }
                onSelectedTranslationOptionChange(deviceLocale) { handleTranslationOptionSelection(it) }
                return
            }
            if (!loadInProgress && _uiState.value !is UiState.Loaded) {
                lastTranslationOption?.let { option ->
                    if (readFailed) {
                        lastVisitedObserver?.cancel()
                        lastVisited = lastVisitedStream()
                        observeLastVisited()
                        readFailed = false
                    }
                    loadInProgress = true
                    val generation = ++loadGeneration
                    viewModelScope.launch { setLoadedState(option, generation) }
                }
            }
            return
        }
        ready = true
        currentLocale = deviceLocale
        lastVisited = lastVisitedStream()
        onSelectedTranslationOptionChange(deviceLocale) { translationOptionsItem ->
            handleTranslationOptionSelection(
                translationOptionsItem = translationOptionsItem,
            )
        }
        observeLastVisited()
    }

    private fun observeLastVisited() {
        onLastVisitedPoemChanged { lastVisitedPoemItem ->
            if (!initialPriorityActive) {
                navigateToPoem(lastVisitedPoemItem)
            }
            updateSearchState()
        }
    }

    private suspend fun handleTranslationOptionSelection(
        translationOptionsItem: TranslationOptionsItem,
    ) {
        if (translationOptionsItem is TranslationOptionsItem.None) {
            loadGeneration++
            loadInProgress = false
            lastTranslationOption = null
            setIsTranslationOptionSelected()
            setToUseMatchingSystemLanguageTranslation()
        } else {
            lastTranslationOption = translationOptionsItem
            loadInProgress = true
            setLoadedState(translationOptionsItem, ++loadGeneration)
        }
    }

    private fun setIsTranslationOptionSelected() {
        _uiState.value = when (val uiStateSnapshot = _uiState.value) {
            is UiState.Loaded -> UiState.Loading(isTranslationOptionSelected = false)

            is UiState.Loading -> uiStateSnapshot.copy(isTranslationOptionSelected = false)

            is UiState.Empty, is UiState.Error -> UiState.Loading(isTranslationOptionSelected = false)
        }
    }

    private fun onSelectedTranslationOptionChange(
        deviceLocale: Locale,
        action: suspend (selectedPoemTranslationOptionsItem: TranslationOptionsItem) -> Unit,
    ) {
        translationObserver = viewModelScope.launch {
            val getSelectedTranslationOptionParams = GetSelectedTranslationOptionParams(
                deviceLocale
            )
            getSelectedTranslationOption(getSelectedTranslationOptionParams).collect { selectedTranslationOption ->
                val selectedTranslationOptionItem =
                    translationOptionsItemMapper.mapToPresentation(selectedTranslationOption)
                action(selectedTranslationOptionItem)
            }
        }
    }

    private fun navigateToPoem(poemItem: PoemItem) {
        (_uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            val localIndexOfPoemItem = poemList.indexOfFirst { it.id == poemItem.id }
            if (localIndexOfPoemItem >= 0) {
                savedStateHandle["selected_poem_id"] = poemList[localIndexOfPoemItem].id
                _uiState.value = uiStateSnapshot.copy(
                    currentItemIndex = localIndexOfPoemItem,
                )
            }
        }
    }

    private fun onLastVisitedPoemChanged(action: (lastVisitedPoem: PoemItem) -> Unit) {
        lastVisitedObserver = viewModelScope.launch {
            lastVisited
                .mapNotNull { result ->
                    result.getOrNull()?.let(poemItemMapper::mapToPresentation)
                }.collect { lastVisitedPoemItem ->
                    action(lastVisitedPoemItem)
                }
        }
    }

    fun setCurrentPoemIndex(currentPoemIndex: Int) {
        poemList.getOrNull(currentPoemIndex)?.let { correspondingPoemItem ->
            setCurrentPoemItem(correspondingPoemItem)
        }
    }

    private fun setCurrentPoemItem(poemItem: PoemItem) {
        val setLastVisitedPoemParams = SetLastVisitedPoemParams(
            lastVisitedPoem = poemItemMapper.mapToDomain(
                poemItem
            )
        )
        initialPriorityActive = true
        navigateToPoem(poemItem)
        updateSearchState()
        viewModelScope.launch {
            selectionWriteMutex.withLock {
                try {
                    setLastVisitedPoem(setLastVisitedPoemParams)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    consumeEvent(Event.LastVisitedSaveFailed)
                }
            }
        }
    }

    private fun updateSearchState() {
        (_uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            val searchState = searchManager.checkSearchState(uiStateSnapshot.currentItemIndex)
            _uiState.value = uiStateSnapshot.copy(
                searchState = searchState,
            )
        }
    }

    fun navigateToNearestResult(searchPhrase: String) {
        (uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            viewModelScope.launch {
                val nearestResult = searchManager.nearestSearchResultIndex(
                    searchPhrase,
                    uiStateSnapshot.translation,
                    uiStateSnapshot.currentItemIndex
                ) {
                    poemList.indexOf(it)
                }
                if (nearestResult != null)
                    setCurrentPoemIndex(nearestResult)
                else
                    updateSearchState()
            }
        }
    }

    fun navigateToNextResult() {
        (uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            searchManager.nextResult(uiStateSnapshot.currentItemIndex)?.let {
                setCurrentPoemIndex(it)
            }
        }
    }

    fun navigateToPreviousResult() {
        (uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            searchManager.previousResult(uiStateSnapshot.currentItemIndex)?.let {
                setCurrentPoemIndex(it)
            }
        }
    }

    fun sharePoemText() {
        (uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            val shareIntent = shareIntentProvider.getShareTextIntent()
                .putExtra(
                    Intent.EXTRA_TEXT,
                    assemblePoem(poemList[uiStateSnapshot.currentItemIndex])
                )
            consumeEvent(Event.SharePoemText(shareIntent))
        }
    }

    fun copyPoem(): String? {
        return (uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            val poemText = assemblePoem(poemList[uiStateSnapshot.currentItemIndex])
            consumeEvent(Event.CopyPoemText(poemText))
            poemText
        }
    }

    fun randomPoem() {
        setCurrentPoemIndex(Random.nextInt(poemList.size))
    }

    fun sharePoemImage(bitmap: Bitmap) {
        imageFileOutputStreamProvider.getOutputStream().use { fileOutputStream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fileOutputStream)
        }
        consumeEvent(Event.SharePoemImage(imageFile))
    }

    fun sharePoemImageUri(poemUri: Uri) {
        val shareIntent = shareIntentProvider.getShareImageIntent()
            .putExtra(Intent.EXTRA_STREAM, poemUri)
        consumeEvent(Event.SharePoemText(shareIntent))
    }

    fun onEventConsumed(
        eventConsumed: Event,
    ) {
        if (eventConsumed == Event.LastVisitedSaveFailed) saveFailurePending = false
        (_uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            _uiState.value = uiStateSnapshot.copy(
                events = uiStateSnapshot.events.filterNot { event ->
                    event == eventConsumed
                },
            )
        }
    }

    private fun setToUseMatchingSystemLanguageTranslation() {
        viewModelScope.launch {
            useMatchSystemLanguageTranslation()
        }
    }

    fun setToUseUntranslated() {
        viewModelScope.launch {
            useUntranslated()
            translationDecisionMade()
        }
    }

    fun navigateToSetting() {
        (_uiState.value as? UiState.Loaded)?.let {
            consumeEvent(
                Event.NavigateToLanguageSetting
            )
        }
    }

    private suspend fun loadPoems(translationOptionsItem: TranslationOptionsItem): List<PoemItem> {
        val params = GetPoemsParams(
            translationOptions = translationOptionsItemMapper.mapToDomain(translationOptionsItem)
        )
        return poemItemMapper.mapToPresentation(getPoems(params))
    }

    private suspend fun setLoadedState(selectedTranslationOptionsItem: TranslationOptionsItem, generation: Int) {
        val isTranslationOptionSelected =
            (_uiState.value as? UiState.Loading)?.isTranslationOptionSelected ?: true
        try {
            loadPoems(selectedTranslationOptionsItem)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (generation == loadGeneration) _uiState.value = UiState.Error
            null
        }?.let { poems ->
            if (generation != loadGeneration) return
            if (poems.isEmpty()) {
                _uiState.value = UiState.Empty
                loadInProgress = false
                return
            }
            val readResult = lastVisited.firstOrNull()
            val lastVisitedPoemItem = readResult?.getOrNull()
                ?.let { poemItemMapper.mapToPresentation(it) }
            if (generation != loadGeneration) return
            val restoredId: Int? = savedStateHandle["selected_poem_id"]
            val priorityIndex = listOf(restoredId, initialPoemId)
                .filterNotNull()
                .firstNotNullOfOrNull { id -> poems.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
            if (readResult?.isFailure == true && priorityIndex == null) {
                readFailed = true
                _uiState.value = UiState.Error
                loadInProgress = false
                return
            }
            val initialPoemIndex = priorityIndex
                ?: poems.indexOfFirst { it.id == lastVisitedPoemItem?.id }.takeIf { it >= 0 }
                ?: 0
            initialPriorityActive = priorityIndex != null
            savedStateHandle["selected_poem_id"] = poems[initialPoemIndex].id

            _uiState.value = UiState.Loaded(
                poems = poems,
                currentItemIndex = initialPoemIndex,
                searchState = searchManager.checkSearchState(initialPoemIndex),
                translation = poems.first().translation,
                showTranslationDecision = !isTranslationOptionSelected,
                events = if (saveFailurePending) listOf(Event.LastVisitedSaveFailed) else emptyList(),
            )
        }
        if (generation == loadGeneration) loadInProgress = false
    }

    private fun consumeEvent(
        eventToConsume: Event,
    ) {
        if (eventToConsume == Event.LastVisitedSaveFailed) saveFailurePending = true
        (_uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            _uiState.value = uiStateSnapshot.copy(
                events = (uiStateSnapshot.events + eventToConsume)
            )
        }
    }

    private fun assemblePoem(poemItem: PoemItem): String {
        return String.format(
            "%s\n%s\n%s\n%s",
            poemItem.hemistich1,
            poemItem.hemistich2,
            poemItem.hemistich3,
            poemItem.hemistich4
        )
    }

    fun translationDecisionMade() {
        (_uiState.value as? UiState.Loaded)?.let { uiStateSnapshot ->
            _uiState.value = uiStateSnapshot.copy(showTranslationDecision = false)
        }
    }

    data class SearchState(
        val searchPhrase: String?,
        val hasResult: Boolean,
        val hasNext: Boolean,
        val hasPrevious: Boolean,
    )

    sealed class UiState {
        data object Empty : UiState()
        data object Error : UiState()

        data class Loading(
            val isTranslationOptionSelected: Boolean,
        ) : UiState()

        data class Loaded(
            val poems: List<PoemItem>,
            val currentItemIndex: Int = 0,
            val searchState: SearchState = SearchState(
                searchPhrase = null,
                hasResult = false,
                hasNext = false,
                hasPrevious = false,
            ),
            val events: List<Event> = emptyList(),
            val translation: TranslationItem,
            val showTranslationDecision: Boolean = false,
        ) : UiState()
    }

    sealed class Event {
        data class SharePoemImage(
            val imageToShare: File,
        ) : Event()

        data class SharePoemText(
            val shareIntent: Intent,
        ) : Event()

        data class CopyPoemText(
            val copiedPoem: String,
        ) : Event()

        data object NavigateToLanguageSetting : Event()
        data object LastVisitedSaveFailed : Event()
    }
}
