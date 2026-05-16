package com.example.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.camera.ui.theme.CameraTheme
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CameraTheme {
                CameraPermissionGate()
            }
        }
    }
}

@Composable
@OptIn(ExperimentalPermissionsApi::class)
private fun CameraPermissionGate() {
    val permissionState = rememberPermissionState(permission = Manifest.permission.CAMERA)
    val context = LocalContext.current
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }

    when (val status = permissionState.status) {
        is PermissionStatus.Granted -> {
            PermissionGrantedContent()
        }

        is PermissionStatus.Denied -> {
            val isPermanentlyDenied = hasRequestedPermission && !status.shouldShowRationale

            if (isPermanentlyDenied) {
                PermissionPermanentlyDeniedContent(
                    onOpenSettings = { openAppSettings(context) }
                )
            } else {
                PermissionRequestContent(
                    onRequestPermission = {
                        hasRequestedPermission = true
                        permissionState.launchPermissionRequest()
                    }
                )
            }
        }
    }
}

enum class AppScreen { CAMERA, GALLERY }

@Composable
private fun PermissionGrantedContent() {
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.CAMERA) }

    when (currentScreen) {
        AppScreen.CAMERA -> com.example.camera.ui.CameraScreen(
            onNavigateToGallery = { currentScreen = AppScreen.GALLERY }
        )
        AppScreen.GALLERY -> com.example.camera.ui.GalleryScreen(
            onNavigateToCamera = { currentScreen = AppScreen.CAMERA }
        )
    }
}

@Composable
private fun PermissionRequestContent(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Aplikasi ini membutuhkan akses kamera belakang untuk melanjutkan.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRequestPermission) {
            Text(text = "Izinkan Kamera")
        }
    }
}

@Composable
private fun PermissionPermanentlyDeniedContent(onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Izin kamera telah ditolak permanen. Aktifkan secara manual melalui Pengaturan Aplikasi.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onOpenSettings) {
            Text(text = "Buka Pengaturan")
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    context.startActivity(intent)
}

