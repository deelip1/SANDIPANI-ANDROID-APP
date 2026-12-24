package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.firestore.isFirestoreQuotaExceeded
import com.example.data.firestore.toFriendlyAdminFirestoreError
import com.example.data.model.StaffRole
import com.example.ui.components.FirestoreQuotaExceededBanner
import com.example.ui.components.RoleSessionHeaderBar
import com.example.ui.theme.SandipaniSchoolTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreQuotaOptimizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(ctx).isEmpty()) {
            FirebaseApp.initializeApp(ctx)
        }
        FirestoreCachedQueryStore.clearMemoryCache()
        FirestoreCacheConfigurator.resetQuotaCooldown()
    }

    @After
    fun tearDown() {
        FirestoreCachedQueryStore.clearMemoryCache()
        FirestoreCacheConfigurator.resetQuotaCooldown()
    }

    @Test
    fun `isQuotaExceededThrowable detects RESOURCE_EXHAUSTED exception code and nested messages`() {
        val direct = FirebaseFirestoreException(
            "Quota exceeded for quota metric 'Read queries'",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )
        val wrapped = RuntimeException("Batch sync aborted", direct)
        val msgOnly = IllegalStateException("RESOURCE_EXHAUSTED: daily read limit reached")
        val unrelated = IllegalArgumentException("Invalid field value")

        assertTrue(FirestoreCacheConfigurator.isQuotaExceededThrowable(direct))
        assertTrue(FirestoreCacheConfigurator.isQuotaExceededThrowable(wrapped))
        assertTrue(wrapped.isFirestoreQuotaExceeded())
        assertTrue(FirestoreCacheConfigurator.isQuotaExceededThrowable(msgOnly))
        assertFalse(FirestoreCacheConfigurator.isQuotaExceededThrowable(unrelated))
        assertFalse(FirestoreCacheConfigurator.isOfflineThrowable(direct))
    }

    @Test
    fun `formatOfflineSafeError triggers quota cooldown and exact Hindi message`() {
        val quotaEx = FirebaseFirestoreException(
            "RESOURCE_EXHAUSTED",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )

        assertFalse(FirestoreCacheConfigurator.isQuotaCooldownActive())
        assertNull(FirestoreCacheConfigurator.quotaExceededNotice.value)

        val userMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
            error = quotaEx,
            fallback = "डेटा लोड त्रुटि",
            isWriteOperation = false
        )

        assertEquals(FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST, userMsg)
        assertTrue(FirestoreCacheConfigurator.isQuotaCooldownActive())
        assertEquals(
            FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST,
            FirestoreCacheConfigurator.quotaExceededNotice.value
        )

        // Dismiss clears visible notice without disabling circuit-breaker cooldown
        FirestoreCacheConfigurator.dismissQuotaNotice()
        assertNull(FirestoreCacheConfigurator.quotaExceededNotice.value)
        assertTrue(FirestoreCacheConfigurator.isQuotaCooldownActive())

        // Admin formatter also routes quota error through the Hindi notice
        val adminMsg = quotaEx.toFriendlyAdminFirestoreError("Fallback")
        assertEquals(FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST, adminMsg)
    }

    @Test
    fun `safeCountFromServer short-circuits immediately during quota cooldown`() = runTest {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val query = FirestoreCacheConfigurator.getDatabase(ctx).collection("students").limit(1)

        FirestoreCacheConfigurator.markQuotaExceeded()
        assertTrue(FirestoreCacheConfigurator.isQuotaCooldownActive())

        val countResult = FirestoreCacheConfigurator.safeCountFromServer(query)
        assertNull(countResult)
    }

    @Test
    fun `clearMemoryCache resets quota cooldown and cached query metrics`() {
        FirestoreCacheConfigurator.markQuotaExceeded()
        assertTrue(FirestoreCacheConfigurator.isQuotaCooldownActive())

        FirestoreCachedQueryStore.refreshAll()
        assertFalse(FirestoreCacheConfigurator.isQuotaCooldownActive())
        assertTrue(FirestoreCachedQueryStore.isRefreshing.value)

        FirestoreCachedQueryStore.clearMemoryCache()
        assertFalse(FirestoreCacheConfigurator.isQuotaCooldownActive())
        assertFalse(FirestoreCachedQueryStore.isRefreshing.value)
        assertEquals(0L, FirestoreCachedQueryStore.lastSyncMillis.value)
        assertEquals(0, FirestoreCachedQueryStore.cachedCountForTests())
    }

    @Test
    fun `quota banner and header refresh button render and trigger callbacks`() {
        var retryClicks = 0
        var dismissClicks = 0
        var headerRefreshClicks = 0

        composeTestRule.setContent {
            SandipaniSchoolTheme {
                androidx.compose.foundation.layout.Column {
                    RoleSessionHeaderBar(
                        displayName = "Test Principal",
                        email = "principal@school.test",
                        authoritativeRole = StaffRole.PRINCIPAL,
                        actingAsPrincipal = true,
                        isActualPrincipal = true,
                        previewTeacherMode = false,
                        roleAccessNotice = null,
                        onReturnToAdminMode = {},
                        onDismissAccessNotice = {},
                        onRequestSignOut = {},
                        onRefreshData = { headerRefreshClicks++ },
                        isRefreshingData = false
                    )
                    FirestoreQuotaExceededBanner(
                        message = FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST,
                        onRetrySync = { retryClicks++ },
                        onDismiss = { dismissClicks++ }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText(FirestoreCacheConfigurator.QUOTA_EXCEEDED_TOAST).assertIsDisplayed()
        composeTestRule.onNodeWithTag("topbar_manual_refresh_button").performClick()
        composeTestRule.onNodeWithTag("quota_banner_retry_button").performClick()
        composeTestRule.onNodeWithTag("quota_banner_dismiss_button").performClick()

        assertEquals(1, headerRefreshClicks)
        assertEquals(1, retryClicks)
        assertEquals(1, dismissClicks)
    }
}
