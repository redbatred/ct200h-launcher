package com.ct200h.launcher.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.ct200h.launcher.car.Plug
import com.ct200h.launcher.data.Settings
import com.ct200h.launcher.launch.Slot
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.textStyle
import com.ct200h.launcher.ui.theme.u

/** What the settings screen can ask the rest of the app to do. */
class SettingsActions(
    val pickSlot: (Slot) -> Unit,
    val savePlace: (isHome: Boolean, address: String) -> Unit,
    val unhide: (String) -> Unit,
    val openMediaAccess: () -> Boolean,
    val requestLocation: () -> Unit,
    val openHomeSettings: () -> Boolean,
    val openAndroidSettings: () -> Boolean,
    val pairedPlugs: () -> List<Plug>,
    val bluetoothAllowed: () -> Boolean,
    val requestBluetooth: () -> Unit,
    val choosePlug: (Plug) -> Unit,
    val openBluetoothSettings: () -> Boolean,
    val setNightDim: (Boolean) -> Unit = {},
    val setSpeedLimit: (Boolean) -> Unit = {},
    val setLouderAtSpeed: (Boolean) -> Unit = {},
    val setTouchSound: (Boolean) -> Unit = {},
    val setDriveTimes: (Boolean) -> Unit = {},
    val setDue: (com.ct200h.launcher.car.Reminder, java.time.YearMonth?) -> Unit = { _, _ -> },
)

private const val MISSING = "This unit does not offer this setting"

