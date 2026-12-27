package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.auth.HavenAuthClient
import com.example.data.network.HavenNetwork
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private val referencePattern = Regex("[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}")

internal fun pickupMessage(data: JSONObject): String = when (data.getString("state")) {
  "held" -> "Basket reserved. No order placed yet."
  "expired" -> "Reservation expired."
  "cancelled" -> "Reservation cancelled."
  "unknown" -> "No confirmation yet. Check your reference before ordering again."
  "ordered" -> when (data.getString("orderStatus")) {
    "pending" -> "Order placed. Waiting for the kitchen."
    "accepted" -> "Order accepted. Wait for the kitchen to mark it ready."
    "ready" -> "Ready for pickup. Collect at the agreed place during your pickup window."
    "collected" -> "Collection confirmed."
    "cancelled" -> "Order cancelled."
    "expired" -> "Order expired."
    "window_closed" -> "Pickup window closed. Contact the seller before travelling."
    else -> error("Unknown order status")
  }
  else -> error("Unknown attempt")
}

@Composable
internal fun PickupTracking(close: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  var reference by remember { mutableStateOf("") }
  LaunchedEffect(Unit) {
    val actor = com.example.ui.model.SessionManager.session.value.personId ?: return@LaunchedEffect
    val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      runCatching { referenceFile(context, actor).readFully().decodeToString() }.getOrNull()
    }
    if (reference.isEmpty() && saved != null && referencePattern.matches(saved)) reference = saved
  }
  var message by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  AlertDialog(onDismissRequest = close, title = { Text("Track a pickup") }, text = {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedTextField(value = reference, enabled = !busy, singleLine = true,
        label = { Text("Checkout reference") }, modifier = Modifier.testTag("pickup_reference"),
        onValueChange = {
          reference = it.trim()
          message = ""
        })
      Text("Use the 36-character reference from your pickup request.")
      if (message.isNotEmpty()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
  }, confirmButton = {
    Button(enabled = !busy && referencePattern.matches(reference), onClick = {
      busy = true
      message = ""
      scope.launch {
        try {
          val token = HavenAuthClient.shared(context).getValidAccessToken()
          message = if (token == null) "Sign in again to check your pickup." else {
            val (code, body) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/attempt",
              JSONObject().put("requestId", reference).toString(), token)
            when (code) {
              200 -> pickupMessage(JSONObject(body))
              401 -> "Sign in again to check your pickup."
              else -> "Tracking unavailable. Try again later."
            }
          }
        } catch (cancel: CancellationException) {
          throw cancel
        } catch (_: Exception) {
          message = "Couldn’t check your pickup. Try again."
        } finally {
          busy = false
        }
      }
    }) { Text(if (busy) "Checking…" else if (message.isEmpty()) "Check status" else "Refresh status") }
  }, dismissButton = { TextButton(onClick = close) { Text("Back") } })
}
