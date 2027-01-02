package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.network.HavenNetwork
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

internal data class Dish(val id: String, val name: String, val price: Long)
internal data class PickupMenu(val branch: String, val place: String, val start: Instant,
  val end: Instant, val dishes: List<Dish>)

private fun JSONObject.text(key: String) = (get(key) as String).also { require(it.isNotBlank()) }
private fun JSONObject.amount(key: String) = (get(key) as Number).toString().toLong().also {
  require(it in 1L..9007199254740991L)
}

internal fun parsePickup(data: JSONObject, quote: Boolean = false): PickupMenu {
  val terms = data.getJSONObject("fulfilment")
  require(data.text("currency") == "NGN" && terms.text("method") == "pickup" &&
    terms.text("responsible") == "buyer" && terms.get("feeMinor") == 0)
  val start = Instant.parse(terms.text("start"))
  val end = Instant.parse(terms.text("end"))
  require(start < end && end > Instant.now())
  val rows = data.getJSONArray(if (quote) "lines" else "items")
  val dishes = List(rows.length()) { i ->
    val row = rows.getJSONObject(i)
    Dish(row.text("itemId"), row.text("name"), row.amount(if (quote) "unitMinor" else "priceMinor"))
  }
  require(dishes.isNotEmpty() && dishes.distinctBy { it.id }.size == dishes.size)
  return PickupMenu(data.text("branchId"), terms.text("place"), start, end, dishes)
}

internal fun PickupMenu.review(data: JSONObject, counts: Map<String, Int>): Long {
  val selected = dishes.filter { it.id in counts }
  val current = parsePickup(data, true)
  require(current.copy(dishes = selected) == copy(dishes = selected))
  require(current.dishes.toSet() == selected.toSet() && selected.size == counts.size)
  val rows = data.getJSONArray("lines")
  var total = 0L
  current.dishes.forEachIndexed { i, dish ->
    val row = rows.getJSONObject(i)
    val qty = counts.getValue(dish.id)
    require(qty in 1..99 && row.amount("quantity") == qty.toLong())
    val amount = row.amount("amountMinor")
    require(amount == dish.price * qty)
    total += amount
  }
  require(total == data.amount("totalMinor"))
  return total
}

internal fun price(minor: Long) = "₦" + BigDecimal.valueOf(minor, 2).toPlainString()

private suspend fun fetchPickup(body: String?): JSONObject {
  val action = if (body == null) "menu" else "quote"
  val (code, json) = HavenNetwork.shared.request(if (body == null) "GET" else "POST",
    "/api/v1/food/pickup/$action", body)
  require(code == 200)
  val envelope = JSONObject(json)
  return envelope.getJSONObject(action).apply {
    if (body == null) put("guestWebCheckout", envelope.opt("guestWebCheckout") == true)
  }
}

internal fun PickupMenu.reorderCounts(previous: JSONObject): Map<String, Int> {
  require(previous.getString("branchId") == branch)
  val lines = previous.getJSONArray("lines")
  require(lines.length() in 1..50)
  return buildMap {
    for (i in 0 until lines.length()) {
      val line = lines.getJSONObject(i)
      val id = line.text("itemId")
      val qty = line.get("quantity") as Int
      require(qty in 1..99 && dishes.any { it.id == id } && !containsKey(id))
      put(id, qty)
    }
  }
}

internal fun pickupMenuSearchTerm(query: String): String =
  query.trim().replace(Regex("\\s+near\\s+me$", RegexOption.IGNORE_CASE), "").trim()

