/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.hutao.launcher.ui.control

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.hutao.launcher.R
import com.hutao.launcher.ui.components.AppDialog
import com.hutao.launcher.ui.components.MarqueeText
import com.hutao.launcher.ui.control.gamepad.SPECIAL_KEY_MOUSE_SCROLL_DOWN
import com.hutao.launcher.ui.control.gamepad.SPECIAL_KEY_MOUSE_SCROLL_UP
import com.hutao.launcher.ui.screens.main.control_editor.InfoLayoutTextItem
import com.movtery.inputmap.keycodes.ControlEventKeycode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// HuTao Tactile Cyber Deck palette (distinct dark obsidian chrome + Pyro crimson/amber caps)
private val DeckFrameColor = Color(0xFF171014)
private val DeckHeaderColor = Color(0xFF22161C)
private val DeckBorderColor = Color(0xFF4B2830)
private val KeycapDefaultColor = Color(0xFF281B21)
private val KeycapModifierColor = Color(0xFF362129)
private val KeycapPressedColor = Color(0xFFCF3F44)
private val KeycapAccentBorder = Color(0xFFF2B35C)
private val KeycapBevelBorder = Color(0xFF4E333D)
private val KeycapTextColor = Color(0xFFF7ECEF)
private val KeycapMutedText = Color(0xFFCBB5BC)

private data class KeySpec(
    val label: String,
    val code: String = "",
    val weight: Float = 1f,
    val isModifier: Boolean = false,
    val isSpacer: Boolean = false
)

private data class CyberMacroSpec(
    val comboLabel: String,
    val titleRes: Int,
    val chordKeys: List<String>
)

private val QUICK_MODIFIERS = listOf(
    KeySpec(label = "Ctrl", code = ControlEventKeycode.GLFW_KEY_LEFT_CONTROL, isModifier = true),
    KeySpec(label = "Shift", code = ControlEventKeycode.GLFW_KEY_LEFT_SHIFT, isModifier = true),
    KeySpec(label = "Alt", code = ControlEventKeycode.GLFW_KEY_LEFT_ALT, isModifier = true),
    KeySpec(label = "F3", code = ControlEventKeycode.GLFW_KEY_F3, isModifier = true),
    KeySpec(label = "Esc", code = ControlEventKeycode.GLFW_KEY_ESCAPE, isModifier = true),
    KeySpec(label = "Tab", code = ControlEventKeycode.GLFW_KEY_TAB, isModifier = true),
)

private val MINECRAFT_MACROS = listOf(
    CyberMacroSpec(
        comboLabel = "F3 + G",
        titleRes = R.string.keyboard_macro_chunk_borders,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_G)
    ),
    CyberMacroSpec(
        comboLabel = "F3 + B",
        titleRes = R.string.keyboard_macro_hitboxes,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_B)
    ),
    CyberMacroSpec(
        comboLabel = "F3 + A",
        titleRes = R.string.keyboard_macro_reload_chunks,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_A)
    ),
    CyberMacroSpec(
        comboLabel = "F3 + H",
        titleRes = R.string.keyboard_macro_tooltips,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_H)
    ),
    CyberMacroSpec(
        comboLabel = "F3 + N",
        titleRes = R.string.keyboard_macro_gamemode,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_N)
    ),
    CyberMacroSpec(
        comboLabel = "F3 + T",
        titleRes = R.string.keyboard_macro_reload_resources,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F3, ControlEventKeycode.GLFW_KEY_T)
    ),
    CyberMacroSpec(
        comboLabel = "Ctrl + Q",
        titleRes = R.string.keyboard_macro_drop_stack,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_LEFT_CONTROL, ControlEventKeycode.GLFW_KEY_Q)
    ),
    CyberMacroSpec(
        comboLabel = "F1",
        titleRes = R.string.keyboard_macro_hide_hud,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F1)
    ),
    CyberMacroSpec(
        comboLabel = "F11",
        titleRes = R.string.keyboard_macro_fullscreen,
        chordKeys = listOf(ControlEventKeycode.GLFW_KEY_F11)
    )
)

