package com.example.camera.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(onNavigateToCamera: () -> Unit) {
    // Dummy data for photos since we don't have actual camera capture implementation yet
    val dummyPhotos = remember {
        mutableStateListOf(
            Color.Red, Color.Green, Color.Blue, Color.Magenta, Color.Cyan
        )
    }

    val pagerState = rememberPagerState(pageCount = { dummyPhotos.size })
    var showDeleteDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (dummyPhotos.isEmpty()) {
            Text(
                text = "Tidak ada foto",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
                textAlign = TextAlign.Center
            )
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                // This represents the image. We use colored boxes as placeholders.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(dummyPhotos[page]),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Foto ${page + 1}",
                        color = Color.White
                    )
                }
            }
        }

        // Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(vertical = 16.dp, horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onNavigateToCamera) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Kembali ke Kamera",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(text = "Kamera", color = Color.White)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = { showDeleteDialog = true },
                    enabled = dummyPhotos.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus Foto",
                        tint = if (dummyPhotos.isNotEmpty()) Color.White else Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Hapus", 
                    color = if (dummyPhotos.isNotEmpty()) Color.White else Color.Gray
                )
            }
        }

        // Delete Confirmation Dialog
        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Hapus Foto") },
                text = { Text("Apakah Anda yakin ingin menghapus foto ini?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val currentPage = pagerState.currentPage
                            dummyPhotos.removeAt(currentPage)
                            showDeleteDialog = false
                        }
                    ) {
                        Text("Ya, Hapus", color = Color.Red)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showDeleteDialog = false }
                    ) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}
