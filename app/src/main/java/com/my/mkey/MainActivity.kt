package com.my.mkey

import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.button.MaterialButton
import com.my.mkey.ime.KeyboardPreferences

class MainActivity : AppCompatActivity() {
    private lateinit var preferences: KeyboardPreferences
    private lateinit var statusText: TextView
    private lateinit var sensitivityLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        preferences = KeyboardPreferences(this)
        statusText = findViewById(R.id.statusText)
        sensitivityLabel = findViewById(R.id.sensitivityLabel)

        findViewById<Button>(R.id.enableKeyboardButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        findViewById<Button>(R.id.chooseKeyboardButton).setOnClickListener {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }

        bindColorButton(
            R.id.keyColorButton,
            R.string.key_color,
            KeyboardPreferences.KEY_KEY_COLOR,
            KeyboardPreferences.KEY_COLOR_PRESETS,
        )
        bindColorButton(
            R.id.primaryColorButton,
            R.string.primary_color,
            KeyboardPreferences.KEY_PRIMARY_COLOR,
            KeyboardPreferences.PRIMARY_COLOR_PRESETS,
        )
        bindColorButton(
            R.id.secondaryColorButton,
            R.string.secondary_color,
            KeyboardPreferences.KEY_SECONDARY_COLOR,
            KeyboardPreferences.SECONDARY_COLOR_PRESETS,
        )
        bindColorButton(
            R.id.traceColorButton,
            R.string.trace_color,
            KeyboardPreferences.KEY_TRACE_COLOR,
            KeyboardPreferences.TRACE_COLOR_PRESETS,
        )

        findViewById<SwitchCompat>(R.id.hapticSwitch).apply {
            isChecked = preferences.hapticEnabled
            setOnCheckedChangeListener { _, checked -> preferences.hapticEnabled = checked }
        }
        findViewById<SwitchCompat>(R.id.soundSwitch).apply {
            isChecked = preferences.soundEnabled
            setOnCheckedChangeListener { _, checked -> preferences.soundEnabled = checked }
        }
        findViewById<SeekBar>(R.id.sensitivitySeekBar).apply {
            progress = preferences.sensitivity
            updateSensitivityLabel(progress)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) preferences.sensitivity = value
                    updateSensitivityLabel(value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        findViewById<Button>(R.id.resetButton).setOnClickListener {
            preferences.resetAppearance()
            recreate()
            Toast.makeText(this, R.string.settings_reset, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val imeManager = getSystemService(InputMethodManager::class.java)
        val serviceComponent = ComponentName(this, "com.my.mkey.ime.MKeyboardService")
        val enabled = imeManager.enabledInputMethodList.any {
            it.component == serviceComponent
        }
        statusText.setText(if (enabled) R.string.status_enabled else R.string.status_disabled)
    }

    private fun bindColorButton(
        viewId: Int,
        labelId: Int,
        preferenceKey: String,
        palette: IntArray,
    ) {
        val button = findViewById<MaterialButton>(viewId)

        fun refresh() {
            val color = preferences.getColor(preferenceKey)
            button.text = getString(
                R.string.color_value,
                getString(labelId),
                String.format("%06X", color and 0xFFFFFF),
            )
            button.backgroundTintList = ColorStateList.valueOf(color)
            button.setTextColor(KeyboardPreferences.contrastingTextColor(color))
        }

        button.setOnClickListener {
            preferences.cycleColor(preferenceKey, palette)
            refresh()
        }
        refresh()
    }

    private fun updateSensitivityLabel(value: Int) {
        val levelId = when (value) {
            0 -> R.string.sensitivity_low
            2 -> R.string.sensitivity_high
            else -> R.string.sensitivity_standard
        }
        sensitivityLabel.text = getString(
            R.string.sensitivity_value,
            getString(R.string.gesture_sensitivity),
            getString(levelId),
        )
    }
}