private val MAIN_LAYOUT: List<List<KeySpec>> = listOf(
    listOf(
        KeySpec("Esc", ControlEventKeycode.GLFW_KEY_ESCAPE, isModifier = true),
        KeySpec("", "", weight = 0.35f, isSpacer = true),
        KeySpec("F1", ControlEventKeycode.GLFW_KEY_F1),
        KeySpec("F2", ControlEventKeycode.GLFW_KEY_F2),
        KeySpec("F3", ControlEventKeycode.GLFW_KEY_F3, isModifier = true),
        KeySpec("F4", ControlEventKeycode.GLFW_KEY_F4),
        KeySpec("", "", weight = 0.15f, isSpacer = true),
        KeySpec("F5", ControlEventKeycode.GLFW_KEY_F5),
        KeySpec("F6", ControlEventKeycode.GLFW_KEY_F6),
        KeySpec("F7", ControlEventKeycode.GLFW_KEY_F7),
        KeySpec("F8", ControlEventKeycode.GLFW_KEY_F8),
        KeySpec("", "", weight = 0.15f, isSpacer = true),
        KeySpec("F9", ControlEventKeycode.GLFW_KEY_F9),
        KeySpec("F10", ControlEventKeycode.GLFW_KEY_F10),
        KeySpec("F11", ControlEventKeycode.GLFW_KEY_F11),
        KeySpec("F12", ControlEventKeycode.GLFW_KEY_F12)
    ),
    listOf(
        KeySpec("`", ControlEventKeycode.GLFW_KEY_GRAVE_ACCENT),
        KeySpec("1", ControlEventKeycode.GLFW_KEY_1),
        KeySpec("2", ControlEventKeycode.GLFW_KEY_2),
        KeySpec("3", ControlEventKeycode.GLFW_KEY_3),
        KeySpec("4", ControlEventKeycode.GLFW_KEY_4),
        KeySpec("5", ControlEventKeycode.GLFW_KEY_5),
        KeySpec("6", ControlEventKeycode.GLFW_KEY_6),
        KeySpec("7", ControlEventKeycode.GLFW_KEY_7),
        KeySpec("8", ControlEventKeycode.GLFW_KEY_8),
        KeySpec("9", ControlEventKeycode.GLFW_KEY_9),
        KeySpec("0", ControlEventKeycode.GLFW_KEY_0),
        KeySpec("-", ControlEventKeycode.GLFW_KEY_MINUS),
        KeySpec("=", ControlEventKeycode.GLFW_KEY_EQUAL),
        KeySpec("⌫", ControlEventKeycode.GLFW_KEY_BACKSPACE, weight = 1.6f, isModifier = true)
    ),
    listOf(
        KeySpec("Tab", ControlEventKeycode.GLFW_KEY_TAB, weight = 1.35f, isModifier = true),
        KeySpec("Q", ControlEventKeycode.GLFW_KEY_Q),
        KeySpec("W", ControlEventKeycode.GLFW_KEY_W),
        KeySpec("E", ControlEventKeycode.GLFW_KEY_E),
        KeySpec("R", ControlEventKeycode.GLFW_KEY_R),
        KeySpec("T", ControlEventKeycode.GLFW_KEY_T),
        KeySpec("Y", ControlEventKeycode.GLFW_KEY_Y),
        KeySpec("U", ControlEventKeycode.GLFW_KEY_U),
        KeySpec("I", ControlEventKeycode.GLFW_KEY_I),
        KeySpec("O", ControlEventKeycode.GLFW_KEY_O),
        KeySpec("P", ControlEventKeycode.GLFW_KEY_P),
        KeySpec("[", ControlEventKeycode.GLFW_KEY_LEFT_BRACKET),
        KeySpec("]", ControlEventKeycode.GLFW_KEY_RIGHT_BRACKET),
        KeySpec("\\", ControlEventKeycode.GLFW_KEY_BACKSLASH, weight = 1.25f)
    ),
    listOf(
        KeySpec("Caps", ControlEventKeycode.GLFW_KEY_CAPS_LOCK, weight = 1.5f, isModifier = true),
        KeySpec("A", ControlEventKeycode.GLFW_KEY_A),
        KeySpec("S", ControlEventKeycode.GLFW_KEY_S),
        KeySpec("D", ControlEventKeycode.GLFW_KEY_D),
        KeySpec("F", ControlEventKeycode.GLFW_KEY_F),
        KeySpec("G", ControlEventKeycode.GLFW_KEY_G),
        KeySpec("H", ControlEventKeycode.GLFW_KEY_H),
        KeySpec("J", ControlEventKeycode.GLFW_KEY_J),
        KeySpec("K", ControlEventKeycode.GLFW_KEY_K),
        KeySpec("L", ControlEventKeycode.GLFW_KEY_L),
        KeySpec(";", ControlEventKeycode.GLFW_KEY_SEMICOLON),
        KeySpec("'", ControlEventKeycode.GLFW_KEY_APOSTROPHE),
        KeySpec("Enter", ControlEventKeycode.GLFW_KEY_ENTER, weight = 2.0f, isModifier = true)
    ),
    listOf(
        KeySpec("L-Shift", ControlEventKeycode.GLFW_KEY_LEFT_SHIFT, weight = 2.0f, isModifier = true),
        KeySpec("Z", ControlEventKeycode.GLFW_KEY_Z),
        KeySpec("X", ControlEventKeycode.GLFW_KEY_X),
        KeySpec("C", ControlEventKeycode.GLFW_KEY_C),
        KeySpec("V", ControlEventKeycode.GLFW_KEY_V),
        KeySpec("B", ControlEventKeycode.GLFW_KEY_B),
        KeySpec("N", ControlEventKeycode.GLFW_KEY_N),
        KeySpec("M", ControlEventKeycode.GLFW_KEY_M),
        KeySpec(",", ControlEventKeycode.GLFW_KEY_COMMA),
        KeySpec(".", ControlEventKeycode.GLFW_KEY_PERIOD),
        KeySpec("/", ControlEventKeycode.GLFW_KEY_SLASH),
        KeySpec("R-Shift", ControlEventKeycode.GLFW_KEY_RIGHT_SHIFT, weight = 2.1f, isModifier = true)
    ),
    listOf(
        KeySpec("L-Ctrl", ControlEventKeycode.GLFW_KEY_LEFT_CONTROL, weight = 1.2f, isModifier = true),
        KeySpec("L-Alt", ControlEventKeycode.GLFW_KEY_LEFT_ALT, weight = 1.2f, isModifier = true),
        KeySpec("Space", ControlEventKeycode.GLFW_KEY_SPACE, weight = 6.2f),
        KeySpec("R-Alt", ControlEventKeycode.GLFW_KEY_RIGHT_ALT, weight = 1.2f, isModifier = true),
        KeySpec("R-Ctrl", ControlEventKeycode.GLFW_KEY_RIGHT_CONTROL, weight = 1.2f, isModifier = true)
    )
)

