package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repositories.ContentRepositoryImpl
import com.example.domain.models.ContentType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("HackBitsKannada", appName)
    }

    @Test
    fun `catalog contains all four explore categories`() = runTest {
        val repo = ContentRepositoryImpl()
        val all = repo.observeAllContent().first()
        assertTrue(all.any { it.type == ContentType.VIDEO })
        assertTrue(all.any { it.type == ContentType.TOOL })
        assertTrue(all.any { it.type == ContentType.EBOOK })
        assertTrue(all.any { it.type == ContentType.APPLICATION })
    }

    @Test
    fun `search matches both English and Kannada content`() = runTest {
        val repo = ContentRepositoryImpl()
        val kotlinMatches = repo.searchContent("Kotlin").first()
        val kannadaMatches = repo.searchContent("ಕನ್ನಡ").first()
        assertTrue(kotlinMatches.isNotEmpty())
        assertTrue(kannadaMatches.isNotEmpty())
    }
}
