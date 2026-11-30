package com.example.oftapp

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.oftapp.data.local.AccessibilityPreferencesRepository
import com.example.oftapp.data.local.AccessibilitySettings
import com.example.oftapp.ui.navigation.OftAppNavigation
import com.example.oftapp.ui.theme.OFTAPPTheme

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.oftapp.util.NotificationHelper.crearCanal(this)
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val context = LocalContext.current
            val accessibilityRepo = remember { AccessibilityPreferencesRepository(context) }
            val settings by accessibilityRepo.accessibilitySettingsFlow.collectAsState(initial = AccessibilitySettings())

            OFTAPPTheme(
                modoTema = settings.modoTema,
                altoContraste = settings.altoContraste,
                escalaBotones = settings.escalaBotones,
                escalaFuente = settings.escalaFuente
            ) {
                val examenId = intent.getIntExtra("examenId", -1)
                OftAppNavigation(examenIdInicial = examenId)
            }
        }
    }
}
