package personal.digiregnotify

import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/** Every screen extends this so palette changes apply consistently everywhere. */
abstract class BaseActivity : AppCompatActivity() {

    private var appliedPalette: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedPalette = PaletteManager.getAppearanceSignature(this)
        setTheme(PaletteManager.getStyleResId(this))
        PaletteManager.applyCustomOverlays(this) // no-op unless the Custom palette is selected
        super.onCreate(savedInstanceState)
        // The screen transitions. The theme sets them too, but some phones (HyperOS among them)
        // use their own unless the app asks for its own animation like this (Android 14 and up).
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.screen_open_enter, R.anim.screen_open_exit)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.screen_close_enter, R.anim.screen_close_exit)
        }
    }

    override fun onResume() {
        super.onResume()
        // The palette can be changed in Settings while this screen sits underneath it.
        // Without this it would keep the old colors until something else recreated it.
        if (appliedPalette != PaletteManager.getAppearanceSignature(this)) {
            recreate()
        }
    }
}
