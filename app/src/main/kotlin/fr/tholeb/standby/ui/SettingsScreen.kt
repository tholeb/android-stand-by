package fr.tholeb.standby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.tholeb.standby.R
import fr.tholeb.standby.core.NightMode
import fr.tholeb.standby.core.Update
import fr.tholeb.standby.data.Accent
import fr.tholeb.standby.data.Page
import fr.tholeb.standby.data.Settings
import fr.tholeb.standby.data.SlideTime
import kotlin.random.Random

/** What the user may grant, each for one feature. */
enum class Access(val title: Int, val hint: Int) {
    Overlay(R.string.overlay, R.string.overlay_hint),
    Battery(R.string.battery_unrestricted, R.string.battery_unrestricted_hint),
    Weather(R.string.weather, R.string.weather_hint),
    Calendar(R.string.calendar, R.string.calendar_hint),
    Notices(R.string.notices, R.string.notices_hint),
}

class SettingsActions(
    val start: () -> Unit = {},
    val change: (Settings.() -> Settings) -> Unit = {},
    val ask: (Access) -> Unit = {},
    val pickPhotos: () -> Unit = {},
    val chooseHome: () -> Unit = {},
    val checkUpdate: () -> Unit = {},
    val download: (url: String) -> Unit = {},
)

@Composable
fun SettingsScreen(
    settings: Settings,
    granted: Set<Access>,
    actions: SettingsActions,
    version: String = "",
    update: Update = Update.UpToDate,
) {
    val context = LocalContext.current
    val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialTheme(colors) {
        Surface(Modifier.fillMaxSize(), color = colors.surfaceContainer) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(16.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.app_name), Modifier.padding(start = 12.dp, top = 56.dp), style = MaterialTheme.typography.displaySmall)
                Text(stringResource(R.string.intro), Modifier.padding(horizontal = 12.dp), color = colors.onSurfaceVariant)
                Button(actions.start, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.start)) }
                if (update is Update.Available) Group { UpdateRow(update, actions.download) }
                Group {
                    SwitchRow(R.string.auto_start, R.string.auto_start_hint, settings.autoStart) { actions.change { copy(autoStart = it) } }
                    AccessRow(Access.Overlay, granted, actions)
                    AccessRow(Access.Battery, granted, actions)
                }
                Section(R.string.section_look)
                Group {
                    NightRow(settings.night) { actions.change { copy(night = it) } }
                    BrightnessRow(settings.brightness) { actions.change { copy(brightness = it) } }
                    SwitchRow(R.string.sunrise, R.string.sunrise_hint, settings.sunrise) { actions.change { copy(sunrise = it) } }
                    AccentRow(settings, actions.change)
                }
                Section(R.string.section_content)
                Group { SlidesRow(settings, actions.change) }
                Group {
                    val count = settings.photos.size
                    val photos = if (count == 0) stringResource(R.string.photos_none) else pluralStringResource(R.plurals.photos_count, count, count)
                    SettingRow(stringResource(R.string.photos), photos, Modifier.clickable(onClick = actions.pickPhotos))
                    val home = stringResource(if (settings.homeWidget == null) R.string.home_hint else R.string.home_added)
                    SettingRow(stringResource(R.string.home), home, Modifier.clickable(onClick = actions.chooseHome))
                    AccessRow(Access.Weather, granted, actions)
                    AccessRow(Access.Calendar, granted, actions)
                    AccessRow(Access.Notices, granted, actions)
                }
                if (update !is Update.Available) Group { VersionRow(version, update, actions.checkUpdate) }
            }
        }
    }
}

@Composable
private fun Section(title: Int) =
    Text(stringResource(title), Modifier.padding(start = 12.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall)

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) =
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceBright) { Column(content = content) }

@Composable
private fun SettingRow(title: String, hint: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun UpdateRow(update: Update.Available, download: (url: String) -> Unit) =
    SettingRow(stringResource(R.string.update_available, update.version), stringResource(R.string.update_hint)) {
        Button({ download(update.url) }) { Text(stringResource(R.string.update_download)) }
    }

@Composable
private fun VersionRow(version: String, update: Update, check: () -> Unit) {
    val hint = when (update) {
        Update.Checking -> R.string.update_checking
        Update.Unreachable -> R.string.update_unreachable
        else -> R.string.update_none
    }
    SettingRow(stringResource(R.string.version, version), stringResource(hint), Modifier.clickable(onClick = check))
}

@Composable
private fun SwitchRow(title: Int, hint: Int, on: Boolean, onChange: (Boolean) -> Unit) = SettingRow(
    stringResource(title),
    stringResource(hint),
    Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange),
) { Switch(on, onCheckedChange = null) }

@Composable
private fun AccessRow(access: Access, granted: Set<Access>, actions: SettingsActions) {
    val ok = access in granted
    SettingRow(
        stringResource(access.title),
        stringResource(if (ok) R.string.granted else access.hint),
        Modifier.clickable(enabled = !ok) { actions.ask(access) },
    ) { if (ok) Text("✓", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge) }
}

@Composable
private fun NightRow(selected: NightMode, onSelect: (NightMode) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.night), style = MaterialTheme.typography.bodyLarge)
        Choice(NightMode.entries, selected, NightMode::label, onSelect)
    }
}

@Composable
private fun BrightnessRow(level: Float, onChange: (Float) -> Unit) {
    val label = stringResource(R.string.brightness)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.brightness_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(level, onChange, Modifier.semantics { contentDescription = label }, valueRange = -1f..1f)
    }
}

