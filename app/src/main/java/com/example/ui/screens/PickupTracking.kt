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

private val pickupClock = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", java.util.Locale.ENGLISH)
  .withZone(java.time.ZoneId.of("Africa/Lagos"))

internal fun recentPickupChoices(data: JSONObject): List<Pair<String, String>> {
  val rows = data.getJSONArray("orders")
  require(rows.length() <= 20)
  return List(rows.length()) { index ->
    val row = rows.getJSONObject(index)
    val id = row.getString("requestId")
    require(referencePattern.matches(id))
    val time = pickupClock.format(java.time.Instant.parse(row.getString("orderedAt")))
    id to "$time · ${id.takeLast(8)}"
  }
}

internal fun pickupMessage(data: JSONObject, now: java.time.Instant = java.time.Instant.now()): String {
  val processed = data.opt("refundProcessed") == true
  val refund = processed || data.opt("refundRequired") == true
  val refundMessage = if (processed) "Paystack confirmed the sandbox refund."
    else "This test payment needs a sandbox refund. Keep your checkout reference."
  if (refund && data.optString("state") == "unknown") return refundMessage
  val statusMessage = pickupStatusMessage(data)
  val statusDetails = reportSummary(data) + collectedSummary(data) + if (refund) "\n$refundMessage" else ""
  val status = statusMessage + statusDetails
  if (data.optString("state") != "ordered" ||
    data.optString("orderStatus") !in setOf("pending", "accepted", "ready")) return status
  val missingDetails = if (data.optString("orderStatus") == "ready")
    "$status\nPickup details are unavailable. Refresh or check with the seller before travelling."
    else status
  val pickup = data.optJSONObject("pickup") ?: return missingDetails
  val place = pickup.opt("place") as? String ?: return missingDetails
  val start = runCatching { java.time.Instant.parse(pickup.getString("start")) }.getOrNull() ?: return missingDetails
  val end = runCatching { java.time.Instant.parse(pickup.getString("end")) }.getOrNull() ?: return missingDetails
  if (place.isBlank() || start >= end) return missingDetails
  val pickupStatus = if (data.optString("orderStatus") == "ready" && start > now)
    "Your order is ready. Wait until your pickup window opens to collect it."
    else statusMessage
  return "$pickupStatus$statusDetails\nPickup at $place\n${pickupClock.format(start)} – ${pickupClock.format(end)} (Lagos time)"
}

internal data class PickupCollectionResult(val message: String, val reorder: JSONObject?, val report: JSONObject?)

internal suspend fun pickupCollectionResult(lookup: suspend () -> Pair<Int, String>): PickupCollectionResult {
  val data = try {
    val (code, body) = lookup()
    if (code == 200) JSONObject(body) else null
  } catch (cancel: CancellationException) {
    throw cancel
  } catch (_: Exception) {
    null
  }
  val receipt = data?.let(::collectedSummary).orEmpty()
  val reports = data?.let(::reportSummary).orEmpty()
  val message = "Collection confirmed." + receipt.ifEmpty { "\nRefresh status to check for your pickup receipt." } + reports
  val report = data?.takeIf { it.optString("orderStatus") == "collected" && pickupReportOptions(it).isNotEmpty() }
  return PickupCollectionResult(message, data?.let(::collectedReorder), report)
}

private fun collectedReorder(data: JSONObject): JSONObject? =
  data.optJSONObject("reorder").takeIf {
    data.optString("state") == "ordered" && data.optString("orderStatus") == "collected"
  }

private fun collectedSummary(data: JSONObject): String {
  if (data.optString("state") != "ordered" || data.optString("orderStatus") != "collected") return ""
  val summary = data.optJSONObject("summary") ?: return ""
  if (summary.optString("currency") != "NGN") return ""
  val collected = runCatching { java.time.Instant.parse(summary.getString("collectedAt")) }.getOrNull() ?: return ""
  val lines = summary.optJSONArray("lines") ?: return ""
  if (lines.length() !in 1..50) return ""
  val total = summary.optLong("totalMinor")
  if (total <= 0) return ""
  var remaining = total
  return buildString {
    append("\nCollected ${pickupClock.format(collected)} (Lagos time)")
    for (index in 0 until lines.length()) {
      val line = lines.optJSONObject(index) ?: return ""
      val quantity = line.optInt("quantity")
      val amount = line.optLong("amountMinor")
      val name = line.optString("name")
      if (quantity !in 1..99 || amount <= 0 || amount > remaining || name.isBlank()) return ""
      remaining -= amount
      append("\n$quantity × $name · ${price(amount)}")
    }
    if (remaining != 0L) return ""
    append("\nAgreed total ${price(total)}")
  }
}

