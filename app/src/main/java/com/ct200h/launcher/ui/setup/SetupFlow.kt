package com.ct200h.launcher.ui.setup

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.ct200h.launcher.apps.AppEntry
import com.ct200h.launcher.launch.Slot
import com.ct200h.launcher.ui.home.plainClick
import com.ct200h.launcher.ui.settings.AppPicker
import com.ct200h.launcher.ui.settings.pickerTitle
import com.ct200h.launcher.ui.theme.Label
import com.ct200h.launcher.ui.theme.Palette
import com.ct200h.launcher.ui.theme.textStyle
import com.ct200h.launcher.ui.theme.u

/** What the setup steps can ask the rest of the app to do. */
class SetupActions(
    val openHomeSettings: () -> Boolean,
    val requestLocation: () -> Unit,
    val openMediaAccess: () -> Boolean,
    val assign: (Slot, String) -> Unit,
    val savePlace: (isHome: Boolean, address: String) -> Unit,
)

private data class Copy(val heading: String, val body: String, val action: String)

private fun copyFor(step: SetupStep) = when (step) {
    SetupStep.HOME_SCREEN -> Copy(
        "Make this your home screen",
        "Choose CT200h when the screen asks which home app to use.",
        "Open home settings",
    )
    SetupStep.LOCATION -> Copy(
        "Show the car on the map", "Allow location so the map can follow you.", "Allow location",
    )
    SetupStep.NOW_PLAYING -> Copy(
        "Show what is playing",
        "Allow notification access so the music card can show the current song.",
        "Open access settings",
    )
    SetupStep.PHONE_APP -> Copy(
        "Choose your phone app", "Pick the app this screen uses for Bluetooth calls.", "Choose app",
    )
    SetupStep.CAMERA_APP -> Copy(
        "Choose your camera app", "Pick the app that shows the cameras.", "Choose app",
    )
    SetupStep.PLACES -> Copy(
        "Where are home and work",
        "Add them now for one tap navigation, or later in settings.",
        "Finish",
    )
}

/**
 * First run walkthrough. Every step can be skipped.
 * @param resumes changes each time the app comes back to the front, which is how a step
 *   that sent the owner to a system screen knows to move on.
 */
@Composable
fun SetupFlow(
    resumes: Int,
    apps: List<AppEntry>,
    iconFor: (String) -> Drawable?,
    actions: SetupActions,
    onFinished: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(nextStep(null)!!) }
    var awaitingReturn by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Slot?>(null) }
    var home by rememberSaveable { mutableStateOf("") }
    var work by rememberSaveable { mutableStateOf("") }

    fun advance() {
        awaitingReturn = false
        val next = nextStep(step)
        if (next == null) onFinished() else step = next
    }

    LaunchedEffect(resumes) { if (awaitingReturn) advance() }

    fun act() {
        when (step) {
            SetupStep.HOME_SCREEN -> if (actions.openHomeSettings()) awaitingReturn = true else advance()
            SetupStep.LOCATION -> { awaitingReturn = true; actions.requestLocation() }
            SetupStep.NOW_PLAYING -> if (actions.openMediaAccess()) awaitingReturn = true else advance()
            SetupStep.PHONE_APP -> picking = Slot.PHONE
            SetupStep.CAMERA_APP -> picking = Slot.CAMERA
            SetupStep.PLACES -> {
                if (home.isNotBlank()) actions.savePlace(true, home)
                if (work.isNotBlank()) actions.savePlace(false, work)
                advance()
            }
        }
    }

    val copy = copyFor(step)
    Box(Modifier.fillMaxSize().background(Palette.Background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = u(7f), end = u(7f), top = u(3f), bottom = u(3f)),
            verticalArrangement = Arrangement.Center,
        ) {
            Label(copy.heading, 3.4f, Palette.TextPrimary, FontWeight.Medium)
            Spacer(Modifier.height(u(1.2f)))
            Label(copy.body, 1.8f, Palette.TextSecondary, maxLines = 2)
            if (step == SetupStep.PLACES) {
                Spacer(Modifier.height(u(2.4f)))
                AddressField("Home", home) { home = it }
                Spacer(Modifier.height(u(1.2f)))
                AddressField("Work", work) { work = it }
            }
            Spacer(Modifier.height(u(3.4f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.heightIn(min = u(6f))
                        .clip(RoundedCornerShape(u(1.5f)))
                        .background(Palette.RailActive)
                        .plainClick(copy.action) { act() }
                        .padding(horizontal = u(3f)),
                    contentAlignment = Alignment.Center,
                ) { Label(copy.action, 1.9f, Palette.TextPrimary, FontWeight.Medium) }
                if (step != SetupStep.PLACES) {
                    Box(
                        Modifier.heightIn(min = u(6f)).plainClick("Skip") { advance() }
                            .padding(horizontal = u(3f)),
                        contentAlignment = Alignment.Center,
                    ) { Label("Skip", 1.9f, Palette.TextSecondary) }
                }
            }
        }
        picking?.let { slot ->
            Box(Modifier.fillMaxSize().padding(u(2.6f))) {
                AppPicker(
                    title = pickerTitle(slot),
                    apps = apps,
                    iconFor = iconFor,
                    onPick = { pkg -> actions.assign(slot, pkg); picking = null; advance() },
                    onDismiss = { picking = null },
                )
            }
        }
    }
}

@Composable
private fun AddressField(label: String, value: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(label, 1.7f, Palette.TextPrimary, modifier = Modifier.width(u(8f)))
        Box(
            Modifier.width(u(50f))
                .clip(RoundedCornerShape(u(1.2f)))
                .background(Palette.Card)
                .padding(horizontal = u(1.6f), vertical = u(1.5f)),
        ) {
            if (value.isEmpty()) Label("Street and number, city", 1.6f, Palette.TextSecondary)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = textStyle(1.6f, Palette.TextPrimary),
                cursorBrush = SolidColor(Palette.TextPrimary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done,
                ),
                modifier = Modifier.width(u(47f)),
            )
        }
    }
}
