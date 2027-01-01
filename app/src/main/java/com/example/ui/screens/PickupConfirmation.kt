package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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

internal fun sandboxCheckoutUrl(data: JSONObject, reference: String): Uri {
  require(data.optString("state") == "checkout_ready" && data.optString("requestId") == reference)
  val url = java.net.URI(data.getString("checkoutUrl"))
  require(url.scheme == "https" && url.host == "checkout.paystack.com" &&
    url.port in setOf(-1, 443) && url.rawUserInfo == null)
  return Uri.parse(url.toASCIIString())
}

internal fun PickupMenu.checkedReview(data: JSONObject, counts: Map<String, Int>): PickupReview {
  val id = data.getString("requestId")
  require(UUID.fromString(id).toString() == id)
  val proof = data.getString("review")
  require(proof.isNotBlank() && proof != "null")
  return PickupReview(id, proof, review(data.getJSONObject("quote"), counts))
}

private class PickupTermsChanged : IllegalStateException()

internal suspend fun checkoutRequest(context: Context, actor: String, action: String, body: String): JSONObject {
  val token = requireNotNull(HavenAuthClient.shared(context).getValidAccessToken())
  check(SessionManager.session.value.personId == actor)
  val (status, response) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/$action", body, token)
  check(SessionManager.session.value.personId == actor)
  if (action == "sandbox-start" && status == 409 && JSONObject(response).optString("state") == "review_required")
    throw PickupTermsChanged()
  check(status == 200)
  return JSONObject(response)
}

internal data class SandboxPickupPayment(val ordered: Boolean, val message: String)

internal suspend fun sandboxPickupPayment(context: Context, actor: String, reference: String): SandboxPickupPayment {
  val body = JSONObject().put("requestId", reference).toString()
  val response = checkoutRequest(context, actor, "sandbox-payment-status", body)
  val state = response.optString("state")
  val message = when (state) {
    "ordered" -> "Test payment verified. Check pickup status for kitchen updates."
    "refund_required" -> "This test payment needs a sandbox refund. Keep your checkout reference."
    "refund_processed" -> "Paystack confirmed the sandbox refund."
    else -> "Test payment not verified yet. Check again before starting another checkout."
  }
  return SandboxPickupPayment(ordered = state == "ordered", message = message)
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
  counts: Map<String, Int>, window: String, edit: () -> Unit, refreshMenu: () -> Unit, close: () -> Unit) {
  val context = LocalContext.current.applicationContext
  val scope = rememberCoroutineScope()
  var agreed by remember { mutableStateOf(false) }
  var started by remember { mutableStateOf(false) }
  val sandbox = com.example.BuildConfig.FOOD_SANDBOX_PAYMENT
  var termsChanged by remember { mutableStateOf(false) }
  var checking by remember { mutableStateOf(false) }
  var result by remember { mutableStateOf<String?>(null) }
  var trackable by remember { mutableStateOf(false) }
  var tracking by remember { mutableStateOf(false) }
  if (tracking) {
    PickupTracking(close = close, initialReference = review.reference)
    return
  }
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
        Text(if (sandbox) "Paystack test checkout. Use sandbox payment details." else "No payment is taken here.")
        SelectionContainer { Text("Checkout reference\n${review.reference}") }
        if (started) Text(result ?: if (sandbox) "Preparing test payment…" else "Sending your order…")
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
              val response = checkoutRequest(context, actor, if (sandbox) "sandbox-start" else "confirm", review.confirmation())
              if (sandbox) {
                val url = sandboxCheckoutUrl(response, review.reference)
                context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                result = "Finish the test checkout in your browser, then check payment here."
              } else {
                check(review.matches(response))
                result = "Order placed. Track your pickup and wait for kitchen confirmation."
              }
            } catch (_: PickupTermsChanged) {
              termsChanged = true
              result = "Pickup terms or availability changed. Review the current menu before paying."
            } catch (cancel: CancellationException) {
              throw cancel
            } catch (_: Exception) {
              result = if (sandbox) "Checkout unconfirmed. Check this reference before starting again." else "Placement unconfirmed. Track this reference before ordering again."
            }
          }
        }
      }) { Text(if (sandbox) "Continue to test payment" else "Place pickup order") }
      else if (termsChanged) Button(onClick = refreshMenu) { Text("Refresh pickup menu") }
      else if (trackable) Button(onClick = { tracking = true }) { Text("Track this pickup") }
      else if (sandbox && result != null) Button(enabled = !checking, onClick = {
        checking = true
        scope.launch {
          try {
            val payment = sandboxPickupPayment(context, actor, review.reference)
            result = payment.message
            trackable = payment.ordered
          } catch (cancel: CancellationException) {
            throw cancel
          } catch (_: Exception) {
            result = "Couldn’t check test payment. Keep your checkout reference and try again."
          } finally {
            checking = false
          }
        }
      }) { Text(if (checking) "Checking…" else "Check test payment") }
    },
    dismissButton = {
      TextButton(enabled = !started || result != null, onClick = leave) { Text(if (started) "Close" else "Edit basket") }
    })
}