@Composable
internal fun PickupBasket(close: () -> Unit, previous: JSONObject? = null, search: String = "", fetch: suspend (String?) -> JSONObject = ::fetchPickup) {
  val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
  val actor = com.example.ui.model.SessionManager.session.collectAsState().value.personId
  val ordering = com.example.BuildConfig.FOOD_ORDERING && actor != null
  var guestWebCheckout by remember { mutableStateOf(false) }
  var browserUnavailable by remember { mutableStateOf(false) }
  fun openGuestPickup(recovery: Boolean) {
    browserUnavailable = try {
      val url = HavenNetwork.shared.pickupWebUrl(recovery)
      context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      false
    } catch (_: ActivityNotFoundException) {
      true
    }
  }
  var review by remember { mutableStateOf<PickupReview?>(null) }
  val scope = rememberCoroutineScope()
  var menu by remember { mutableStateOf<PickupMenu?>(null) }
  var counts by remember { mutableStateOf(emptyMap<String, Int>()) }
  var total by remember { mutableStateOf<Long?>(null) }
  var busy by remember { mutableStateOf(true) }
  var failed by remember { mutableStateOf(false) }
  var restoreFailed by remember { mutableStateOf(false) }
  fun load(current: PickupMenu?) {
    busy = true
    failed = false
    restoreFailed = false
    total = null
    scope.launch {
      try {
        if (current == null) {
          val payload = fetch(null)
          val fresh = parsePickup(payload)
          guestWebCheckout = payload.opt("guestWebCheckout") == true
          menu = fresh
          counts = if (previous == null) emptyMap() else {
            val restored = runCatching { fresh.reorderCounts(previous) }.getOrNull()
            restoreFailed = restored == null
            restored.orEmpty()
          }
        } else {
          val lines = JSONArray()
          counts.forEach { (id, count) ->
            lines.put(JSONObject().put("itemId", id).put("quantity", count))
          }
          val body = JSONObject().put("branchId", current.branch).put("lines", lines)
          if (ordering && actor != null) {
            review = current.checkedReview(checkoutRequest(context, actor, "review", body.toString()), counts)
          } else total = current.review(fetch(body.toString()), counts)
        }
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (_: Exception) {
        failed = true
      } finally {
        busy = false
      }
    }
  }
  LaunchedEffect(Unit) { load(null) }
  var guestRecoveryEnabled by remember { mutableStateOf(false) }
  LaunchedEffect(actor) {
    guestRecoveryEnabled = false
    if (actor == null) {
      guestRecoveryEnabled = try {
        val (status, body) = HavenNetwork.shared.request("GET", "/api/v1/food/pickup/guest-recovery")
        status == 200 && JSONObject(body).opt("enabled") == true
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (_: Exception) {
        false
      }
    }
  }
  val current = menu
  var menuSearch by remember(search) { mutableStateOf(search) }
  val term = pickupMenuSearchTerm(menuSearch)
  val time = remember { DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH).withZone(ZoneId.of("Africa/Lagos")) }
  val checked = review
  if (checked != null && current != null && actor != null) {
    PickupConfirmation(actor, checked, current, counts,
      "${time.format(current.start)} – ${time.format(current.end)} (Lagos time)", edit = { review = null },
      refreshMenu = {
        review = null
        menu = null
        load(null)
      }, close = close)
    return
  }
  AlertDialog(onDismissRequest = close, title = { Text("Pickup menu") }, text = {
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (current != null) {
        item {
          if (previous != null) Text("Review current items, prices and pickup details before ordering again.")
          OutlinedTextField(menuSearch, { menuSearch = it }, label = { Text("Search available dishes") }, singleLine = true)
          Text("Available at the configured pickup branch. Check the location before ordering.")
          Text("Free pickup · ${current.place}")
          Text("${time.format(current.start)} – ${time.format(current.end)} (Lagos time)")
          if (actor == null && guestWebCheckout) {
            Text("Review your basket on Haven web before paying.")
            TextButton(enabled = !busy && !failed, onClick = { openGuestPickup(false) }) { Text("Order on Haven web") }
          } else if (!ordering) Text("Estimate only. Ordering is not open yet.")
        }
        val matches = current.dishes.filter { it.name.contains(term, ignoreCase = true) }
        if (matches.isEmpty()) item { Text("No available dishes match this search.") }
        items(matches, key = { it.id }) { dish ->
          val qty = counts[dish.id] ?: 0
          Text("${dish.name} · ${price(dish.price)}")
          Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton(enabled = !busy && qty > 0, onClick = {
              total = null
              counts = if (qty == 1) counts - dish.id else counts + (dish.id to qty - 1)
            }, modifier = Modifier.semantics { contentDescription = "Remove one ${dish.name}" }) { Text("−") }
            Text(qty.toString())
            TextButton(enabled = !busy && qty < 99 && (qty > 0 || counts.size < 50), onClick = {
              total = null
              counts = counts + (dish.id to qty + 1)
            }, modifier = Modifier.testTag("add_${dish.id}").semantics { contentDescription = "Add one ${dish.name}" }) { Text("+") }
          }
        }
      }
    }
  }, confirmButton = {
    Column {
      if (actor == null && (guestRecoveryEnabled || guestWebCheckout)) {
        TextButton(onClick = { openGuestPickup(true) }) { Text("Track with a guest recovery code") }
      }
      if (browserUnavailable) Text("No browser could open Haven.")
      if (busy) Text("Checking availability…")
      if (restoreFailed) Text("Couldn’t restore the full basket. Choose items from the current menu.")
      if (failed) Text("Couldn’t verify this menu. Reload to check current prices and stock.")
      total?.let { Text("Pickup total · ${price(it)}") }
      if (failed) TextButton(onClick = { load(null) }) { Text("Reload menu") }
      else if (current != null) Button(enabled = !busy && counts.isNotEmpty(),
        onClick = { load(current) }, modifier = Modifier.testTag("pickup_quote")) { Text(if (ordering) "Review pickup" else "Check total") }
    }
  }, dismissButton = { TextButton(onClick = close) { Text("Back") } })
}
