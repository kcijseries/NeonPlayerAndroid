package app.neonplayer

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.neonplayer.ui.AppRoot
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private fun hasAudio() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            var granted by remember { mutableStateOf(hasAudio()) }
            val perms = arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                granted = hasAudio()
                if (granted) vm.loadLibrary()
            }
            LaunchedEffect(Unit) {
                if (granted) vm.loadLibrary() else launcher.launch(perms)
            }
            LaunchedEffect(Unit) {            // keep the resume-session snapshot fresh
                while (true) { delay(5000); vm.saveSession() }
            }
            AppRoot(vm, granted) { launcher.launch(perms) }
        }
    }

    override fun onStop() {
        vm.saveSession()
        super.onStop()
    }
}
