package com.weyya.app.widget

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.weyya.app.data.db.dao.BlockedCallDao
import com.weyya.app.data.prefs.UserPreferences
import com.weyya.app.domain.model.BlockingMode
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WidgetDataHelperTest {

    private val prefs = mockk<UserPreferences>(relaxed = true)
    private val blockedCallDao = mockk<BlockedCallDao>(relaxed = true)

    @Test
    fun `state follows a protection toggle and a newly blocked call`() = runTest {
        val isActive = MutableStateFlow(true)
        val blockedToday = MutableStateFlow(1)
        every { prefs.isActive } returns isActive
        every { prefs.blockingMode } returns flowOf(BlockingMode.UNKNOWN_CALLERS)
        every { blockedCallDao.getBlockedCountSince(any()) } returns blockedToday

        WidgetDataHelper.observeState(prefs, blockedCallDao).test {
            assertThat(awaitItem()).isEqualTo(WidgetState(true, BlockingMode.UNKNOWN_CALLERS, 1))

            isActive.value = false
            assertThat(awaitItem()).isEqualTo(WidgetState(false, BlockingMode.UNKNOWN_CALLERS, 1))

            blockedToday.value = 2
            assertThat(awaitItem()).isEqualTo(WidgetState(false, BlockingMode.UNKNOWN_CALLERS, 2))
        }
    }
}