private val reportLabels = mapOf(
  "late" to "Late pickup", "pickup_location" to "Pickup location",
  "missing_item" to "Missing item", "wrong_item" to "Wrong item", "quality" to "Food quality",
)

private fun reportSummary(data: JSONObject): String {
  if (data.optString("state") != "ordered") return ""
  val reports = data.optJSONArray("reports") ?: return ""
  if (reports.length() !in 1..reportLabels.size) return ""
  val seen = mutableSetOf<String>()
  return buildString {
    for (index in 0 until reports.length()) {
      val report = reports.optJSONObject(index) ?: return ""
      val label = reportLabels[report.optString("category")] ?: return ""
      if (!seen.add(label)) return ""
      val acknowledged = report.opt("acknowledged") as? Boolean ?: return ""
      append("\n$label report — ")
      append(if (acknowledged) "acknowledged by merchant" else "awaiting merchant acknowledgement")
    }
    append("\nAcknowledgement confirms receipt only.")
  }
}

private fun pickupStatusMessage(data: JSONObject): String = when (data.getString("state")) {
  "held" -> "Basket reserved. No order placed yet."
  "expired" -> "Reservation expired."
  "cancelled" -> "Reservation cancelled."
  "unknown" -> "No confirmation yet. Check your reference before ordering again."
  "ordered" -> when (data.getString("orderStatus")) {
    "pending" -> "Order placed. Waiting for the kitchen."
    "accepted" -> "Order accepted. Wait for the kitchen to mark it ready."
    "ready" -> "Ready for pickup."
    "collected" -> "Collection confirmed."
    "cancelled" -> "Order cancelled."
    "expired" -> "Order expired."
    "window_closed" -> "Pickup window closed. Contact the seller before travelling."
    else -> error("Unknown order status")
  }
  else -> error("Unknown attempt")
}

internal fun pickupReportOptions(data: JSONObject): Map<String, String> {
  if (data.optString("state") != "ordered" || data.optString("reportProof").isBlank()) return emptyMap()
  val reports = data.optJSONArray("reports") ?: return reportLabels
  val sent = (0 until reports.length()).map { reports.optJSONObject(it)?.optString("category") }
  return reportLabels.filterKeys { it !in sent }
}

internal fun pickupCancelProof(data: JSONObject): String? =
  (data.opt("cancelProof") as? String)?.takeIf {
    data.optString("state") == "ordered" && data.optString("orderStatus") == "pending" &&
      it.matches(Regex("[0-9]{13}[.][A-Za-z0-9_-]{43}"))
  }

internal fun pickupCollectProof(data: JSONObject): String? =
  (data.opt("collectProof") as? String)?.takeIf {
    data.optString("state") == "ordered" && data.optString("orderStatus") == "ready" &&
      it.matches(Regex("[0-9]{13}[.][A-Za-z0-9_-]{43}"))
  }

@Composable
internal fun PickupTracking(initialReference: String = "", close: () -> Unit) {
  val session by com.example.ui.model.SessionManager.session.collectAsState()
  key(session.personId) { PickupTrackingContent(close, initialReference) }
}

