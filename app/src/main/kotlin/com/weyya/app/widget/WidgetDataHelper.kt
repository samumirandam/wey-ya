package com.weyya.app.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.weyya.app.data.db.dao.BlockedCallDao
import com.weyya.app.data.prefs.UserPreferences
import com.weyya.app.domain.model.BlockingMode
import com.weyya.app.util.TimeUtils
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

data class WidgetState(
    val isActive: Boolean,
    val mode: BlockingMode,
    val blockedToday: Int,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun userPreferences(): UserPreferences
    fun blockedCallDao(): BlockedCallDao
}

object WidgetDataHelper {

    private fun entryPoint(context: Context): WidgetEntryPoint =
        EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)

    fun observeState(context: Context): Flow<WidgetState> {
        val ep = entryPoint(context)
        return observeState(ep.userPreferences(), ep.blockedCallDao())
    }

    fun observeState(prefs: UserPreferences, blockedCallDao: BlockedCallDao): Flow<WidgetState> = combine(
        prefs.isActive,
        prefs.blockingMode,
        blockedCallDao.getBlockedCountSince(TimeUtils.todayStartMillis()),
        ::WidgetState,
    )

    suspend fun toggle(context: Context) {
        val prefs = entryPoint(context).userPreferences()
        val current = prefs.isActive.first()
        prefs.setActive(!current)
    }

}
