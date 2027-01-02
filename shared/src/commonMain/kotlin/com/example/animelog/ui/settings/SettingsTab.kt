package com.example.animelog.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.data.annict.AnnictHosts
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_article
import com.example.animelog.resources.ic_logout
import com.example.animelog.resources.ic_open_in_new
import org.jetbrains.compose.resources.vectorResource

@Composable
fun SettingsTab(viewModel: SettingsViewModel, onOpenLogs: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    var confirmSignOut by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionTitle("Account")
        val viewer = state.session?.viewer
        ListItem(supportingContent = { Text("Personal access token") }) {
            Text(viewer?.let { "${it.name} (@${it.username})" } ?: "Signed in")
        }
        ListItem(
            onClick = { confirmSignOut = true },
            leadingContent = { Icon(vectorResource(Res.drawable.ic_logout), contentDescription = null) },
        ) { Text("Sign out") }
        ListItem(
            onClick = { uri.openUri(AnnictHosts.SETTINGS_APPS) },
            leadingContent = { Icon(vectorResource(Res.drawable.ic_open_in_new), contentDescription = null) },
            supportingContent = { Text("annict.com/settings/apps") },
        ) { Text("Annict applications and tokens") }
        HorizontalDivider()
        SectionTitle("About")
        ListItem(supportingContent = { Text("Data from Annict. Not an official Annict app.") }) {
            Text("AnimeLog ${state.appVersion}")
        }
        ListItem(
            onClick = { uri.openUri(AnnictHosts.TERMS) },
            leadingContent = { Icon(vectorResource(Res.drawable.ic_open_in_new), contentDescription = null) },
        ) { Text("Annict API terms") }
        ListItem(
            onClick = onOpenLogs,
            leadingContent = { Icon(vectorResource(Res.drawable.ic_article), contentDescription = null) },
        ) { Text("Logs") }
        ListItem(supportingContent = { Text(state.deviceInfo) }) { Text("Device") }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = {
                Text("The token is removed from this device. It stays valid on Annict until you delete it at annict.com/settings/apps.")
            },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; viewModel.signOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}
