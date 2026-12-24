@file:JvmName("TrackCoverImageKt")
package com.example.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.example.music.model.Track

@Composable
fun TrackCoverImage(track: Track?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, contentDescription: String? = null, maxSizePx: Int = 0) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF2E6BD6), Color(0xFFC0408A), Color(0xFFF2A33C)))))
}
