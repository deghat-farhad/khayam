package com.vuxur.khayyam.ui.pages.poemList.view.poem_list

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.vuxur.khayyam.analytics.FirebaseCopyAnalytics
import com.vuxur.khayyam.domain.model.Poem
import com.vuxur.khayyam.domain.model.TranslationOptions
import com.vuxur.khayyam.domain.usecase.poems.getPoems.GetPoems
import com.vuxur.khayyam.domain.usecase.settings.lastVositedPoem.getLastVisitedPoem.GetLastVisitedPoem
import com.vuxur.khayyam.domain.usecase.settings.lastVositedPoem.setLastVisitedPoem.SetLastVisitedPoem
import com.vuxur.khayyam.domain.usecase.settings.translation.getSelectedTranslationOption.GetSelectedTranslationOption
import com.vuxur.khayyam.domain.usecase.settings.translation.useMatchingSystemLanguageTranslation.UseMatchSystemLanguageTranslation
import com.vuxur.khayyam.domain.usecase.settings.translation.useUntranslated.UseUntranslated
import com.vuxur.khayyam.mapper.PoemItemMapper
import com.vuxur.khayyam.mapper.TranslationOptionsItemMapper
import com.vuxur.khayyam.model.PoemItem
import com.vuxur.khayyam.model.TranslationItem
import com.vuxur.khayyam.model.TranslationOptionsItem
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.ImageFileOutputStreamProvider
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.PoemListViewModel
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.SearchManager
import com.vuxur.khayyam.ui.pages.poemList.view.viewModel.ShareIntentProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class CopyRouteInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun copyThroughRouteRecordsEachRequestAndWritesClipboardEvenWhenAnalyticsFails() {
        val translation = TranslationItem(17, "ru-RU", "translator")
        val poem = PoemItem(1, "1", "first", "second", "third", "fourth", false, translation)
        val domainPoem = mockk<Poem>()
        val option = mockk<TranslationOptions.Specific>()
        val itemOption = TranslationOptionsItem.Specific(translation)
        val getPoems = mockk<GetPoems>()
        val poemMapper = mockk<PoemItemMapper>()
        val selected = mockk<GetSelectedTranslationOption>()
        val optionMapper = mockk<TranslationOptionsItemMapper>()
        val lastVisited = mockk<GetLastVisitedPoem>()
        val analytics = mockk<FirebaseCopyAnalytics>()
        coEvery { selected(any()) } returns flowOf(option)
        every { optionMapper.mapToPresentation(option) } returns itemOption
        every { optionMapper.mapToDomain(itemOption) } returns option
        coEvery { getPoems(any()) } returns listOf(domainPoem)
        every { poemMapper.mapToPresentation(any<List<Poem>>()) } returns listOf(poem)
        coEvery { lastVisited() } returns flowOf(null)
        every { analytics.requested(any(), any()) } throws IllegalStateException("offline")
        val viewModel = PoemListViewModel(
            getPoems, poemMapper, selected, optionMapper, mockk<SearchManager>(),
            mockk<SetLastVisitedPoem>(), lastVisited, mockk<ImageFileOutputStreamProvider>(),
            mockk<File>(), mockk<ShareIntentProvider>(), mockk<UseMatchSystemLanguageTranslation>(),
            mockk<UseUntranslated>(), SavedStateHandle(), copyAnalytics = analytics,
        )
        lateinit var clipboard: ClipboardManager
        compose.setContent {
            clipboard = LocalContext.current.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            PoemListRoute(viewModel, navigateToSetting = {})
        }
        compose.waitForIdle()
        compose.runOnIdle { verify(exactly = 0) { analytics.requested(any(), any()) } }
        repeat(2) { index ->
            compose.onNodeWithContentDescription("Share").performClick()
            compose.onNodeWithText("Copy text").performClick()
            compose.waitForIdle()
            compose.runOnIdle {
                verify(exactly = index + 1) { analytics.requested("ru", 17) }
                assertEquals("first\nsecond\nthird\nfourth", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            }
        }
    }
}
