package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.auth.HavenAuthClient
import com.example.data.HavenOfferEditorRepository
import com.example.data.OfferFulfilment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun SellerFulfilmentDialog(
  id: String, repository: HavenOfferEditorRepository, suggestedPlace: String?, onClose: () -> Unit
) {
  val scope = rememberCoroutineScope()
  var snapshot by remember(id) { mutableStateOf<OfferFulfilment?>(null) }
  var pickup by remember(id) { mutableStateOf(false) }
  var delivery by remember(id) { mutableStateOf(false) }
  var place by remember(id) { mutableStateOf("") }
  var pickupTiming by remember(id) { mutableStateOf("") }
  var coverage by remember(id) { mutableStateOf("") }
  var deliveryTiming by remember(id) { mutableStateOf("") }
  var policy by remember(id) { mutableStateOf("free") }
  var amount by remember(id) { mutableStateOf("") }
  var currency by remember(id) { mutableStateOf("NGN") }
  var busy by remember(id) { mutableStateOf(true) }
  var message by remember(id) { mutableStateOf("") }
  var reload by remember(id) { mutableIntStateOf(0) }
  LaunchedEffect(id, reload) {
    busy = true
    message = ""
    try {
      val loaded = repository.loadFulfilment(id)
      val pickupData = loaded.options?.optJSONObject("pickup")
      val deliveryData = loaded.options?.optJSONObject("delivery")
      val fee = deliveryData?.optJSONObject("fee")
      pickup = pickupData != null
      delivery = deliveryData != null
      place = pickupData?.optString("place") ?: suggestedPlace.orEmpty()
      pickupTiming = pickupData?.optString("timing").orEmpty()
      coverage = deliveryData?.optString("coverage").orEmpty()
      deliveryTiming = deliveryData?.optString("timing").orEmpty()
      policy = fee?.optString("policy") ?: "free"
      amount = fee?.optInt("minor")?.takeIf { it > 0 }?.let {
        java.math.BigDecimal.valueOf(it.toLong(), 2).toPlainString()
      }.orEmpty()
      currency = fee?.optString("currency", "NGN") ?: "NGN"
      snapshot = loaded
    } catch (cancel: CancellationException) {
      throw cancel
    } catch (_: Exception) {
      message = "Couldn’t load fulfilment options."
    } finally {
      busy = false
    }
  }
  AlertDialog(
    onDismissRequest = { if (!busy) onClose() },
    title = { Text("Fulfilment options") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (busy) LinearProgressIndicator()
        if (message.isNotEmpty()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (snapshot != null) {
          Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
              value = pickup, enabled = !busy, role = Role.Checkbox, onValueChange = { pickup = it }
            ),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Checkbox(pickup, onCheckedChange = null, enabled = !busy)
            Text("Offer pickup", Modifier.padding(start = 8.dp))
          }
          if (pickup) {
            OutlinedTextField(place, { place = it }, enabled = !busy, label = { Text("Confirmed pickup place") })
            OutlinedTextField(pickupTiming, { pickupTiming = it }, enabled = !busy, label = { Text("Pickup timing") })
          }
          Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
              value = delivery, enabled = !busy, role = Role.Checkbox, onValueChange = { delivery = it }
            ),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Checkbox(delivery, onCheckedChange = null, enabled = !busy)
            Text("Offer seller delivery", Modifier.padding(start = 8.dp))
          }
          if (delivery) {
            OutlinedTextField(coverage, { coverage = it }, enabled = !busy, label = { Text("Delivery coverage") })
            OutlinedTextField(deliveryTiming, { deliveryTiming = it }, enabled = !busy, label = { Text("Delivery timing") })
            Column(Modifier.selectableGroup()) {
              listOf("free" to "Free", "flat" to "Flat fee", "negotiated" to "Negotiated").forEach { (value, label) ->
                Row(
                  Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                    selected = policy == value, enabled = !busy, role = Role.RadioButton, onClick = { policy = value }
                  ),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  RadioButton(policy == value, onClick = null, enabled = !busy)
                  Text(label, Modifier.padding(start = 8.dp))
                }
              }
            }
            if (policy == "flat") {
              OutlinedTextField(amount, { amount = it }, enabled = !busy, label = { Text("Delivery fee") })
              OutlinedTextField(currency, { currency = it }, enabled = !busy, label = { Text("Fee currency (such as NGN)") })
            }
          }
        } else if (!busy) {
          TextButton(onClick = { reload++ }) { Text("Reload options") }
        }
      }
    },
    dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Close") } },
    confirmButton = {
      TextButton(enabled = !busy && snapshot != null, onClick = save@{
        val loaded = snapshot ?: return@save
        val fee = JSONObject().put("policy", policy)
        if (delivery && policy == "flat") {
          val minor = runCatching { amount.trim().toBigDecimal().movePointRight(2).intValueExact() }.getOrNull()
          if (minor == null || minor <= 0) {
            message = "Enter a positive fee with up to two decimal places."
            return@save
          }
          fee.put("minor", minor).put("currency", currency.trim().uppercase(java.util.Locale.ROOT))
        }
        val options = if (pickup || delivery) JSONObject()
          .put("pickup", if (pickup) JSONObject().put("place", place).put("timing", pickupTiming) else JSONObject.NULL)
          .put("delivery", if (delivery) JSONObject().put("coverage", coverage).put("timing", deliveryTiming)
            .put("fee", fee) else JSONObject.NULL)
        else null
        busy = true
        scope.launch {
          try {
            repository.saveFulfilment(id, loaded.copy(options = options))
            onClose()
          } catch (cancel: CancellationException) {
            throw cancel
          } catch (error: HavenAuthClient.HttpException) {
            message = when (error.statusCode) {
              409 -> "Options changed. Close and reopen this editor before saving again."
              400 -> "Check the selected methods, timing and fees."
              else -> "Couldn’t confirm the update. Reopen the editor to check."
            }
            if (error.statusCode == 409) snapshot = null
          } catch (_: Exception) {
            message = "Couldn’t confirm the update. Reopen the editor to check."
          } finally {
            busy = false
          }
        }
      }) { Text("Save") }
    }
  )
}
