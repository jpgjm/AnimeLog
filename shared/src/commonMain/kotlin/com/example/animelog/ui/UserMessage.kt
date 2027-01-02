package com.example.animelog.ui

import com.example.animelog.data.annict.AnnictException
import com.example.animelog.data.auth.SignInFailed
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException

/** A message for a snackbar. The screen calls messageShown(id) after showing it. */
data class UserMessage(val id: Long, val text: String)

/** Turns an exception into a sentence for the user. */
fun Throwable.toUserText(): String = when (this) {
    is AnnictException, is SignInFailed -> message ?: "Something went wrong."
    is HttpRequestTimeoutException, is ConnectTimeoutException -> "Annict didn't respond. Check the connection and try again."
    else -> message?.takeIf { it.isNotBlank() } ?: "Something went wrong (${this::class.simpleName})."
}
