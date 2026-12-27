package com.example.ui.screens

import android.content.Context
import android.util.AtomicFile
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.auth.HavenAuthClient
import com.example.data.network.HavenNetwork
import com.example.ui.model.SessionManager
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class PickupReview(val reference: String, private val proof: String, val total: Long) {
  fun confirmation() = JSONObject().put("review", proof).put("agree", true).toString()
  fun matches(data: JSONObject) = data.optString("state") == "ordered" && data.optString("requestId") == reference
}

internal fun PickupMenu.checkedReview(data: JSONObject, counts: Map<String, Int>): PickupReview {
  val id = data.getString("requestId")
  require(UUID.fromString(id).toString() == id)
  val proof = data.getString("review")
  require(proof.isNotBlank() && proof != "null")
  return PickupReview(id, proof, review(data.getJSONObject("quote"), counts))
}

internal suspend fun checkoutRequest(context: Context, actor: String, action: String, body: String): JSONObject {
  val token = requireNotNull(HavenAuthClient.shared(context).getValidAccessToken())
  check(SessionManager.session.value.personId == actor)
  val (status, response) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/$action", body, token)
  check(status == 200 && SessionManager.session.value.personId == actor)
  return JSONObject(response)
}

// Keep only the last reference per account. Never persist the signed review.
internal fun referenceFile(context: Context, actor: String) =
  AtomicFile(File(context.noBackupFilesDir, "pickup-${UUID.nameUUIDFromBytes(actor.toByteArray())}"))

private suspend fun retain(context: Context, actor: String, reference: String) = withContext(Dispatchers.IO) {
  val file = referenceFile(context, actor)
  val stream = file.startWrite()
  try {
    stream.write(reference.toByteArray())
    file.finishWrite(stream)
  } catch (error: Exception) {
    file.failWrite(stream)
    throw error
  }
  check(file.readFully().decodeToString() == reference)
}

@Composable
internal fun PickupConfirmation(actor: String, review: PickupReview, menu: PickupMenu,
  counts: Map<String, Int>, window: String, edit: () -> Unit, close: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  var agreed by remember { mutableStateOf(false) }
  var started by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<String?>(null) }
  val leave = if (started) close else edit
  AlertDialog(onDismissRequest = { if (!started || result != null) leave() },
    title = { Text(if (started) "Pickup request" else "Review pickup") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        menu.dishes.forEach { dish ->
          counts[dish.id]?.let { Text("$it × ${dish.name} · ${price(it * dish.price)}") }
        }
        Text("Total ${price(review.total)} · Free pickup")
        Text("Collect in person at ${menu.place}")
        Text(window)
        Text("No payment is taken here.")
        SelectionContainer { Text("Checkout reference\n${review.reference}") }
        if (started) Text(result ?: "Sending your order…")
        else Row {
          Checkbox(checked = agreed, onCheckedChange = { agreed = it })
          Text("I agree to the total, pickup point and collection time.")
        }
      }
    },
    confirmButton = {
      if (!started) Button(enabled = agreed, onClick = {
        if (!started && agreed) {
          started = true
          scope.launch {
            try {
              retain(context, actor, review.reference)
              val response = checkoutRequest(context, actor, "confirm", review.confirmation())
              check(review.matches(response))
              result = "Order placed. Track your pickup and wait for kitchen confirmation."
            } catch (cancel: CancellationException) {
              throw cancel
            } catch (_: Exception) {
              result = "Placement unconfirmed. Track this reference before ordering again."
            }
          }
        }
      }) { Text("Place pickup order") }
    },
    dismissButton = {
      TextButton(enabled = !started || result != null, onClick = leave) { Text(if (started) "Close" else "Edit basket") }
    })
}
