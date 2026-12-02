package app.neonplayer.ui

import android.app.LocaleManager
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.neonplayer.AppViewModel
import app.neonplayer.R
import app.neonplayer.playback.SleepTimer
import java.util.Locale

@Composable
fun ChoiceDialog(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, o ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(i) }.padding(vertical = 12.dp, horizontal = 4.dp)) {
                        Text((if (i == selected) "●  " else "○  ") + o,
                            color = if (i == selected) Cyan else TextMain)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val LANG_TAGS = listOf("", "en", "de", "ja", "fr", "es", "it", "ko", "ru", "pl", "zh-CN")
private val LANG_NAMES = listOf("", "English", "Deutsch", "日本語", "Français", "Español", "Italiano", "한국어",
    "Русский", "Polski", "中文（简体）")

@Composable
fun LanguageDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val lm = ctx.getSystemService(LocaleManager::class.java)
    val cur = lm.applicationLocales
    val selected = if (cur.isEmpty) 0 else
        LANG_TAGS.indexOfFirst { it.isNotEmpty() && Locale.forLanguageTag(it).language == cur[0].language }.coerceAtLeast(0)
    val names = LANG_NAMES.toMutableList().also { it[0] = stringResource(R.string.system_default) }
    ChoiceDialog(stringResource(R.string.language), names, selected, { i ->
        lm.applicationLocales = if (LANG_TAGS[i].isEmpty()) LocaleList.getEmptyLocaleList()
        else LocaleList.forLanguageTags(LANG_TAGS[i])
        onDismiss()
    }, onDismiss)
}

private val MINUTES = listOf(15, 30, 45, 60, 90)

@Composable
fun SleepDialog(onDismiss: () -> Unit) {
    val names = buildList {
        add(stringResource(R.string.off))
        MINUTES.forEach { add(stringResource(R.string.n_min, it)) }
        add(stringResource(R.string.end_of_track))
    }
    ChoiceDialog(stringResource(R.string.sleep_timer), names, -1, { i ->
        when {
            i == 0 -> SleepTimer.cancel()
            i <= MINUTES.size -> SleepTimer.startMinutes(MINUTES[i - 1])
            else -> SleepTimer.startEndOfTrack()
        }
        onDismiss()
    }, onDismiss)
}

private val FADES = listOf(0, 2, 4, 6, 8, 10)

@Composable
fun SettingsDialog(vm: AppViewModel, onDismiss: () -> Unit, onRescan: () -> Unit) {
    var sub by remember { mutableStateOf("") }
    val scales = listOf(100, 110, 125, 150, 175, 200)
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setLyricsTree(uri)
    }
    when (sub) {
        "lang" -> { LanguageDialog { sub = "" }; return }
        "sleep" -> { SleepDialog { sub = "" }; return }
        "eq" -> { EqualizerDialog { sub = "" }; return }
        "scale" -> {
            ChoiceDialog(stringResource(R.string.ui_font_size), scales.map { "$it%" }, scales.indexOf(vm.uiScale),
                { vm.setScale(scales[it]); sub = "" }, { sub = "" })
            return
        }
        "xfade" -> {
            val names = FADES.map { if (it == 0) stringResource(R.string.off_gapless) else stringResource(R.string.n_s, it) }
            ChoiceDialog(stringResource(R.string.crossfade), names, FADES.indexOf(vm.crossfadeSec),
                { vm.setCrossfade(FADES[it]); sub = "" }, { sub = "" })
            return
        }
        "rg" -> {
            val names = listOf(stringResource(R.string.off), stringResource(R.string.rg_track), stringResource(R.string.rg_album))
            ChoiceDialog(stringResource(R.string.replaygain), names, vm.rgMode,
                { vm.updateReplayGainMode(it); sub = "" }, { sub = "" })
            return
        }
    }
    val xfadeLabel = if (vm.crossfadeSec == 0) stringResource(R.string.off_gapless) else stringResource(R.string.n_s, vm.crossfadeSec)
    val rgLabel = when (vm.rgMode) { 1 -> stringResource(R.string.rg_track); 2 -> stringResource(R.string.rg_album); else -> stringResource(R.string.off) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingRow(stringResource(R.string.language)) { sub = "lang" }
                SettingRow(stringResource(R.string.ui_font_size) + "  (${vm.uiScale}%)") { sub = "scale" }
                SettingRow(stringResource(R.string.sleep_timer)) { sub = "sleep" }
                SettingRow(stringResource(R.string.crossfade) + "  ($xfadeLabel)") { sub = "xfade" }
                SettingRow(stringResource(R.string.replaygain) + "  ($rgLabel)") { sub = "rg" }
                SettingRow(stringResource(R.string.equalizer)) { sub = "eq" }
                SettingRow(stringResource(R.string.lyrics_folder) + if (vm.lyricsTree.isNotEmpty()) "  ✓" else "") {
                    treePicker.launch(null)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.resume_last), Modifier.weight(1f))
                    Switch(checked = vm.resume, onCheckedChange = { vm.setResumeOn(it) })
                }
                SettingRow(stringResource(R.string.rescan)) { onRescan(); onDismiss() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
private fun SettingRow(text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 4.dp)) {
        Text(text)
    }
}

@Composable
fun SavePlaylistDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_playlist)) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text(stringResource(R.string.playlist_name)) })
        },
        confirmButton = {
            TextButton(onClick = { onSave(name); onDismiss() }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
