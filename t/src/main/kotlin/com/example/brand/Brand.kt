@file:JvmName("Brand")
package com.example.brand

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import com.example.music.model.PlaybackMode
import com.example.music.model.Track

/* Titik masuk yang dipanggil dari smali aplikasi asli. Tanda tangan mengikuti fungsi aslinya. */
@Composable
fun Hero(preset: Any, track: Track, isPlaying: Boolean, discRotation: Float, beat: Float, position: Long, duration: Long, eq: Any?, accent: Long, strings: Any?) {
    val style = (preset as Enum<*>).ordinal
    key(style) { HeroFor(style, track, isPlaying, position, duration, Color(accent.toULong())) }
}

@Composable
fun Controls(
    preset: Any, isPlaying: Boolean, position: Long, duration: Long, mode: PlaybackMode, accent: Long, strings: Any?,
    onPlayPause: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onSeek: (Long) -> Unit, onMode: () -> Unit, onQueue: () -> Unit
) {
    val style = (preset as Enum<*>).ordinal
    key(style) {
        ControlsFor(style, isPlaying, position, duration, mode, Color(accent.toULong()), Actions(onPlayPause, onNext, onPrevious, onSeek, onMode, onQueue))
    }
}