private val EDIT_LAYOUT: List<List<KeySpec>> = listOf(
    listOf(
        KeySpec("PrtSc", ControlEventKeycode.GLFW_KEY_PRINT_SCREEN),
        KeySpec("ScrLk", ControlEventKeycode.GLFW_KEY_SCROLL_LOCK),
        KeySpec("Pause", ControlEventKeycode.GLFW_KEY_PAUSE),
        KeySpec("", "", weight = 4.4f, isSpacer = true)
    ),
    listOf(
        KeySpec("Ins", ControlEventKeycode.GLFW_KEY_INSERT),
        KeySpec("Home", ControlEventKeycode.GLFW_KEY_HOME),
        KeySpec("PgUp", ControlEventKeycode.GLFW_KEY_PAGE_UP),
        KeySpec("", "", weight = 0.4f, isSpacer = true),
        KeySpec("NumLk", ControlEventKeycode.GLFW_KEY_NUM_LOCK, isModifier = true),
        KeySpec("/", ControlEventKeycode.GLFW_KEY_KP_DIVIDE),
        KeySpec("*", ControlEventKeycode.GLFW_KEY_KP_MULTIPLY),
        KeySpec("-", ControlEventKeycode.GLFW_KEY_KP_SUBTRACT)
    ),
    listOf(
        KeySpec("Del", ControlEventKeycode.GLFW_KEY_DELETE, isModifier = true),
        KeySpec("End", ControlEventKeycode.GLFW_KEY_END),
        KeySpec("PgDn", ControlEventKeycode.GLFW_KEY_PAGE_DOWN),
        KeySpec("", "", weight = 0.4f, isSpacer = true),
        KeySpec("7", ControlEventKeycode.GLFW_KEY_KP_7),
        KeySpec("8", ControlEventKeycode.GLFW_KEY_KP_8),
        KeySpec("9", ControlEventKeycode.GLFW_KEY_KP_9),
        KeySpec("+", ControlEventKeycode.GLFW_KEY_KP_ADD)
    ),
    listOf(
        KeySpec("", "", weight = 3.4f, isSpacer = true),
        KeySpec("4", ControlEventKeycode.GLFW_KEY_KP_4),
        KeySpec("5", ControlEventKeycode.GLFW_KEY_KP_5),
        KeySpec("6", ControlEventKeycode.GLFW_KEY_KP_6),
        KeySpec("", "", weight = 1f, isSpacer = true)
    ),
    listOf(
        KeySpec("", "", weight = 1f, isSpacer = true),
        KeySpec("↑", ControlEventKeycode.GLFW_KEY_UP, isModifier = true),
        KeySpec("", "", weight = 1.4f, isSpacer = true),
        KeySpec("1", ControlEventKeycode.GLFW_KEY_KP_1),
        KeySpec("2", ControlEventKeycode.GLFW_KEY_KP_2),
        KeySpec("3", ControlEventKeycode.GLFW_KEY_KP_3),
        KeySpec("KP-↵", ControlEventKeycode.GLFW_KEY_KP_ENTER, isModifier = true)
    ),
    listOf(
        KeySpec("←", ControlEventKeycode.GLFW_KEY_LEFT, isModifier = true),
        KeySpec("↓", ControlEventKeycode.GLFW_KEY_DOWN, isModifier = true),
        KeySpec("→", ControlEventKeycode.GLFW_KEY_RIGHT, isModifier = true),
        KeySpec("", "", weight = 0.4f, isSpacer = true),
        KeySpec("0", ControlEventKeycode.GLFW_KEY_KP_0, weight = 2f),
        KeySpec(".", ControlEventKeycode.GLFW_KEY_KP_DECIMAL),
        KeySpec("", "", weight = 1f, isSpacer = true)
    )
)

