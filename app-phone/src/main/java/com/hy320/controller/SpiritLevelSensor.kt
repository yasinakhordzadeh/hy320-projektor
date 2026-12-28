package com.hy320.controller

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.atan2
import kotlin.math.sqrt

data class LevelReading(
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val available: Boolean = true
)

@Composable
fun rememberSpiritLevel(): State<LevelReading> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(LevelReading()) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensor == null) {
            state.value = LevelReading(available = false)
            return@DisposableEffect onDispose {}
        }

        var smoothPitch = 0f
        var smoothRoll = 0f
        val alpha = 0.18f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]

                val roll = Math.toDegrees(atan2(-x.toDouble(), sqrt((y * y + z * z).toDouble()))).toFloat()
                val pitch = Math.toDegrees(atan2(y.toDouble(), sqrt((x * x + z * z).toDouble()))).toFloat()

                smoothRoll += alpha * (roll - smoothRoll)
                smoothPitch += alpha * (pitch - smoothPitch)

                state.value = LevelReading(
                    pitchDeg = smoothPitch,
                    rollDeg = smoothRoll,
                    available = true
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            sm.unregisterListener(listener)
        }
    }

    return state
}
