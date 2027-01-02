package com.example.animelog.ui

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

actual suspend fun Clipboard.writePlainText(text: String) =
    setClipEntry(ClipEntry(ClipData.newPlainText("text", text)))
