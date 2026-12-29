package com.tokyosat.ordermaker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.tokyosat.ordermaker.ui.navigation.AppNavHost
import com.tokyosat.ordermaker.ui.theme.OrderMakerTheme
import com.tokyosat.ordermaker.ui.theme.SurfaceBg

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as OrderMakerApp
        setContent {
            OrderMakerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SurfaceBg
                ) {
                    AppNavHost(
                        repository = app.repository,
                        prefs = app.prefs
                    )
                }
            }
        }
    }
}