/**
 * HuTao Tactile Cyber Deck keyboard modal.
 * Preserves full call-site compatibility while replacing the generic Zalith tab pager
 * with a crisp zero-lag mechanical key deck, quick sticky modifiers, and F3+ debug macros.
 */
@Composable
fun Keyboard(
    onDismissRequest: () -> Unit,
    isTapMode: Boolean = false,
    onSwitch: (key: String, pressed: Boolean) -> Unit = { _, _ -> },
    onTap: (key: String) -> Unit = {}
) {
    val latchedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()
    var selectedDeck by remember { mutableIntStateOf(0) }
    val currentOnSwitch by rememberUpdatedState(onSwitch)
    val currentOnTap by rememberUpdatedState(onTap)

    val tabs = if (isTapMode) {
        listOf(
            stringResource(R.string.keyboard_tab_qwerty),
            stringResource(R.string.keyboard_tab_nav_numpad)
        )
    } else {
        listOf(
            stringResource(R.string.keyboard_tab_qwerty),
            stringResource(R.string.keyboard_tab_nav_numpad),
            stringResource(R.string.keyboard_tab_macros)
        )
    }

    CyberDeckDialogFrame(
        tabTitles = tabs,
        selectedTab = selectedDeck.coerceIn(0, tabs.lastIndex),
        onTabSelected = { selectedDeck = it },
        showQuickModifiers = true,
        isLatched = { code -> latchedKeys[code] == true },
        activeLatchCount = latchedKeys.count { it.value },
        onToggleModifier = { code ->
            if (isTapMode) {
                currentOnTap(code)
            } else {
                val next = !(latchedKeys[code] ?: false)
                if (next) latchedKeys[code] = true else latchedKeys.remove(code)
                currentOnSwitch(code, next)
            }
        },
        onReleaseAllModifiers = {
            latchedKeys.keys.toList().forEach { code ->
                currentOnSwitch(code, false)
            }
            latchedKeys.clear()
        },
        onDismissRequest = onDismissRequest
    ) { page ->
        when (page) {
            0 -> KeyGridArea(
                layout = MAIN_LAYOUT,
                isTapMode = isTapMode,
                isSelected = { code -> latchedKeys[code] == true },
                onPressChanged = { code, pressed ->
                    if (!isTapMode) {
                        if (pressed) latchedKeys[code] = true else latchedKeys.remove(code)
                        currentOnSwitch(code, pressed)
                    }
                },
                onTap = { code ->
                    currentOnTap(code)
                }
            )
            1 -> KeyGridArea(
                layout = EDIT_LAYOUT,
                isTapMode = isTapMode,
                isSelected = { code -> latchedKeys[code] == true },
                onPressChanged = { code, pressed ->
                    if (!isTapMode) {
                        if (pressed) latchedKeys[code] = true else latchedKeys.remove(code)
                        currentOnSwitch(code, pressed)
                    }
                },
                onTap = { code ->
                    currentOnTap(code)
                }
            )
            else -> CyberMacroDeck(
                onFireMacro = { macro ->
                    scope.launch {
                        macro.chordKeys.forEach { key ->
                            currentOnSwitch(key, true)
                            delay(25L)
                        }
                        delay(55L)
                        macro.chordKeys.asReversed().forEach { key ->
                            currentOnSwitch(key, false)
                            delay(20L)
                        }
                    }
                }
            )
        }
    }
}

