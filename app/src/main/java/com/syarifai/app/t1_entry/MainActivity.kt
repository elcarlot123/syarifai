package com.syarifai.app.t1_entry

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.syarifai.app.t2_navigation.NavHostGraph
import com.syarifai.app.t4_domain.model.ThemePreset
import com.syarifai.app.t5_data.storage.ThemeStore
import com.syarifai.app.t5_data.theme.SyarifGlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val themeStore = ThemeStore(applicationContext)
        setContent {
            val activePreset by themeStore.presetFlow.collectAsState(
                initial = ThemePreset.OBSIDIAN_GLOW
            )
            SyarifGlassTheme(preset = activePreset) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    NavHostGraph(navController = navController)
                }
            }
        }
    }
}
