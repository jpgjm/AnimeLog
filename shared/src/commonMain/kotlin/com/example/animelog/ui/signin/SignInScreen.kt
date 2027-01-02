package com.example.animelog.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.animelog.data.annict.AnnictHosts
import com.example.animelog.resources.Res
import com.example.animelog.resources.ic_article
import com.example.animelog.resources.ic_key
import com.example.animelog.resources.ic_open_in_new
import org.jetbrains.compose.resources.vectorResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInScreen(viewModel: SignInViewModel, onOpenLogs: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val uri = LocalUriHandler.current

    state.message?.let { msg ->
        LaunchedEffect(msg.id) {
            snackbar.showSnackbar(msg.text)
            viewModel.messageShown(msg.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign in to Annict") },
                actions = {
                    IconButton(onClick = onOpenLogs) { Icon(vectorResource(Res.drawable.ic_article), contentDescription = "Logs") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "AnimeLog reads and records anime through your Annict account. Sign in with a personal access token.",
                style = MaterialTheme.typography.bodyMedium,
            )

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Personal access token", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Create one at annict.com/settings/apps (Personal access tokens, New) with \"read and write\", " +
                            "and paste it here. Annict shows the token only once.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { uri.openUri(AnnictHosts.SETTINGS_APPS) }) {
                        Icon(vectorResource(Res.drawable.ic_open_in_new), contentDescription = null, Modifier.size(18.dp))
                        Text("Open annict.com/settings/apps", Modifier.padding(start = 8.dp))
                    }
                    OutlinedSecureTextField(
                        state = viewModel.tokenField,
                        label = { Text("Access token") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.inProgress) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                            Text("Waiting for Annict", Modifier.weight(1f))
                            OutlinedButton(onClick = viewModel::cancel) { Text("Cancel") }
                        }
                    } else {
                        Button(onClick = viewModel::signInWithPersonalAccessToken) {
                            Icon(vectorResource(Res.drawable.ic_key), contentDescription = null)
                            Text("Use token", Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }

            Text(
                "AnimeLog is not an official Annict app. The token is stored encrypted on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
