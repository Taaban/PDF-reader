package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.folioPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "folio_reader_prefs"
)

data class ReaderPreferences(
    val themeMode: AppThemeMode = AppThemeMode.MONO_LIGHT,
    val defaultReaderMode: ReaderMode = ReaderMode.PAGE,
    val pageColorFilter: PageColorFilterMode = PageColorFilterMode.NORMAL,
    val reflowFont: ReflowFontChoice = ReflowFontChoice.SERIF,
    val reflowFontSizeSp: Float = 18f,
    val reflowLineHeightMultiplier: Float = 1.6f,
    val reflowMarginWidth: ReflowMarginWidth = ReflowMarginWidth.STANDARD,
    val reflowSurfaceTint: ReflowSurfaceTint = ReflowSurfaceTint.AUTO,
    val dailyPageGoal: Int = 20,
    val continuousVerticalScroll: Boolean = false,
    val scanZoomLevel: Float = 1.55f,
    val focusZoomBlurUpcoming: Boolean = true,
    val focusZoomLineCount: Int = 3,
    val hasSeenFocusZoomGuide: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_READER_MODE = stringPreferencesKey("default_reader_mode")
        val PAGE_COLOR_FILTER = stringPreferencesKey("page_color_filter")
        val REFLOW_FONT = stringPreferencesKey("reflow_font")
        val REFLOW_FONT_SIZE = floatPreferencesKey("reflow_font_size")
        val REFLOW_LINE_HEIGHT = floatPreferencesKey("reflow_line_height")
        val REFLOW_MARGIN = stringPreferencesKey("reflow_margin")
        val REFLOW_SURFACE_TINT = stringPreferencesKey("reflow_surface_tint")
        val DAILY_PAGE_GOAL = intPreferencesKey("daily_page_goal")
        val CONTINUOUS_VERTICAL = booleanPreferencesKey("continuous_vertical")
        val SCAN_ZOOM_LEVEL = floatPreferencesKey("scan_zoom_level")
        val FOCUS_ZOOM_BLUR_UPCOMING = booleanPreferencesKey("focus_zoom_blur_upcoming")
        val FOCUS_ZOOM_LINE_COUNT = intPreferencesKey("focus_zoom_line_count")
        val HAS_SEEN_FOCUS_ZOOM_GUIDE = booleanPreferencesKey("has_seen_focus_zoom_guide")
    }

    val preferencesFlow: Flow<ReaderPreferences> = context.folioPreferencesDataStore.data.map { prefs ->
        ReaderPreferences(
            themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(AppThemeMode.MONO_LIGHT),
            defaultReaderMode = prefs[Keys.DEFAULT_READER_MODE].toEnumOrDefault(ReaderMode.PAGE),
            pageColorFilter = prefs[Keys.PAGE_COLOR_FILTER].toEnumOrDefault(PageColorFilterMode.NORMAL),
            reflowFont = prefs[Keys.REFLOW_FONT].toEnumOrDefault(ReflowFontChoice.SERIF),
            reflowFontSizeSp = (prefs[Keys.REFLOW_FONT_SIZE] ?: 18f).coerceIn(14f, 26f),
            reflowLineHeightMultiplier = (prefs[Keys.REFLOW_LINE_HEIGHT] ?: 1.6f).coerceIn(1.3f, 2.0f),
            reflowMarginWidth = prefs[Keys.REFLOW_MARGIN].toEnumOrDefault(ReflowMarginWidth.STANDARD),
            reflowSurfaceTint = prefs[Keys.REFLOW_SURFACE_TINT].toEnumOrDefault(ReflowSurfaceTint.AUTO),
            dailyPageGoal = (prefs[Keys.DAILY_PAGE_GOAL] ?: 20).coerceIn(1, 300),
            continuousVerticalScroll = prefs[Keys.CONTINUOUS_VERTICAL] ?: false,
            scanZoomLevel = (prefs[Keys.SCAN_ZOOM_LEVEL] ?: 1.55f).coerceIn(1.0f, 2.6f),
            focusZoomBlurUpcoming = prefs[Keys.FOCUS_ZOOM_BLUR_UPCOMING] ?: true,
            focusZoomLineCount = (prefs[Keys.FOCUS_ZOOM_LINE_COUNT] ?: 3).coerceIn(1, 5),
            hasSeenFocusZoomGuide = prefs[Keys.HAS_SEEN_FOCUS_ZOOM_GUIDE] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.folioPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultReaderMode(mode: ReaderMode) {
        context.folioPreferencesDataStore.edit { it[Keys.DEFAULT_READER_MODE] = mode.name }
    }

    suspend fun setPageColorFilter(filter: PageColorFilterMode) {
        context.folioPreferencesDataStore.edit { it[Keys.PAGE_COLOR_FILTER] = filter.name }
    }

    suspend fun setReflowFont(font: ReflowFontChoice) {
        context.folioPreferencesDataStore.edit { it[Keys.REFLOW_FONT] = font.name }
    }

    suspend fun setReflowFontSize(sizeSp: Float) {
        context.folioPreferencesDataStore.edit { it[Keys.REFLOW_FONT_SIZE] = sizeSp.coerceIn(14f, 26f) }
    }

    suspend fun setReflowLineHeight(multiplier: Float) {
        context.folioPreferencesDataStore.edit { it[Keys.REFLOW_LINE_HEIGHT] = multiplier.coerceIn(1.3f, 2.0f) }
    }

    suspend fun setReflowMarginWidth(margin: ReflowMarginWidth) {
        context.folioPreferencesDataStore.edit { it[Keys.REFLOW_MARGIN] = margin.name }
    }

    suspend fun setReflowSurfaceTint(tint: ReflowSurfaceTint) {
        context.folioPreferencesDataStore.edit { it[Keys.REFLOW_SURFACE_TINT] = tint.name }
    }

    suspend fun setDailyPageGoal(pages: Int) {
        context.folioPreferencesDataStore.edit { it[Keys.DAILY_PAGE_GOAL] = pages.coerceIn(1, 300) }
    }

    suspend fun setContinuousVertical(enabled: Boolean) {
        context.folioPreferencesDataStore.edit { it[Keys.CONTINUOUS_VERTICAL] = enabled }
    }

    suspend fun setScanZoomLevel(zoom: Float) {
        context.folioPreferencesDataStore.edit { it[Keys.SCAN_ZOOM_LEVEL] = zoom.coerceIn(1.0f, 2.6f) }
    }

    suspend fun setFocusZoomBlurUpcoming(enabled: Boolean) {
        context.folioPreferencesDataStore.edit { it[Keys.FOCUS_ZOOM_BLUR_UPCOMING] = enabled }
    }

    suspend fun setFocusZoomLineCount(count: Int) {
        context.folioPreferencesDataStore.edit { it[Keys.FOCUS_ZOOM_LINE_COUNT] = count.coerceIn(1, 5) }
    }

    suspend fun setHasSeenFocusZoomGuide(seen: Boolean) {
        context.folioPreferencesDataStore.edit { it[Keys.HAS_SEEN_FOCUS_ZOOM_GUIDE] = seen }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        return this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
    }
}
