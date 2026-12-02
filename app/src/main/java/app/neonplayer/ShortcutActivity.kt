package app.neonplayer

import android.app.Activity
import android.os.Bundle
import app.neonplayer.playback.Actions

/** Invisible trampoline for the launcher shortcuts: forwards the action to the playback service. */
class ShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent.getStringExtra("do")
        if (action != null && action in Actions.ALL) Actions.send(this, action)
        finish()
    }
}
