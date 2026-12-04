package app.olauncher.helper

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogClockCustomizeBinding
import kotlin.math.abs

fun Context.showClockCustomizeDialog(prefs: Prefs, onSaved: () -> Unit) {
    var format = prefs.clockFormat
    var sizeScale = prefs.clockSizeScale
    var weight = prefs.clockFontWeight
    var clockAlignment = prefs.clockAlignment
    lateinit var b: DialogClockCustomizeBinding

    fun formatLabel(value: Int) = when (value) {
        Constants.ClockFormat.H12 -> getString(R.string.clock_format_12h)
        Constants.ClockFormat.H24 -> getString(R.string.clock_format_24h)
        else -> getString(R.string.clock_format_system)
    }

    fun sizeLabel(scale: Float) = when {
        scale <= 0.85f -> getString(R.string.size_small)
        scale <= 1.05f -> getString(R.string.size_medium)
        scale <= 1.3f -> getString(R.string.size_large)
        else -> getString(R.string.size_extra_large)
    }

    fun weightLabel(w: Int) = when (w) {
        Constants.ClockWeight.THIN -> getString(R.string.weight_thin)
        Constants.ClockWeight.REGULAR -> getString(R.string.weight_regular)
        Constants.ClockWeight.MEDIUM -> getString(R.string.weight_medium)
        else -> getString(R.string.weight_light)
    }

    fun alignmentLabel(g: Int) = when (g) {
        Gravity.CENTER -> getString(R.string.center)
        Gravity.END -> getString(R.string.right)
        else -> getString(R.string.left)
    }

    createDialog(
        title = R.string.customize_clock_info,
        action = R.string.save,
        onAction = {
            prefs.showClock = b.swShowClock.isChecked
            prefs.showDate = b.swShowDate.isChecked
            prefs.showBattery = b.swShowBattery.isChecked
            prefs.showScreenTime = b.swShowScreenTime.isChecked
            prefs.clockFormat = format
            prefs.clockSizeScale = sizeScale
            prefs.clockFontWeight = weight
            prefs.clockAlignment = clockAlignment
            prefs.dateTimeVisibility = when {
                prefs.showClock && prefs.showDate -> Constants.DateTime.ON
                !prefs.showClock && prefs.showDate -> Constants.DateTime.DATE_ONLY
                prefs.showClock && !prefs.showDate -> Constants.DateTime.ON
                else -> Constants.DateTime.OFF
            }
            onSaved()
        },
        content = { parent ->
            b = DialogClockCustomizeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            b.swShowClock.isChecked = prefs.showClock
            b.swShowDate.isChecked = prefs.showDate
            b.swShowBattery.isChecked = prefs.showBattery
            b.swShowScreenTime.isChecked = prefs.showScreenTime
            b.tvClockFormatValue.text = formatLabel(format)
            b.tvClockSizeValue.text = sizeLabel(sizeScale)
            b.tvClockWeightValue.text = weightLabel(weight)
            b.tvClockAlignmentValue.text = alignmentLabel(clockAlignment)

            b.rowClockFormat.setOnClickListener {
                format = (format + 1) % 3
                b.tvClockFormatValue.text = formatLabel(format)
            }
            val sizes = listOf(0.8f, 1.0f, 1.25f, 1.5f)
            b.rowClockSize.setOnClickListener {
                val idx = sizes.indexOfFirst { abs(it - sizeScale) < 0.05f }
                sizeScale = sizes[(idx + 1) % sizes.size]
                b.tvClockSizeValue.text = sizeLabel(sizeScale)
            }
            b.rowClockWeight.setOnClickListener {
                weight = (weight + 1) % 4
                b.tvClockWeightValue.text = weightLabel(weight)
            }
            val alignments = listOf(Gravity.START, Gravity.CENTER, Gravity.END)
            b.rowClockAlignment.setOnClickListener {
                val idx = alignments.indexOf(clockAlignment).takeIf { it >= 0 } ?: 0
                clockAlignment = alignments[(idx + 1) % alignments.size]
                b.tvClockAlignmentValue.text = alignmentLabel(clockAlignment)
            }
            b.root
        }
    ).showRespectingStatusBar()
}
