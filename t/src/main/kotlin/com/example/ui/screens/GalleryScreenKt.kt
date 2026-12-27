@file:JvmName("GalleryScreenKt")
package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.camera.model.MediaItem

/* Tiruan untuk kompilasi saja; yang dipakai adalah penampil foto asli di aplikasi. */
@Composable
fun ZoomablePhotoViewer(mediaItem: MediaItem, modifier: Modifier = Modifier) {}

@Composable
fun MediaViewerDialog(
    mediaItem: MediaItem, onDismiss: () -> Unit, onShare: () -> Unit, onInfo: () -> Unit, onOpen: () -> Unit, onDelete: () -> Unit
) {}

@Composable
fun MediaGridTile(mediaItem: MediaItem, onClick: () -> Unit) {}

@Composable
fun GalleryScreen(
    mediaList: List<MediaItem>, onBack: () -> Unit, onDeleteMedia: (MediaItem) -> Unit,
    onShareMedia: (MediaItem) -> Unit, onOpenExternal: (MediaItem) -> Unit
) {}
