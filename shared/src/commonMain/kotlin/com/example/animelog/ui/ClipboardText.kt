package com.example.animelog.ui

import androidx.compose.ui.platform.Clipboard

/** Puts plain text on the clipboard (ClipEntry is built differently on each platform). */
expect suspend fun Clipboard.writePlainText(text: String)
