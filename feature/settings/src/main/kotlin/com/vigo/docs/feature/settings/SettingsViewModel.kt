package com.vigo.docs.feature.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vigo.docs.domain.model.AppSettings
import com.vigo.docs.domain.model.HistoryEntry
import com.vigo.docs.domain.model.MotionPreference
import com.vigo.docs.domain.model.ThemeMode
import com.vigo.docs.domain.repository.HistoryRepository
import com.vigo.docs.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class AppLanguage(val tag: String) { SYSTEM(""), VI("vi"), EN("en") }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val history: HistoryRepository,
) : ViewModel() {

    val state: StateFlow<AppSettings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _cacheBytes = MutableStateFlow(0L)
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    val language: AppLanguage
        get() {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            return when {
                tag.startsWith("vi") -> AppLanguage.VI
                tag.startsWith("en") -> AppLanguage.EN
                else -> AppLanguage.SYSTEM
            }
        }

    init { refreshCache() }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }
    fun setMotion(pref: MotionPreference) = viewModelScope.launch { settings.setMotion(pref) }

    fun setLanguage(lang: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(
            if (lang == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(lang.tag),
        )
    }

    fun clearCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            context.cacheDir.listFiles()?.forEach { f ->
                // không xóa thư mục phiên PDF đang mở
                if (f.name != "pdf-sessions") f.deleteRecursively()
            }
        }
        refreshCache()
    }

    fun clearHistory() = viewModelScope.launch { history.clear() }

    private fun refreshCache() = viewModelScope.launch {
        _cacheBytes.value = withContext(Dispatchers.IO) { dirSize(context.cacheDir) }
    }

    private fun dirSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0L
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    history: HistoryRepository,
) : ViewModel() {
    val entries: StateFlow<List<HistoryEntry>?> = history.observe(500)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