/**
 * Gamepad key-binding keyboard modal with HuTao Cyber Deck chrome.
 */
@Composable
fun GamepadBindingKeyboard(
    selectedKeys: List<String>,
    onKeyAdd: (String) -> Unit,
    onKeyRemove: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val currentSelectedKeys by rememberUpdatedState(selectedKeys)
    val currentOnKeyAdd by rememberUpdatedState(onKeyAdd)
    val currentOnKeyRemove by rememberUpdatedState(onKeyRemove)

    var selectedDeck by remember { mutableIntStateOf(0) }
    var refreshed by remember { mutableStateOf(false) }

    fun toggleBinding(key: String) {
        if (currentSelectedKeys.contains(key)) {
            currentOnKeyRemove(key)
        } else {
            currentOnKeyAdd(key)
        }
        refreshed = !refreshed
    }

    val tabs = listOf(
        stringResource(R.string.keyboard_tab_qwerty),
        stringResource(R.string.keyboard_tab_nav_numpad),
        stringResource(R.string.keyboard_tab_mouse)
    )

    CyberDeckDialogFrame(
        tabTitles = tabs,
        selectedTab = selectedDeck,
        onTabSelected = { selectedDeck = it },
        showQuickModifiers = false,
        isLatched = { false },
        activeLatchCount = 0,
        onToggleModifier = {},
        onReleaseAllModifiers = {},
        onDismissRequest = onDismissRequest
    ) { page ->
        when (page) {
            0 -> KeyGridArea(
                layout = MAIN_LAYOUT,
                isTapMode = true,
                refreshed = refreshed,
                isSelected = { currentSelectedKeys.contains(it) },
                onTap = ::toggleBinding
            )
            1 -> KeyGridArea(
                layout = EDIT_LAYOUT,
                isTapMode = true,
                refreshed = refreshed,
                isSelected = { currentSelectedKeys.contains(it) },
                onTap = ::toggleBinding
            )
            2 -> GamepadSpecialArea(
                modifier = Modifier.fillMaxSize(),
                onTap = ::toggleBinding,
                refreshed = refreshed,
                isSelected = { currentSelectedKeys.contains(it) }
            )
        }
    }
}

