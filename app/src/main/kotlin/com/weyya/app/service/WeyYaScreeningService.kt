package com.weyya.app.service

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.PhoneAccount
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.weyya.app.data.contacts.ContactsResolver
import com.weyya.app.data.db.dao.BlockedCallDao
import com.weyya.app.data.db.dao.ScheduleDao
import com.weyya.app.data.db.dao.WhitelistDao
import com.weyya.app.data.db.entity.BlockedCallEntity
import com.weyya.app.data.prefs.UserPreferences
import com.weyya.app.data.telephony.SimResolver
import com.weyya.app.domain.CallAttemptTracker
import com.weyya.app.domain.CallDecisionEngine
import com.weyya.app.domain.ScheduleChecker
import com.weyya.app.domain.model.CallDecision
import com.weyya.app.widget.WeyYaWidget
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

class WeyYaScreeningService : CallScreeningService() {

    private companion object {
        const val SCREENING_TIMEOUT_MS = 4000L
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ScreeningEntryPoint {
        fun callDecisionEngine(): CallDecisionEngine
        fun callAttemptTracker(): CallAttemptTracker
        fun userPreferences(): UserPreferences
        fun contactsResolver(): ContactsResolver
        fun blockedCallDao(): BlockedCallDao
        fun scheduleDao(): ScheduleDao
        fun scheduleChecker(): ScheduleChecker
        fun whitelistDao(): WhitelistDao
        fun simResolver(): SimResolver
    }

    override fun onScreenCall(callDetails: Call.Details) {
        // handle == null covers incoming calls with hidden/private number, which must
        // still reach CallDecisionEngine — BlockingMode.ALL is expected to reject them.
        val isIncoming = callDetails.callDirection == Call.Details.DIRECTION_INCOMING
        val handle = callDetails.handle
        val isTelOrHidden = handle == null || handle.scheme == PhoneAccount.SCHEME_TEL
        if (!isIncoming || !isTelOrHidden) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ScreeningEntryPoint::class.java,
        )

        // A degenerate "tel:" URI can yield "" (empty, not null). Treat blank the same as a
        // hidden number so both follow the identical decision/record path.
        val number = callDetails.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }
        val callSimSlot = entryPoint.simResolver().resolveSlotFromCallDetails(callDetails)

        // onScreenCall is synchronous by Android design, so runBlocking here is intentional.
        // Android gives onScreenCall a limited window to respond. Cap the I/O so a slow or
        // stuck DB/contacts query can't hang screening — on timeout we fail open (allow).
        // The Room reads suspend and so are cancellable; ContactsResolver.isContact is a
        // blocking ContentResolver call, so wrap it in runInterruptible to let the timeout
        // interrupt it instead of silently ignoring the cancellation.
        val params = runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(SCREENING_TIMEOUT_MS) {
                val prefs = entryPoint.userPreferences()
                ScreeningParams(
                    isActive = prefs.isActive.first(),
                    mode = prefs.blockingMode.first(),
                    threshold = prefs.attemptThreshold.first(),
                    window = prefs.timeWindowMinutes.first(),
                    isContact = number?.let {
                        runInterruptible { entryPoint.contactsResolver().isContact(it) }
                    } ?: false,
                    isWhitelisted = number?.let { entryPoint.whitelistDao().isWhitelisted(it) } ?: false,
                    isWithinSchedule = entryPoint.scheduleChecker().isBlockingActive(
                        entryPoint.scheduleDao().getEnabledSync().map { it.toDomain() },
                        callSimSlot = callSimSlot,
                    ),
                )
            }
        }

        if (params == null) {
            Log.w("WeyYaScreening", "Screening timed out after ${SCREENING_TIMEOUT_MS}ms, allowing call")
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val (isActive, mode, threshold, window, isContact, isWhitelisted, isWithinSchedule) = params

        val decision = entryPoint.callDecisionEngine().decide(
            isActive = isActive,
            mode = mode,
            phoneNumber = number,
            isContact = isContact,
            isWhitelisted = isWhitelisted,
            attemptThreshold = threshold,
            windowMinutes = window,
            isWithinSchedule = isWithinSchedule,
        )

        val tracker = entryPoint.callAttemptTracker()
        val attemptCount = number?.let { tracker.getCount(it, window) } ?: 0

        val response = when (decision) {
            is CallDecision.Allow -> {
                if (decision.reason == "bypass" && number != null) {
                    recordCall(entryPoint.blockedCallDao(), number, attemptCount, wasAllowed = true)
                }
                CallResponse.Builder()
                    .setDisallowCall(false)
                    .setRejectCall(false)
                    .setSkipCallLog(false)
                    .setSkipNotification(false)
                    .build()
            }
            is CallDecision.Reject -> {
                recordCall(entryPoint.blockedCallDao(), number, attemptCount, wasAllowed = false)
                CallResponse.Builder()
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSkipCallLog(false)
                    .setSkipNotification(true)
                    .build()
            }
        }

        respondToCall(callDetails, response)
    }

    /** Persists a screening outcome. Failures are logged, never propagated to screening. */
    private fun recordCall(
        dao: BlockedCallDao,
        number: String?,
        attemptCount: Int,
        wasAllowed: Boolean,
    ) {
        try {
            runBlocking(Dispatchers.IO) {
                dao.insert(
                    BlockedCallEntity(
                        phoneNumber = number,
                        timestamp = System.currentTimeMillis(),
                        attemptCount = attemptCount,
                        wasEventuallyAllowed = wasAllowed,
                    ),
                )
            }
        } catch (e: Exception) {
            Log.e("WeyYaScreening", "Failed to record call", e)
        }
        // Launched, not awaited: starting the widget sessions must not delay the screening response.
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WeyYaWidget().updateAll(applicationContext)
            } catch (e: Exception) {
                Log.e("WeyYaScreening", "Failed to refresh widgets", e)
            }
        }
    }

    private data class ScreeningParams(
        val isActive: Boolean,
        val mode: com.weyya.app.domain.model.BlockingMode,
        val threshold: Int,
        val window: Int,
        val isContact: Boolean,
        val isWhitelisted: Boolean,
        val isWithinSchedule: Boolean,
    )
}