/**
 * @param focusAddress true opens straight into editing the home address, false the work
 *   address, null neither.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    labelFor: (String) -> String?,
    mediaAccess: Boolean,
    locationAllowed: Boolean,
    resumes: Int,
    version: String,
    focusAddress: Boolean?,
    actions: SettingsActions,
    notOnMap: Set<String> = emptySet(),
) {
    var editing by remember(focusAddress) { mutableStateOf(focusAddress) }
    var notice by remember { mutableStateOf<String?>(null) }
    val places = remember { BringIntoViewRequester() }
    LaunchedEffect(focusAddress) { if (focusAddress != null) places.bringIntoView() }

    fun appName(slot: Slot): String =
        settings.slots[slot]?.let { labelFor(it) } ?: "Not chosen"

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = u(1.2f))) {
        Heading("Buttons", first = true)
        Row_("Music app", appName(Slot.MUSIC)) { actions.pickSlot(Slot.MUSIC) }
        Row_("Phone app", appName(Slot.PHONE)) { actions.pickSlot(Slot.PHONE) }
        Row_("Camera app", appName(Slot.CAMERA)) { actions.pickSlot(Slot.CAMERA) }
        Row_("Navigation app", appName(Slot.NAV)) { actions.pickSlot(Slot.NAV) }

        Column(Modifier.bringIntoViewRequester(places)) {
            Heading("Places")
            AddressRow("Home address", settings.home.address, editing == true,
                onEdit = { editing = true },
                onSave = { actions.savePlace(true, it); editing = null })
            AddressRow("Work address", settings.work.address, editing == false,
                onEdit = { editing = false },
                onSave = { actions.savePlace(false, it); editing = null })
            Row_("Show drive times to Home and Work", if (settings.driveTimes) "On" else "Off") { actions.setDriveTimes(!settings.driveTimes) }
            if (!settings.driveTimes) Label(
                "Off by default: it sends the two addresses and the car's rough position to OpenStreetMap's public services.",
                1.35f, Palette.TextSoft, modifier = Modifier.padding(top = u(0.8f)),
            ) else listOf(settings.home to settings.homeFound, settings.work to settings.workFound).forEach { (place, found) ->
                // which place on the map each time is measured to, so a wrong match can be seen and the address corrected
                val line = when {
                    place.address.isBlank() -> null
                    found != null -> "${place.label} is measured to: $found"
                    place.address in notOnMap -> "${place.label} was not found on the map. Try the street and number, then the town."
                    else -> null
                }
                if (line != null) Label(line, 1.35f, Palette.TextSoft, modifier = Modifier.padding(top = u(0.8f)))
            }
        }

        Heading("Car")
        var choosingPlug by remember { mutableStateOf(false) }
        Row_("OBD plug", settings.plugName ?: "Not chosen") {
            if (!actions.bluetoothAllowed()) actions.requestBluetooth() else choosingPlug = !choosingPlug
        }
        if (choosingPlug) {
            val plugs = remember(resumes) { actions.pairedPlugs() }
            plugs.forEach { plug ->
                Row_("    " + plug.name, if (plug.address == settings.plugAddress) "Chosen" else "Choose") {
                    actions.choosePlug(plug)
                    choosingPlug = false
                }
            }
            Row_(
                if (plugs.isEmpty()) "    No paired Bluetooth devices yet" else "    Pair another plug",
                "Open Bluetooth settings",
            ) { notice = if (actions.openBluetoothSettings()) null else MISSING }
        }

        Heading("Driving")
        Row_("Dim the screen at night", if (settings.nightDim) "On" else "Off") { actions.setNightDim(!settings.nightDim) }
        Divider()
        Row_("Show the speed limit", if (settings.speedLimit) "On" else "Off") { actions.setSpeedLimit(!settings.speedLimit) }
        Row_("Click when a button is touched", if (settings.touchSound) "On" else "Off") { actions.setTouchSound(!settings.touchSound) }
        Row_("Turn the music up at speed", if (settings.louderAtSpeed) "On" else "Off") { actions.setLouderAtSpeed(!settings.louderAtSpeed) }
        Heading("Reminders")
        var editingDue by remember { mutableStateOf<com.ct200h.launcher.car.Reminder?>(null) }
        var dueProblem by remember { mutableStateOf(false) }
        com.ct200h.launcher.car.Reminder.entries.forEach { kind ->
            val due = settings.reminders[kind]
            AddressRow(
                "${kind.label} due", due?.let { com.ct200h.launcher.car.dueText(it) }.orEmpty(), editingDue == kind,
                onEdit = { editingDue = kind; dueProblem = false },
                onSave = { text ->
                    val typed = com.ct200h.launcher.car.parseDue(text)
                    // an empty field clears the reminder; anything else has to be a month and a year
                    if (text.isBlank() || typed != null) { actions.setDue(kind, typed); editingDue = null; dueProblem = false } else dueProblem = true
                },
                hint = "Month and year, like 03 2027", empty = "Not set", startWith = due?.let { "%02d %d".format(it.monthValue, it.year) }.orEmpty(),
            )
        }
        if (dueProblem) Label("Type a month and a year, like 03 2027.", 1.35f, Palette.TextSoft, modifier = Modifier.padding(top = u(0.8f)))
        Heading("Hidden apps")
        if (settings.hidden.isEmpty()) {
            Row_("None", "", null)
        } else {
            settings.hidden.map { it to (labelFor(it) ?: it) }.sortedBy { it.second.lowercase() }
                .forEach { (pkg, label) -> Row_(label, "Unhide") { actions.unhide(pkg) } }
        }

        Heading("Access")
        Row_("Show what is playing", if (mediaAccess) "Allowed" else "Not allowed") {
            notice = if (actions.openMediaAccess()) null else MISSING
        }
        Row_("Location", if (locationAllowed) "Allowed" else "Not allowed") { actions.requestLocation() }
        Row_("Home screen", "Choose") {
            notice = if (actions.openHomeSettings()) null else MISSING
        }
        notice?.let {
            Label(it, 1.5f, Palette.TextSecondary, modifier = Modifier.padding(vertical = u(1.2f)))
        }

        Heading("System")
        Row_("Android settings", "Open") {
            notice = if (actions.openAndroidSettings()) null else MISSING
        }

        Heading("About")
        Row_("Version", version, null)
        Row_("Map data", "OpenFreeMap, OpenMapTiles, OpenStreetMap contributors", null)
        Spacer(Modifier.height(u(3f)))
    }
}

@Composable
private fun Heading(text: String, first: Boolean = false) {
    Label(
        text, 1.5f, Palette.TextSecondary,
        modifier = Modifier.padding(top = if (first) u(0.4f) else u(3f), bottom = u(0.6f)),
    )
}

@Composable
private fun Divider() {
    Box(
        Modifier.fillMaxWidth().height(with(LocalDensity.current) { 1.toDp() }).background(Palette.Divider)
    )
}

@Composable
private fun Row_(label: String, value: String, onClick: (() -> Unit)?) {
    val base = Modifier.fillMaxWidth().height(u(6.5f))
    Row(
        modifier = if (onClick != null) base.plainClick(label, onClick) else base,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(label, 1.7f, Palette.TextPrimary, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(u(2f)))
        Label(value, 1.5f, Palette.TextSecondary)
    }
    Divider()
}

@Composable
private fun AddressRow(
    label: String, address: String, editing: Boolean, onEdit: () -> Unit, onSave: (String) -> Unit,
    hint: String = "Street and number, city", empty: String = "Add address", startWith: String = address,
) {
    if (!editing) {
        Row_(label, address.ifBlank { empty }, onEdit)
        return
    }
    var text by remember(startWith) { mutableStateOf(startWith) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(Modifier.fillMaxWidth().heightIn(min = u(6.5f)), verticalAlignment = Alignment.CenterVertically) {
        Label(label, 1.7f, Palette.TextPrimary)
        Spacer(Modifier.width(u(2f)))
        Box(
            Modifier.weight(1f)
                .clip(RoundedCornerShape(u(1.2f)))
                .background(Palette.Card)
                .padding(horizontal = u(1.6f), vertical = u(1.3f)),
        ) {
            if (text.isEmpty()) Label(hint, 1.6f, Palette.TextSecondary)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = textStyle(1.6f, Palette.TextPrimary),
                cursorBrush = SolidColor(Palette.TextPrimary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        Spacer(Modifier.width(u(1.6f)))
        Box(
            Modifier.clip(RoundedCornerShape(u(1.2f))).background(Palette.RailActive)
                .plainClick("Save") { onSave(text) }
                .padding(horizontal = u(2.4f), vertical = u(1.6f)),
        ) { Label("Save", 1.7f, Palette.TextPrimary, FontWeight.Medium) }
    }
    Divider()
}