@Composable
private fun SlidesRow(settings: Settings, change: (Settings.() -> Settings) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.slides), style = MaterialTheme.typography.bodyLarge)
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            (Page.entries - Page.Home).forEach { page ->
                FilterChip(page in settings.slides, { change { toggled(page) } }, { Text(stringResource(page.label)) })
            }
        }
        Text(stringResource(R.string.slide_time), style = MaterialTheme.typography.bodyLarge)
        Choice(SlideTime.entries, settings.slideTime, SlideTime::label) { change { copy(slideTime = it) } }
    }
}

private val Page.label
    get() = when (this) {
        Page.Widgets -> R.string.page_widgets
        Page.Weather -> R.string.weather
        Page.Photos -> R.string.photos
        Page.Clocks -> R.string.page_clocks
        Page.Home -> R.string.home
    }

private val SlideTime.label
    get() = when (this) {
        SlideTime.Quarter -> R.string.slide_time_quarter
        SlideTime.Half -> R.string.slide_time_half
        SlideTime.OneMinute -> R.string.slide_time_one
        SlideTime.FiveMinutes -> R.string.slide_time_five
    }

/** One of a few, side by side. */
@Composable
private fun <E> Choice(options: List<E>, selected: E, label: (E) -> Int, onSelect: (E) -> Unit) =
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(option == selected, { onSelect(option) }, SegmentedButtonDefaults.itemShape(i, options.size)) {
                Text(stringResource(label(option)), maxLines = 1)
            }
        }
    }

private val NightMode.label
    get() = when (this) {
        NightMode.Auto -> R.string.night_auto
        NightMode.Always -> R.string.night_always
        NightMode.Never -> R.string.night_never
    }

private val Accent.label
    get() = when (this) {
        Accent.Orange -> R.string.accent_orange
        Accent.Rose -> R.string.accent_rose
        Accent.Mint -> R.string.accent_mint
        Accent.Blue -> R.string.accent_blue
        Accent.Violet -> R.string.accent_violet
        Accent.White -> R.string.accent_white
        Accent.Custom -> R.string.accent_custom
        Accent.EachStart -> R.string.accent_each_start
    }

@Composable
private fun AccentRow(settings: Settings, change: (Settings.() -> Settings) -> Unit) {
    fun customize(color: Color) = change { copy(accent = Accent.Custom).withCustom(color) }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.accent), style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Accent.entries.filter { it.argb != null }.forEach { accent ->
                Swatch(settings.copy(accent = accent).color, stringResource(accent.label), accent == settings.accent) { change { copy(accent = accent) } }
            }
        }
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            FilterChip(
                settings.accent == Accent.Custom,
                { change { copy(accent = Accent.Custom) } },
                { Text(stringResource(Accent.Custom.label)) },
                leadingIcon = { Box(Modifier.size(18.dp).background(Color(settings.customColor), CircleShape)) },
            )
            AssistChip({ customize(randomAccent()) }, { Text(stringResource(R.string.accent_random)) })
            FilterChip(
                settings.accent == Accent.EachStart,
                { change { copy(accent = Accent.EachStart) } },
                { Text(stringResource(Accent.EachStart.label)) },
            )
        }
        if (settings.accent == Accent.Custom) ColorSliders(settings.color, ::customize)
    }
}

@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onSelect: () -> Unit) = Box(
    Modifier.size(48.dp).clip(CircleShape)
        .selectable(selected, role = Role.RadioButton, onClick = onSelect)
        .semantics { contentDescription = name }
        .border(3.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
        .padding(7.dp).background(color, CircleShape),
)

/** Stronger colors would be hard to read on black. */
private const val MAX_STRENGTH = .75f

private data class Tint(val hue: Float, val strength: Float) {
    val color get() = accentOf(hue, strength)
}

/** A [hue] in degrees, from white at no [strength] to vivid. Always fully bright, as it is shown on black. */
fun accentOf(hue: Float, strength: Float) = Color.hsv(hue, strength, 1f)

fun randomAccent() = accentOf(Random.nextFloat() * 360, MAX_STRENGTH * (.5f + Random.nextFloat() / 2))

private fun tintOf(color: Color): Tint {
    val (hue, strength) = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
    return Tint(hue, strength.coerceAtMost(MAX_STRENGTH))
}

@Composable
private fun ColorSliders(color: Color, onChange: (Color) -> Unit) {
    // The color alone is not enough: white has no hue to come back to.
    var chosen by remember { mutableStateOf(tintOf(color)) }
    val tint = chosen.takeIf { it.color == color } ?: tintOf(color)
    fun choose(new: Tint) {
        chosen = new
        onChange(new.color)
    }
    ColorSlider(R.string.accent_hue, tint.hue, 360f, List(7) { accentOf(it * 60f, MAX_STRENGTH) }) { choose(tint.copy(hue = it)) }
    ColorSlider(R.string.accent_strength, tint.strength, MAX_STRENGTH, listOf(Color.White, accentOf(tint.hue, MAX_STRENGTH))) {
        choose(tint.copy(strength = it))
    }
}

@Composable
private fun ColorSlider(name: Int, value: Float, max: Float, colors: List<Color>, onChange: (Float) -> Unit) {
    val label = stringResource(name)
    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(16.dp).background(Brush.horizontalGradient(colors), CircleShape))
        val clear = SliderDefaults.colors(activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent)
        Slider(value, onChange, Modifier.semantics { contentDescription = label }, valueRange = 0f..max, colors = clear)
    }
}