@Composable
private fun PickupTrackingContent(close: () -> Unit, initialReference: String) {
  val context = LocalContext.current.applicationContext
  var choices by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
  var history by remember { mutableStateOf("") }
  var loading by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  var reference by remember(initialReference) { mutableStateOf(initialReference) }
  LaunchedEffect(Unit) {
    val actor = com.example.ui.model.SessionManager.session.value.personId ?: return@LaunchedEffect
    val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      runCatching { referenceFile(context, actor).readFully().decodeToString() }.getOrNull()
    }
    if (reference.isEmpty() && saved != null && referencePattern.matches(saved)) reference = saved
  }
  var message by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var previous by remember(reference) { mutableStateOf<JSONObject?>(null) }
  var rebuilding by remember(reference) { mutableStateOf(false) }
  if (rebuilding) {
    PickupBasket(close = close, previous = previous)
    return
  }
  var collecting by remember(reference) { mutableStateOf(false) }
  var proof by remember(reference) { mutableStateOf<String?>(null) }
  var report by remember(reference) { mutableStateOf<JSONObject?>(null) }
  var choosing by remember(reference) { mutableStateOf(false) }
  var category by remember(reference) { mutableStateOf("") }
  if (choosing) {
    val dismiss = { choosing = false }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Report a pickup issue") },
      text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
          Text("Send one category to the merchant for $reference. This won’t cancel or refund the order.")
          report?.let { data ->
            pickupReportOptions(data).forEach { (key, label) ->
              TextButton(onClick = { category = key }) { Text(if (category == key) "Selected: $label" else label) }
            }
          }
        }
      },
      dismissButton = { TextButton(onClick = dismiss) { Text("Back") } },
      confirmButton = {
        Button(enabled = category.isNotEmpty(), onClick = {
          val consent = report?.optString("reportProof") ?: return@Button
          val selected = category
          report = null
          choosing = false
          proof = null
          previous = null
          busy = true
          message = "Sending report…"
          val uncertain = "Couldn’t confirm the report. Refresh status before trying again."
          scope.launch {
            try {
              val token = HavenAuthClient.shared(context).getValidAccessToken()
              message = if (token == null) "Sign in again to report an issue." else {
                val payload = JSONObject().put("requestId", reference).put("category", selected)
                  .put("reportProof", consent).put("agree", true)
                val (code, body) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/report", payload.toString(), token)
                if (code == 200 && JSONObject(body).optString("category") == selected)
                  "Report recorded. Refresh status to check merchant acknowledgement."
                else if (code == 400) "Refresh status to confirm your report again."
                else uncertain
              }
            } catch (cancel: CancellationException) {
              throw cancel
            } catch (_: Exception) {
              message = uncertain
            } finally {
              busy = false
            }
          }
        }) { Text("Send report") }
      })
    return
  }
  var confirming by remember(reference) { mutableStateOf(false) }
  if (confirming) {
    AlertDialog(onDismissRequest = { confirming = false },
      title = { Text(if (collecting) "Received your order?" else "Cancel this pickup?") },
      text = { Text(if (collecting) "Only confirm after you receive the food for $reference." else "Checkout reference: $reference. You can only cancel before the kitchen accepts.") },
      dismissButton = { TextButton(onClick = { confirming = false }) { Text(if (collecting) "Not yet" else "Keep order") } },
      confirmButton = {
        Button(onClick = {
          val consent = proof ?: return@Button
          confirming = false
          report = null
          proof = null
          busy = true
          val collection = collecting
          val action = if (collection) "collect" else "cancel"
          val expected = if (collection) "collected" else "cancelled"
          message = if (collection) "Confirming collection…" else "Requesting cancellation…"
          val uncertain = "Couldn’t confirm the update. Refresh status to check your order."
          scope.launch {
            try {
              val token = HavenAuthClient.shared(context).getValidAccessToken()
              message = if (token == null) "Sign in again to check your pickup." else {
                val payload = JSONObject().put("requestId", reference).put("${action}Proof", consent).put("agree", true)
                val (code, body) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/$action", payload.toString(), token)
                when (code) {
                  200 -> {
                    val data = JSONObject(body)
                    if (data.optString("requestId") == reference && data.optString("orderStatus") == expected) {
                      if (collection) {
                        val (confirmation, reorder, reportData) = pickupCollectionResult {
                          HavenNetwork.shared.request("POST", "/api/v1/food/pickup/attempt",
                            JSONObject().put("requestId", reference).toString(), token)
                        }
                        previous = reorder
                        report = reportData
                        confirmation
                      } else "Order cancelled."
                    } else uncertain
                  }
                  400 -> if (collection) "Refresh status to confirm collection again." else "Refresh status to confirm cancellation again."
                  409 -> if (collection) "Check the pickup window and refresh status." else "The kitchen already accepted your order. Refresh status."
                  else -> uncertain
                }
              }
            } catch (cancel: CancellationException) {
              throw cancel
            } catch (_: Exception) {
              message = uncertain
            } finally {
              busy = false
            }
          }
        }) { Text(if (collecting) "Confirm collection" else "Confirm cancellation") }
      })
    return
  }
  AlertDialog(onDismissRequest = close, title = { Text("Track a pickup") }, text = {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedTextField(value = reference, enabled = !busy, singleLine = true,
        label = { Text("Checkout reference") }, modifier = Modifier.testTag("pickup_reference"),
        onValueChange = {
          reference = it.trim()
          message = ""
        })
      Text("Use the 36-character reference from your pickup request.")
      if (com.example.BuildConfig.FOOD_SANDBOX_PAYMENT) {
        TextButton(enabled = !busy && referencePattern.matches(reference), onClick = {
          val actor = com.example.ui.model.SessionManager.session.value.personId ?: return@TextButton
          val checkoutReference = reference
          busy = true
          proof = null
          previous = null
          report = null
          message = "Checking test payment…"
          scope.launch {
            try {
              message = sandboxPickupPayment(context, actor, checkoutReference).message
            } catch (cancel: CancellationException) {
              throw cancel
            } catch (_: Exception) {
              message = "Couldn’t check test payment. Keep your checkout reference and try again."
            } finally {
              busy = false
            }
          }
        }) { Text("Check test payment") }
      }
      if (report != null && !busy) {
        TextButton(onClick = { category = ""; choosing = true }) { Text("Report an issue") }
      }
      if (previous != null && !busy) {
        TextButton(onClick = { rebuilding = true }) { Text("Order again") }
      }
      if (proof != null && !busy) {
        TextButton(onClick = { confirming = true }) { Text(if (collecting) "I received my order" else "Cancel pickup") }
      }
      if (message.isNotEmpty()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
      val loadHistory: (Boolean) -> Unit = { sandbox ->
        loading = true
        choices = emptyList()
        history = "Loading recent checkouts…"
        scope.launch {
          try {
            val token = HavenAuthClient.shared(context).getValidAccessToken()
            if (token == null) {
              history = "Sign in again to see recent checkouts."
              return@launch
            }
            val path = if (sandbox) "sandbox-recent" else "recent"
            val (code, body) = HavenNetwork.shared.request("GET", "/api/v1/food/pickup/$path", bearer = token)
            check(code == 200)
            choices = recentPickupChoices(JSONObject(body))
            history = if (choices.isEmpty()) "No recent pickup checkouts at this branch."
              else if (sandbox) "Choose a checkout, then check test payment. Times are in Lagos time."
              else "Choose a checkout, then check status. Times are in Lagos time."
          } catch (cancel: CancellationException) {
            throw cancel
          } catch (_: Exception) {
            history = "Recent checkouts unavailable. Use your checkout reference."
          } finally {
            loading = false
          }
        }
      }
      TextButton(enabled = !busy && !loading, onClick = { loadHistory(false) }) { Text("Recent pickup checkouts") }
      if (com.example.BuildConfig.FOOD_SANDBOX_PAYMENT) {
        TextButton(enabled = !busy && !loading, onClick = { loadHistory(true) }) { Text("Find a sandbox checkout") }
      }
      if (history.isNotEmpty()) Text(history, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
      choices.forEach { (id, label) ->
        TextButton(enabled = !busy, onClick = {
          reference = id
          message = ""
          proof = null
          report = null
          previous = null
          choices = emptyList()
          history = "Selected $label"
        }) { Text(label) }
      }
    }
  }, confirmButton = {
    Button(enabled = !busy && referencePattern.matches(reference), onClick = {
      busy = true
      report = null
      previous = null
      proof = null
      message = ""
      scope.launch {
        try {
          val token = HavenAuthClient.shared(context).getValidAccessToken()
          message = if (token == null) "Sign in again to check your pickup." else {
            val (code, body) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/attempt",
              JSONObject().put("requestId", reference).toString(), token)
            when (code) {
              200 -> {
                val data = JSONObject(body)
                val status = pickupMessage(data)
                if (com.example.BuildConfig.FOOD_ORDERING) {
                  val receipt = pickupCollectProof(data)
                  collecting = receipt != null
                  proof = receipt ?: pickupCancelProof(data)
                }
                if (com.example.BuildConfig.FOOD_ORDERING) previous = collectedReorder(data)
                if (com.example.BuildConfig.FOOD_ORDERING && pickupReportOptions(data).isNotEmpty()) report = data
                status
              }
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
