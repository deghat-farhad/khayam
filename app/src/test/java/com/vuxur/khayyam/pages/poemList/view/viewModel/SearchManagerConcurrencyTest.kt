package com.vuxur.khayyam.pages.poemList.view.viewModel

import com.vuxur.khayyam.domain.model.Poem
import com.vuxur.khayyam.domain.model.Translation
import com.vuxur.khayyam.domain.usecase.poems.findPoems.FindPoems
import com.vuxur.khayyam.mapper.PoemItemMapper
import com.vuxur.khayyam.mapper.TranslationItemMapper
import com.vuxur.khayyam.model.PoemItem
import com.vuxur.khayyam.model.TranslationItem
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.PoemListViewModel
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.SearchManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SearchManagerConcurrencyTest {
    private val findPoems = mockk<FindPoems>()
    private val poemMapper = mockk<PoemItemMapper>()
    private val translationMapper = mockk<TranslationItemMapper>()
    private val translationItem = mockk<TranslationItem>()
    private val translation = mockk<Translation>()
    private val oldPoem = mockk<Poem>()
    private val newPoem = mockk<Poem>()
    private val oldItem = mockk<PoemItem>()
    private val newItem = mockk<PoemItem>()
    private val oldResult = CompletableDeferred<List<Poem>>()
    private val newResult = CompletableDeferred<List<Poem>>()
    private val manager = SearchManager(findPoems, poemMapper, translationMapper)
    private val indexOf: (PoemItem) -> Int = { if (it === oldItem) 2 else 8 }

    init {
        every { translationMapper.mapToDomain(translationItem) } returns translation
        coEvery { findPoems.invoke(match { it.searchPhrase == "old" }) } coAnswers { oldResult.await() }
        coEvery { findPoems.invoke(match { it.searchPhrase == "new" }) } coAnswers { newResult.await() }
        every { poemMapper.mapToPresentation(listOf(oldPoem)) } returns listOf(oldItem)
        every { poemMapper.mapToPresentation(listOf(newPoem)) } returns listOf(newItem)
        every { poemMapper.mapToPresentation(emptyList()) } returns emptyList()
    }

    private suspend fun search(phrase: String) =
        manager.nearestSearchResultIndex(phrase, translationItem, 5, indexOf)

    private fun assertState(phrase: String, hasResult: Boolean, hasNext: Boolean, hasPrevious: Boolean) {
        assertEquals(PoemListViewModel.SearchState(phrase, hasResult, hasNext, hasPrevious), manager.checkSearchState(5))
    }

    @Test
    fun `new completion followed by old completion retains only new results`() = runTest {
        val old = async(start = CoroutineStart.UNDISPATCHED) { search("old") }
        val new = async(start = CoroutineStart.UNDISPATCHED) { search("new") }
        newResult.complete(listOf(newPoem))
        assertEquals(8, new.await())
        oldResult.complete(listOf(oldPoem))
        assertNull(old.await())
        assertState("new", true, true, false)
        assertNull(manager.previousResult(5))
        assertEquals(8, manager.nextResult(5))
    }

    @Test
    fun `old completion while new is pending cannot become accepted`() = runTest {
        val old = async(start = CoroutineStart.UNDISPATCHED) { search("old") }
        val new = async(start = CoroutineStart.UNDISPATCHED) { search("new") }
        oldResult.complete(listOf(oldPoem))
        assertNull(old.await())
        assertEquals(PoemListViewModel.SearchState(null, false, false, false), manager.checkSearchState(5))
        newResult.complete(listOf(newPoem))
        assertEquals(8, new.await())
        assertState("new", true, true, false)
    }

    @Test
    fun `clearing invalidates pending result`() = runTest {
        val old = async(start = CoroutineStart.UNDISPATCHED) { search("old") }
        assertNull(search(""))
        oldResult.complete(listOf(oldPoem))
        assertNull(old.await())
        assertState("", false, false, false)
    }

    @Test
    fun `current empty result remains accepted after obsolete completion`() = runTest {
        val old = async(start = CoroutineStart.UNDISPATCHED) { search("old") }
        val new = async(start = CoroutineStart.UNDISPATCHED) { search("new") }
        newResult.complete(emptyList())
        assertNull(new.await())
        oldResult.complete(listOf(oldPoem))
        assertNull(old.await())
        assertState("new", false, false, false)
    }
    @Test
    fun `cancelled current lookup cannot accept a cancellation resistant result`() = runTest {
        coEvery { findPoems.invoke(match { it.searchPhrase == "new" }) } coAnswers {
            withContext(NonCancellable) { newResult.await() }
        }
        oldResult.complete(listOf(oldPoem))
        assertEquals(2, search("old"))
        val pending = async(start = CoroutineStart.UNDISPATCHED) { search("new") }
        pending.cancel()
        newResult.complete(listOf(newPoem))
        pending.join()
        assertEquals(true, pending.isCancelled)
        assertState("old", false, false, false)
        assertNull(manager.nextResult(5))
    }

    @Test
    fun `only accepted overlapping completion reports its count`() = runTest {
        val counts = mutableListOf<Int>()
        val old = async(start = CoroutineStart.UNDISPATCHED) {
            manager.nearestSearchResultIndexObserved("old", translationItem, 5, { counts.add(it) }, indexOf)
        }
        val new = async(start = CoroutineStart.UNDISPATCHED) {
            manager.nearestSearchResultIndexObserved("new", translationItem, 5, { counts.add(it) }, indexOf)
        }
        newResult.complete(emptyList())
        assertNull(new.await())
        oldResult.complete(listOf(oldPoem))
        assertNull(old.await())
        assertEquals(listOf(0), counts)
        assertState("new", false, false, false)
    }

}
