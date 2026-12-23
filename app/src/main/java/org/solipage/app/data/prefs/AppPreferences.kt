package org.solipage.app.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.solipage.app.data.epub.EpubFontOption
import org.solipage.app.data.epub.EpubTextAlignOption
import org.solipage.app.data.epub.EpubTypographySettings
import org.solipage.app.data.pdf.PdfAppearanceTheme
import org.solipage.app.data.pdf.ReaderScrollMode
import org.solipage.app.data.reader.PageTurnDuration
import org.solipage.app.domain.AccentColor
import org.solipage.app.domain.AnimationPreference
import org.solipage.app.domain.InterfaceDensity
import org.solipage.app.domain.InterfaceFont
import org.solipage.app.domain.LibraryViewMode
import org.solipage.app.domain.PageTransitionStyle
import org.solipage.app.domain.ReaderOrientation
import org.solipage.app.domain.ReaderSurfaceTone
import org.solipage.app.domain.ThemeMode

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AccentColor = AccentColor.SAGE,
    val interfaceFont: InterfaceFont = InterfaceFont.SYSTEM,
    val animationPreference: AnimationPreference = AnimationPreference.FULL,
    val hapticsEnabled: Boolean = true,
    val interfaceDensity: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    val forceReducedMotion: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.GRID,
    val pageTransitionStyle: PageTransitionStyle = PageTransitionStyle.SLIDE,
    val pageTurnDuration: PageTurnDuration = PageTurnDuration.NORMAL,
    val readerScrollMode: ReaderScrollMode = ReaderScrollMode.HORIZONTAL,
    val pdfAppearanceTheme: PdfAppearanceTheme = PdfAppearanceTheme.ORIGINAL,
    val readerSurfaceTone: ReaderSurfaceTone = ReaderSurfaceTone.PAPER,
    val readerOrientation: ReaderOrientation = ReaderOrientation.AUTO,
    val volumeKeyNavigation: Boolean = false,
    val autoHideReaderControls: Boolean = true,
    val showReaderPageNumber: Boolean = true,
    val showReaderClock: Boolean = true,
    val showReaderBattery: Boolean = true,
    val keepScreenOnWhileReading: Boolean = false,
    val epubTypography: EpubTypographySettings = EpubTypographySettings()
) {
    val showReaderStatusIndicators: Boolean
        get() = showReaderClock || showReaderBattery
}

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<UserPreferences> = _state.asStateFlow()

    private fun load(): UserPreferences {
        val legacyReduced = prefs.getBoolean(KEY_REDUCED_MOTION, false)
        val storedAnim = prefs.getString(KEY_ANIMATION_PREF, null)
        val animPref = resolveAnimationPreference(storedAnim, legacyReduced)
        val legacyStatus = prefs.getBoolean(KEY_SHOW_STATUS, true)
        return UserPreferences(
            themeMode = enumOrDefault(prefs.getString(KEY_THEME_MODE, null), ThemeMode.SYSTEM),
            accentColor = enumOrDefault(prefs.getString(KEY_ACCENT_COLOR, null), AccentColor.SAGE),
            interfaceFont = enumOrDefault(prefs.getString(KEY_INTERFACE_FONT, null), InterfaceFont.SYSTEM),
            animationPreference = animPref,
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, true),
            interfaceDensity = enumOrDefault(prefs.getString(KEY_INTERFACE_DENSITY, null), InterfaceDensity.COMFORTABLE),
            forceReducedMotion = reducedMotionFlagFor(animPref),
            libraryViewMode = enumOrDefault(prefs.getString(KEY_LIBRARY_VIEW, null), LibraryViewMode.GRID),
            pageTransitionStyle = enumOrDefault(prefs.getString(KEY_PAGE_TRANSITION, null), PageTransitionStyle.SLIDE),
            pageTurnDuration = enumOrDefault(prefs.getString(KEY_PAGE_TURN_DURATION, null), PageTurnDuration.NORMAL),
            readerScrollMode = enumOrDefault(prefs.getString(KEY_READER_SCROLL_MODE, null), ReaderScrollMode.HORIZONTAL),
            pdfAppearanceTheme = enumOrDefault(prefs.getString(KEY_PDF_APPEARANCE, null), PdfAppearanceTheme.ORIGINAL),
            readerSurfaceTone = enumOrDefault(prefs.getString(KEY_READER_TONE, null), ReaderSurfaceTone.PAPER),
            readerOrientation = enumOrDefault(prefs.getString(KEY_READER_ORIENTATION, null), ReaderOrientation.AUTO),
            volumeKeyNavigation = prefs.getBoolean(KEY_VOLUME_KEY_NAV, false),
            autoHideReaderControls = prefs.getBoolean(KEY_AUTO_HIDE_CONTROLS, true),
            showReaderPageNumber = prefs.getBoolean(KEY_SHOW_PAGE_NUM, true),
            showReaderClock = if (prefs.contains(KEY_SHOW_CLOCK)) prefs.getBoolean(KEY_SHOW_CLOCK, true) else legacyStatus,
            showReaderBattery = if (prefs.contains(KEY_SHOW_BATTERY)) prefs.getBoolean(KEY_SHOW_BATTERY, true) else legacyStatus,
            keepScreenOnWhileReading = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            epubTypography = EpubTypographySettings(
                publisherStyles = prefs.getBoolean(KEY_EPUB_PUBLISHER_STYLES, true),
                fontOption = enumOrDefault(prefs.getString(KEY_EPUB_FONT, null), EpubFontOption.PUBLISHER),
                fontSizeScale = prefs.getFloat(KEY_EPUB_FONT_SIZE, 1.0f).toDouble(),
                lineHeight = prefs.getFloat(KEY_EPUB_LINE_HEIGHT, 1.4f).toDouble(),
                paragraphSpacing = prefs.getFloat(KEY_EPUB_PARAGRAPH_SPACING, 0.5f).toDouble(),
                pageMargins = prefs.getFloat(KEY_EPUB_PAGE_MARGINS, 1.2f).toDouble(),
                textAlign = enumOrDefault(prefs.getString(KEY_EPUB_TEXT_ALIGN, null), EpubTextAlignOption.DEFAULT)
            ).sanitized()
        )
    }

    fun updateThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun updateAccentColor(color: AccentColor) {
        prefs.edit().putString(KEY_ACCENT_COLOR, color.name).apply()
        _state.value = _state.value.copy(accentColor = color)
    }

    fun updateInterfaceFont(font: InterfaceFont) {
        prefs.edit().putString(KEY_INTERFACE_FONT, font.name).apply()
        _state.value = _state.value.copy(interfaceFont = font)
    }

    fun updateAnimationPreference(pref: AnimationPreference) {
        val reducedFlag = reducedMotionFlagFor(pref)
        prefs.edit()
            .putString(KEY_ANIMATION_PREF, pref.name)
            .putBoolean(KEY_REDUCED_MOTION, reducedFlag)
            .apply()
        _state.value = applyAnimationPreferenceState(_state.value, pref)
    }

    fun updateHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        _state.value = _state.value.copy(hapticsEnabled = enabled)
    }

    fun updateInterfaceDensity(density: InterfaceDensity) {
        prefs.edit().putString(KEY_INTERFACE_DENSITY, density.name).apply()
        _state.value = _state.value.copy(interfaceDensity = density)
    }

    fun updateForceReducedMotion(enabled: Boolean) {
        updateAnimationPreference(if (enabled) AnimationPreference.OFF else AnimationPreference.FULL)
    }

    fun updateLibraryViewMode(mode: LibraryViewMode) {
        prefs.edit().putString(KEY_LIBRARY_VIEW, mode.name).apply()
        _state.value = _state.value.copy(libraryViewMode = mode)
    }

    fun updatePageTransitionStyle(style: PageTransitionStyle) {
        prefs.edit().putString(KEY_PAGE_TRANSITION, style.name).apply()
        _state.value = _state.value.copy(pageTransitionStyle = style)
    }

    fun updatePageTurnDuration(duration: PageTurnDuration) {
        prefs.edit().putString(KEY_PAGE_TURN_DURATION, duration.name).apply()
        _state.value = _state.value.copy(pageTurnDuration = duration)
    }

    fun updateReaderScrollMode(mode: ReaderScrollMode) {
        prefs.edit().putString(KEY_READER_SCROLL_MODE, mode.name).apply()
        _state.value = _state.value.copy(readerScrollMode = mode)
    }

    fun updatePdfAppearanceTheme(theme: PdfAppearanceTheme) {
        prefs.edit().putString(KEY_PDF_APPEARANCE, theme.name).apply()
        _state.value = _state.value.copy(pdfAppearanceTheme = theme)
    }

    fun updateReaderSurfaceTone(tone: ReaderSurfaceTone) {
        prefs.edit().putString(KEY_READER_TONE, tone.name).apply()
        _state.value = _state.value.copy(readerSurfaceTone = tone)
    }

    fun updateShowReaderPageNumber(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_PAGE_NUM, show).apply()
        _state.value = _state.value.copy(showReaderPageNumber = show)
    }

    fun updateShowReaderStatusIndicators(show: Boolean) {
        prefs.edit()
            .putBoolean(KEY_SHOW_STATUS, show)
            .putBoolean(KEY_SHOW_CLOCK, show)
            .putBoolean(KEY_SHOW_BATTERY, show)
            .apply()
        _state.value = _state.value.copy(showReaderClock = show, showReaderBattery = show)
    }

    fun updateShowReaderClock(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CLOCK, show).apply()
        _state.value = _state.value.copy(showReaderClock = show)
    }

    fun updateShowReaderBattery(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_BATTERY, show).apply()
        _state.value = _state.value.copy(showReaderBattery = show)
    }

    fun updateReaderOrientation(orientation: ReaderOrientation) {
        prefs.edit().putString(KEY_READER_ORIENTATION, orientation.name).apply()
        _state.value = _state.value.copy(readerOrientation = orientation)
    }

    fun updateVolumeKeyNavigation(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOLUME_KEY_NAV, enabled).apply()
        _state.value = _state.value.copy(volumeKeyNavigation = enabled)
    }

    fun updateAutoHideReaderControls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_HIDE_CONTROLS, enabled).apply()
        _state.value = _state.value.copy(autoHideReaderControls = enabled)
    }

    fun applyUserPreferences(updated: UserPreferences) {
        val cleanEpub = updated.epubTypography.sanitized()
        prefs.edit()
            .putString(KEY_PDF_APPEARANCE, updated.pdfAppearanceTheme.name)
            .putString(KEY_READER_TONE, updated.readerSurfaceTone.name)
            .putString(KEY_READER_SCROLL_MODE, updated.readerScrollMode.name)
            .putString(KEY_PAGE_TRANSITION, updated.pageTransitionStyle.name)
            .putBoolean(KEY_EPUB_PUBLISHER_STYLES, cleanEpub.publisherStyles)
            .putString(KEY_EPUB_FONT, cleanEpub.fontOption.name)
            .putFloat(KEY_EPUB_FONT_SIZE, cleanEpub.fontSizeScale.toFloat())
            .putFloat(KEY_EPUB_LINE_HEIGHT, cleanEpub.lineHeight.toFloat())
            .putFloat(KEY_EPUB_PARAGRAPH_SPACING, cleanEpub.paragraphSpacing.toFloat())
            .putFloat(KEY_EPUB_PAGE_MARGINS, cleanEpub.pageMargins.toFloat())
            .putString(KEY_EPUB_TEXT_ALIGN, cleanEpub.textAlign.name)
            .apply()
        _state.value = updated.copy(epubTypography = cleanEpub)
    }

    fun updateKeepScreenOnWhileReading(keepOn: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, keepOn).apply()
        _state.value = _state.value.copy(keepScreenOnWhileReading = keepOn)
    }

    fun updateEpubTypography(settings: EpubTypographySettings) {
        val clean = settings.sanitized()
        prefs.edit()
            .putBoolean(KEY_EPUB_PUBLISHER_STYLES, clean.publisherStyles)
            .putString(KEY_EPUB_FONT, clean.fontOption.name)
            .putFloat(KEY_EPUB_FONT_SIZE, clean.fontSizeScale.toFloat())
            .putFloat(KEY_EPUB_LINE_HEIGHT, clean.lineHeight.toFloat())
            .putFloat(KEY_EPUB_PARAGRAPH_SPACING, clean.paragraphSpacing.toFloat())
            .putFloat(KEY_EPUB_PAGE_MARGINS, clean.pageMargins.toFloat())
            .putString(KEY_EPUB_TEXT_ALIGN, clean.textAlign.name)
            .apply()
        _state.value = _state.value.copy(epubTypography = clean)
    }

    companion object {
        private const val PREFS_NAME = "solipage_preferences"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_INTERFACE_FONT = "interface_font"
        private const val KEY_ANIMATION_PREF = "animation_preference"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_INTERFACE_DENSITY = "interface_density"
        private const val KEY_REDUCED_MOTION = "force_reduced_motion"
        private const val KEY_LIBRARY_VIEW = "library_view_mode"
        private const val KEY_PAGE_TRANSITION = "page_transition_style"
        private const val KEY_PAGE_TURN_DURATION = "page_turn_duration"
        private const val KEY_READER_SCROLL_MODE = "reader_scroll_mode"
        private const val KEY_PDF_APPEARANCE = "pdf_appearance_theme"
        private const val KEY_READER_TONE = "reader_surface_tone"
        private const val KEY_READER_ORIENTATION = "reader_orientation"
        private const val KEY_VOLUME_KEY_NAV = "volume_key_navigation"
        private const val KEY_AUTO_HIDE_CONTROLS = "auto_hide_reader_controls"
        private const val KEY_SHOW_PAGE_NUM = "show_reader_page_number"
        private const val KEY_SHOW_STATUS = "show_reader_status_indicators"
        private const val KEY_SHOW_CLOCK = "show_reader_clock"
        private const val KEY_SHOW_BATTERY = "show_reader_battery"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on_reading"
        private const val KEY_EPUB_PUBLISHER_STYLES = "epub_publisher_styles"
        private const val KEY_EPUB_FONT = "epub_font_option"
        private const val KEY_EPUB_FONT_SIZE = "epub_font_size_scale"
        private const val KEY_EPUB_LINE_HEIGHT = "epub_line_height"
        private const val KEY_EPUB_PARAGRAPH_SPACING = "epub_paragraph_spacing"
        private const val KEY_EPUB_PAGE_MARGINS = "epub_page_margins"
        private const val KEY_EPUB_TEXT_ALIGN = "epub_text_align"

        internal fun <T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
            if (raw.isNullOrBlank()) return fallback
            return runCatching { java.lang.Enum.valueOf(fallback.declaringJavaClass, raw) }
                .getOrDefault(fallback)
        }

        internal fun resolveAnimationPreference(
            storedAnim: String?,
            legacyReduced: Boolean
        ): AnimationPreference = when {
            storedAnim != null -> enumOrDefault(storedAnim, AnimationPreference.FULL)
            legacyReduced -> AnimationPreference.OFF
            else -> AnimationPreference.FULL
        }

        internal fun reducedMotionFlagFor(pref: AnimationPreference): Boolean =
            pref == AnimationPreference.OFF

        internal fun applyAnimationPreferenceState(
            current: UserPreferences,
            pref: AnimationPreference
        ): UserPreferences = current.copy(
            animationPreference = pref,
            forceReducedMotion = reducedMotionFlagFor(pref)
        )
    }
}
