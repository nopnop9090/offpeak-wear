package io.github.nopnop9090.offpeakwear

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("offpeak", Context.MODE_PRIVATE)
        setContent {
            OffPeakApp(prefs, window)
        }
    }
}
