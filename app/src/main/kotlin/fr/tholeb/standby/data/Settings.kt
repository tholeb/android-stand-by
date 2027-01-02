package fr.tholeb.standby.data

import android.content.Context
import androidx.core.content.edit
import fr.tholeb.standby.core.NightMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Page { Widgets, Weather, Photos, Clocks, Home }
enum class ClockStyle { Digital, Analog, Solar, Float, World }
enum class LeftWidget { Clock, Alarm, Battery }
enum class RightWidget { Month, Agenda, Media }

/** How long each slide stays. */
enum class SlideTime(val seconds: Int) { Quarter(15), Half(30), OneMinute(60), FiveMinutes(300) }

/** The colors on offer. [Custom] is [Settings.customColor], [EachStart] is drawn whenever StandBy appears. */
enum class Accent(val argb: Long?) {
    Orange(0xFFFF9F0A), Rose(0xFFFF6482), Mint(0xFF66E0C2), Blue(0xFF64B5FF), Violet(0xFFB59BFF), White(0xFFF5F5F7),
    Custom(null), EachStart(null),
}

data class Settings(
    val autoStart: Boolean = false,
    val night: NightMode = NightMode.Auto,
    val accent: Accent = Accent.Orange,
    val page: Page = Page.Widgets,
    val clock: ClockStyle = ClockStyle.Digital,
    val left: LeftWidget = LeftWidget.Clock,
    val right: RightWidget = RightWidget.Month,
    val photos: List<String> = emptyList(),
    /** The hosted Google Home widget, or null. */
    val homeWidget: Int? = null,
    /** What [Accent.Custom] stands for, kept while another accent is in use. */
    val customColor: Long = 0xFFB8F04A,
    /** From -1, dimmer, to 1, brighter. */
    val brightness: Float = 0f,
    /** Pages turned off. Never all of them: see [toggled]. */
    val hidden: Set<Page> = emptySet(),
    val slideTime: SlideTime = SlideTime.Half,
    val sunrise: Boolean = false,
) {
    /** The pages to swipe through, apart from the home page, which comes and goes. */
    val slides get() = Page.entries - Page.Home - hidden

    /** Turns [page] on or off, unless it is the last one on. */
    fun toggled(page: Page): Settings = when {
        page in hidden -> copy(hidden = hidden - page)
        slides == listOf(page) -> this
        else -> copy(hidden = hidden + page)
    }

    /**
     * The next slide of the tour: every pair of widgets, then each page that is neither [hidden] nor in [empty].
     * It stops at the home page, which is only there when it matters.
     */
    fun nextSlide(empty: Set<Page>): Settings {
        if (page == Page.Home && Page.Home !in empty) return this
        if (page == Page.Widgets && left != LeftWidget.entries.last()) return widgets(left.ordinal + 1)
        val next = (1..Page.entries.size).map { Page.entries[(page.ordinal + it) % Page.entries.size] }.find { it !in empty + hidden }
            ?: return this
        return if (next == Page.Widgets) widgets(0) else copy(page = next)
    }

    private fun widgets(pair: Int) =
        copy(page = Page.Widgets, left = LeftWidget.entries[pair], right = RightWidget.entries[pair])
}

/** The only reader and writer of the preferences file. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state = _state.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(_state.value)
        if (new == _state.value) return
        _state.value = new
        prefs.edit {
            putBoolean("autoStart", new.autoStart)
            putBoolean("sunrise", new.sunrise)
            putFloat("brightness", new.brightness)
            putStringSet("hidden", new.hidden.mapTo(mutableSetOf()) { it.name })
            listOf(new.night, new.accent, new.page, new.clock, new.left, new.right, new.slideTime).forEach {
                putString(it.declaringJavaClass.simpleName, it.name)
            }
            if (new.homeWidget == null) remove("homeWidget") else putInt("homeWidget", new.homeWidget)
            putLong("customColor", new.customColor)
            putString("photos", new.photos.joinToString("\n"))
        }
    }

    private fun load(): Settings {
        val default = Settings()
        return Settings(
            autoStart = prefs.getBoolean("autoStart", default.autoStart),
            night = stored(default.night),
            brightness = prefs.getFloat("brightness", default.brightness),
            hidden = prefs.getStringSet("hidden", null).orEmpty().let { names -> Page.entries.filterTo(mutableSetOf()) { it.name in names } },
            slideTime = stored(default.slideTime),
            sunrise = prefs.getBoolean("sunrise", default.sunrise),
            accent = stored(default.accent),
            page = stored(default.page),
            clock = stored(default.clock),
            left = stored(default.left),
            right = stored(default.right),
            photos = prefs.getString("photos", "").orEmpty().lines().filter(String::isNotEmpty),
            homeWidget = prefs.getInt("homeWidget", 0).takeIf { it != 0 },
            customColor = prefs.getLong("customColor", default.customColor),
        )
    }

    private inline fun <reified E : Enum<E>> stored(default: E): E {
        val name = prefs.getString(E::class.java.simpleName, null)
        return enumValues<E>().find { it.name == name } ?: default
    }
}
