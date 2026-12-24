@file:JvmName("TrackCoverImageKt")
package com.example.music.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.example.music.model.Track

@Composable
fun TrackCoverImage(track: Track?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, contentDescription: String? = null, maxSizePx: Int = 0) {}