@Composable
fun GamepadSpecialArea(
    modifier: Modifier = Modifier,
    onTap: (String) -> Unit,
    refreshed: Any? = null,
    isSelected: (String) -> Boolean
) {
    val scrollState = rememberLazyListState()
    LazyColumn(
        modifier = modifier
            .nonInteractiveScrollbar(
                state = scrollState.scrollIndicatorState!!,
                orientation = Orientation.Vertical,
            )
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(all = 12.dp),
        state = scrollState
    ) {
        item {
            val selected = remember(refreshed) { isSelected(ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT) }
            InfoLayoutTextItem(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_edit_event_launcher_mouse_left),
                onClick = { onTap(ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT) },
                showArrow = false,
                selected = selected
            )
        }
        item {
            val selected = remember(refreshed) { isSelected(ControlEventKeycode.GLFW_MOUSE_BUTTON_MIDDLE) }
            InfoLayoutTextItem(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_edit_event_launcher_mouse_middle),
                onClick = { onTap(ControlEventKeycode.GLFW_MOUSE_BUTTON_MIDDLE) },
                showArrow = false,
                selected = selected
            )
        }
        item {
            val selected = remember(refreshed) { isSelected(ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT) }
            InfoLayoutTextItem(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_edit_event_launcher_mouse_right),
                onClick = { onTap(ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT) },
                showArrow = false,
                selected = selected
            )
        }
        item {
            val selected = remember(refreshed) { isSelected(SPECIAL_KEY_MOUSE_SCROLL_UP) }
            InfoLayoutTextItem(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_edit_event_launcher_mouse_scroll_up_single),
                onClick = { onTap(SPECIAL_KEY_MOUSE_SCROLL_UP) },
                showArrow = false,
                selected = selected
            )
        }
        item {
            val selected = remember(refreshed) { isSelected(SPECIAL_KEY_MOUSE_SCROLL_DOWN) }
            InfoLayoutTextItem(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.control_editor_edit_event_launcher_mouse_scroll_down_single),
                onClick = { onTap(SPECIAL_KEY_MOUSE_SCROLL_DOWN) },
                showArrow = false,
                selected = selected
            )
        }
    }
}

@Composable
private fun CyberDeckDialogFrame(
    tabTitles: List<String>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    showQuickModifiers: Boolean,
    isLatched: (String) -> Boolean,
    activeLatchCount: Int,
    onToggleModifier: (String) -> Unit,
    onReleaseAllModifiers: () -> Unit,
    onDismissRequest: () -> Unit,
    pageContent: @Composable (Int) -> Unit
) {
    AppDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 10.dp),
            shape = RoundedCornerShape(18.dp),
            color = DeckFrameColor,
            contentColor = KeycapTextColor,
            border = BorderStroke(1.5.dp, DeckBorderColor),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Console Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeckHeaderColor)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tabTitles.forEachIndexed { idx, title ->
                            val selected = idx == selectedTab
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onTabSelected(idx) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) KeycapPressedColor else KeycapDefaultColor,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) KeycapAccentBorder else KeycapBevelBorder
                                )
                            ) {
                                Text(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    text = title,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = KeycapTextColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (showQuickModifiers) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QUICK_MODIFIERS.forEach { modSpec ->
                                val active = isLatched(modSpec.code)
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onToggleModifier(modSpec.code) },
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (active) KeycapPressedColor else KeycapModifierColor,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) KeycapAccentBorder else KeycapBevelBorder
                                    )
                                ) {
                                    Text(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        text = modSpec.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (active) Color.White else KeycapMutedText
                                    )
                                }
                            }
                            if (activeLatchCount > 0) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable(onClick = onReleaseAllModifiers),
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color(0xFF4C1C22),
                                    border = BorderStroke(1.dp, KeycapAccentBorder)
                                ) {
                                    Text(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        text = stringResource(R.string.keyboard_release_all, activeLatchCount),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = KeycapAccentBorder
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        modifier = Modifier.size(30.dp),
                        onClick = onDismissRequest
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.generic_close),
                            tint = KeycapTextColor
                        )
                    }
                }

                // Body Area with explicit fixed height (zero IntrinsicSize recomposition overhead)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    pageContent(selectedTab)
                }
            }
        }
    }
}

