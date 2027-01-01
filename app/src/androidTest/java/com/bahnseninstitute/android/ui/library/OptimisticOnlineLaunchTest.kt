package com.bahnseninstitute.android.ui.library

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bahnseninstitute.android.BahnsenApplication
import com.bahnseninstitute.android.MainActivity
import com.bahnseninstitute.android.data.local.SeriesEntity
import com.bahnseninstitute.android.data.offline.ConnectivityPhase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileInputStream

/**
 * Opens the real activity with the radios briefly down (or a just-seeded Room
 * catalog) and asserts the Index is visible with no offline banner.
 */
@RunWith(AndroidJUnit4::class)
class OptimisticOnlineLaunchTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @After
    fun restoreRadios() {
        shell("svc wifi enable")
        shell("svc data enable")
    }

    @Test
    fun cachedListVisibleWhenNetworkUnavailableOnResume() {
        val app = compose.activity.application as BahnsenApplication
        runBlocking {
            app.container.database.seriesDao().insertAll(
                listOf(
                    SeriesEntity(name = "1 Peter", lessonCount = 42, sortIndex = 0),
                    SeriesEntity(
                        name = "A Course on Personal Holiness",
                        lessonCount = 19,
                        sortIndex = 1,
                    ),
                ),
            )
        }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNode(hasText("1 Peter")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertDoesNotExist()

        shell("svc wifi disable")
        shell("svc data disable")
        app.container.connectivity.onSystemNetworkPresent(false)

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()

        compose.onNodeWithTag(LibraryTags.INDEX_CARD).assertIsDisplayed()
        compose.onNode(hasText("1 Peter")).assertIsDisplayed()
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertDoesNotExist()
        compose.waitUntil(2_000) {
            compose.onAllNodesWithTag(LibraryTags.INDEX_SERIES)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        Thread.sleep(1_500)
        compose.onNodeWithTag(LibraryTags.OFFLINE_BANNER).assertDoesNotExist()
        compose.onNode(hasText("1 Peter")).assertIsDisplayed()
        assertTrue(app.container.connectivity.phase.value != ConnectivityPhase.Offline)
    }

    private fun shell(command: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        try {
            return FileInputStream(pfd.fileDescriptor).use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            pfd.close()
        }
    }

    companion object {
        @JvmStatic
        @BeforeClass
        fun grantNotificationsAndHideAnrs() {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val pkg = instrumentation.targetContext.packageName
            if (Build.VERSION.SDK_INT >= 33) {
                instrumentation.uiAutomation.grantRuntimePermission(
                    pkg,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            }
            listOf(
                "settings put secure anr_show_background 0",
                "settings put global anr_show_background 0",
                "am force-stop com.google.android.apps.nexuslauncher",
                "am force-stop com.android.launcher3",
            ).forEach { cmd ->
                instrumentation.uiAutomation.executeShellCommand(cmd).close()
            }
        }
    }
}
