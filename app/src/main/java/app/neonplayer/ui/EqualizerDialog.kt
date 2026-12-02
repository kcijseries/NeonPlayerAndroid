package app.neonplayer.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonplayer.R
import app.neonplayer.playback.EqController

private fun freqLabel(hz: Int): String =
    if (hz >= 1000) "%.1f kHz".format(hz / 1000f).replace(".0 ", " ") else "$hz Hz"

@Composable
fun EqualizerDialog(onDismiss: () -> Unit) {
    var showPresets by remember { mutableStateOf(false) }
    if (showPresets) {
        ChoiceDialog(stringResource(R.string.eq_presets), EqController.presets, -1,
            { EqController.usePreset(it); showPresets = false }, { showPresets = false })
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.equalizer)) },
        text = {
            if (!EqController.available) {
                Text(stringResource(R.string.eq_unavailable))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.eq_enabled), Modifier.weight(1f))
                        Switch(checked = EqController.enabled, onCheckedChange = { EqController.updateEnabled(it) })
                    }
                    Row {
                        TextButton(onClick = { showPresets = true }) { Text(stringResource(R.string.eq_presets)) }
                        TextButton(onClick = { EqController.reset() }) { Text(stringResource(R.string.reset)) }
                    }
                    EqController.freqsHz.forEachIndexed { i, f ->
                        val level = EqController.levels.getOrElse(i) { 0 }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(freqLabel(f), Modifier.width(64.dp), fontSize = 12.sp)
                            Slider(
                                value = level.toFloat(),
                                onValueChange = { EqController.setLevel(i, it.toInt()) },
                                valueRange = EqController.minLevel.toFloat()..EqController.maxLevel.toFloat(),
                                colors = SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan),
                                modifier = Modifier.weight(1f),
                            )
                            Text("%+.1f dB".format(level / 100f), Modifier.width(62.dp), fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