@Composable
private fun KeyGridArea(
    layout: List<List<KeySpec>>,
    isTapMode: Boolean,
    refreshed: Any? = null,
    isSelected: (String) -> Boolean = { false },
    onPressChanged: (String, Boolean) -> Unit = { _, _ -> },
    onTap: (String) -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        layout.forEach { rowKeys ->
            CyberKeyboardRow(
                keys = rowKeys,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                isTapMode = isTapMode,
                refreshed = refreshed,
                isSelected = isSelected,
                onPressChanged = onPressChanged,
                onTap = onTap
            )
        }
    }
}

@Composable
private fun CyberKeyboardRow(
    keys: List<KeySpec>,
    modifier: Modifier = Modifier,
    isTapMode: Boolean,
    refreshed: Any? = null,
    isSelected: (String) -> Boolean = { false },
    onPressChanged: (String, Boolean) -> Unit = { _, _ -> },
    onTap: (String) -> Unit = {}
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keys.forEach { keySpec ->
            if (keySpec.isSpacer) {
                Spacer(modifier = Modifier.weight(keySpec.weight))
            } else {
                CyberKeyCap(
                    label = keySpec.label,
                    code = keySpec.code,
                    isModifier = keySpec.isModifier,
                    isTapMode = isTapMode,
                    refreshed = refreshed,
                    isSelected = isSelected,
                    modifier = Modifier
                        .weight(keySpec.weight)
                        .fillMaxSize(),
                    onPressChanged = onPressChanged,
                    onTap = onTap
                )
            }
        }
    }
}

@Composable
private fun CyberKeyCap(
    label: String,
    code: String,
    isModifier: Boolean,
    modifier: Modifier = Modifier,
    isTapMode: Boolean,
    refreshed: Any? = null,
    isSelected: (String) -> Boolean = { false },
    onPressChanged: (String, Boolean) -> Unit = { _, _ -> },
    onTap: (String) -> Unit = {}
) {
    var pressed by remember { mutableStateOf(false) }
    val selected = remember(refreshed, isTapMode) { isSelected(code) }
    val active = if (isTapMode) selected else (pressed || selected)

    val capFill = when {
        active -> KeycapPressedColor
        isModifier -> KeycapModifierColor
        else -> KeycapDefaultColor
    }
    val capBorder = if (active) KeycapAccentBorder else KeycapBevelBorder
    val baseModifier = modifier
        .clip(RoundedCornerShape(8.dp))
        .let { m ->
            if (isTapMode) {
                m.clickable { onTap(code) }
            } else {
                m.pointerInput(code) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            onPressChanged(code, true)
                            try {
                                awaitRelease()
                            } finally {
                                pressed = false
                                onPressChanged(code, false)
                            }
                        }
                    )
                }
            }
        }

    Surface(
        modifier = baseModifier,
        shape = RoundedCornerShape(8.dp),
        color = capFill,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, capBorder),
        contentColor = if (active) Color.White else KeycapTextColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isModifier || active) FontWeight.Bold else FontWeight.Medium
                ),
                autoSize = TextAutoSize.StepBased(
                    minFontSize = 8.sp,
                    maxFontSize = 13.sp,
                    stepSize = 1.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CyberMacroDeck(
    onFireMacro: (CyberMacroSpec) -> Unit
) {
    var lastTriggered by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.keyboard_macro_hint),
            style = MaterialTheme.typography.bodySmall,
            color = KeycapMutedText
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MINECRAFT_MACROS.forEach { macro ->
                val isRecent = lastTriggered == macro.comboLabel
                Surface(
                    modifier = Modifier
                        .width(172.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            lastTriggered = macro.comboLabel
                            onFireMacro(macro)
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isRecent) Color(0xFF471F24) else KeycapModifierColor,
                    border = BorderStroke(1.dp, if (isRecent) KeycapAccentBorder else KeycapBevelBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = macro.comboLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = KeycapAccentBorder
                        )
                        Text(
                            text = stringResource(macro.titleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = KeycapTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
