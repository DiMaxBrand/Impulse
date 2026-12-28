package eu.siacs.conversations.ui

import android.util.Log
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import eu.siacs.conversations.AppSettings
import eu.siacs.conversations.ui.util.SettingsUtils

abstract class BaseActivity : AppCompatActivity() {
    private var isDynamicColors: Boolean? = null
    private var accentSeed: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            installDefaultActivityBack(this)
        }
    }

    override fun onStart() {
        super.onStart()
        val appSettings = AppSettings(this)
        val desiredNightMode = appSettings.desiredNightMode
        if (setDesiredNightMode(desiredNightMode)) {
            return
        }
        val isDynamicColors = appSettings.isDynamicColorsDesired
        setDynamicColors(isDynamicColors)
        // A new accent seed only matters while dynamic colours are off.
        val seed = if (isDynamicColors) 0 else appSettings.accentSeed
        val previous = accentSeed
        accentSeed = seed
        if (previous != null && previous != seed) recreate()
    }

    override fun onResume() {
        super.onResume()
        SettingsUtils.applyScreenshotSetting(this)
        AppearanceState.refresh()
    }

    fun setDynamicColors(isDynamicColors: Boolean) {
        if (this.isDynamicColors == null) {
            this.isDynamicColors = isDynamicColors
        } else {
            if (this.isDynamicColors != isDynamicColors) {
                Log.i(
                    "Recreating {} because dynamic color setting has changed",
                    javaClass.simpleName
                )
                recreate()
            }
        }
    }

    fun setDesiredNightMode(desiredNightMode: Int): Boolean {
        if (desiredNightMode == AppCompatDelegate.getDefaultNightMode()) {
            return false
        }
        AppCompatDelegate.setDefaultNightMode(desiredNightMode)
        Log.i("Recreating {} because desired night mode has changed", javaClass.simpleName)
        recreate()
        return true
    }
}
