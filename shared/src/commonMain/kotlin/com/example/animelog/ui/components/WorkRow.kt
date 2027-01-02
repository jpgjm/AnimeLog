package com.example.animelog.ui.components

import androidx.compose.foundation.background
import kotlin.math.roundToLong
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.animelog.data.annict.WorkSummary
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_live_tv
import org.jetbrains.compose.resources.vectorResource

/** "TV - Autumn 2026 - 12 episodes". */
fun workMeta(media: String, seasonName: String?, seasonYear: Int?, episodesCount: Int): String = listOfNotNull(
    media.uppercase().takeIf { it.isNotBlank() }?.let { if (it == "MOVIE") "Movie" else if (it == "OTHER") "Other" else it },
    seasonYear?.let { y -> listOfNotNull(seasonName?.lowercase()?.replaceFirstChar { it.uppercase() }, y.toString()).joinToString(" ") },
    episodesCount.takeIf { it > 0 }?.let { if (it == 1) "1 episode" else "$it episodes" },
).joinToString(" \u00b7 ")

/** "92.5% satisfaction" from satisfactionRate (0-100), or null. */
fun satisfactionText(rate: Double?): String? = rate?.let {
    val tenths = (it * 10).roundToLong() // half up (kotlin.math.round rounds half to even: 81.25 -> 81.2)
    "${tenths / 10}.${tenths % 10}% satisfaction"
}

@Composable
fun WorkImage(url: String?, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (url == null) {
            Icon(vectorResource(Res.drawable.ic_live_tv), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
fun WorkRow(work: WorkSummary, imageUrl: String?, onShown: () -> Unit, onClick: () -> Unit, supporting: String? = null) {
    LaunchedEffect(work.annictId) { onShown() }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WorkImage(imageUrl, Modifier.size(width = 64.dp, height = 88.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(work.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                workMeta(work.media, work.seasonName, work.seasonYear, work.episodesCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val second = listOfNotNull(
                supporting,
                work.viewerStatusState?.takeIf { it.name != "NO_STATE" }?.label,
                satisfactionText(work.satisfactionRate),
                "${work.watchersCount} watchers",
            ).joinToString(" \u00b7 ")
            Text(second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
