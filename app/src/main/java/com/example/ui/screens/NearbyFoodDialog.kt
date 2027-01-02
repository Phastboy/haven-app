package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.network.HavenNetwork
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class FoodDiscoveryDish(
  val name: String, val priceMinor: Long, val area: String, val distanceMeters: Double?,
  val start: Instant, val end: Instant, val menuAvailable: Boolean
)

internal fun parseFoodDiscovery(body: String): List<FoodDiscoveryDish> {
  val dishes = JSONObject(body).getJSONArray("dishes")
  require(dishes.length() <= 20)
  return List(dishes.length()) { index ->
    val dish = dishes.getJSONObject(index)
    FoodDiscoveryDish(dish.getString("name"), dish.getLong("priceMinor"), dish.getString("area"),
      if (dish.isNull("distanceMeters")) null else dish.getDouble("distanceMeters"),
      Instant.parse(dish.getString("start")), Instant.parse(dish.getString("end")),
      dish.getBoolean("menuAvailable"))
  }
}

private suspend fun fetchFoodDiscovery(query: String, near: String?): List<FoodDiscoveryDish> {
  val body = JSONObject().put("query", query).put("near", near ?: JSONObject.NULL)
  val (status, response) = HavenNetwork.shared.request("POST", "/api/v1/food/pickup/discovery", body.toString())
  check(status == 200)
  return parseFoodDiscovery(response)
}

@Composable
internal fun NearbyFoodDialog(
  query: String, near: String?, label: String?, close: () -> Unit,
  chooseLocation: () -> Unit, turnOff: () -> Unit, openMenu: (String) -> Unit,
  fetch: suspend (String, String?) -> List<FoodDiscoveryDish> = ::fetchFoodDiscovery
) {
  var dishes by remember(query, near) { mutableStateOf<List<FoodDiscoveryDish>?>(null) }
  var failed by remember(query, near) { mutableStateOf(false) }
  val referenceActive = !near.isNullOrBlank() && near != "off"
  LaunchedEffect(query, near) {
    try {
      dishes = fetch(query, near)
    } catch (cancel: CancellationException) {
      throw cancel
    } catch (_: Exception) {
      failed = true
    }
  }
  val clock = remember { DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH).withZone(ZoneId.of("Africa/Lagos")) }
  AlertDialog(onDismissRequest = close, title = { Text("Food pickup results") }, text = {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(if (referenceActive) "Within about 10 km of ${label ?: "your selected location"}"
        else "Proximity is off. Choose a location to find nearby dishes.")
      TextButton(onClick = chooseLocation) { Text(if (referenceActive) "Change location" else "Choose location") }
      if (referenceActive) TextButton(onClick = turnOff) { Text("Turn off proximity") }
      when {
        failed -> {
          Text("Food search is temporarily unavailable.")
          TextButton(onClick = { openMenu(query) }) { Text("Browse configured pickup menu") }
        }
        dishes == null -> Text("Checking available dishes…")
        dishes.isNullOrEmpty() -> Text("No available dishes match this search.")
        else -> LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          items(dishes.orEmpty()) { dish ->
            Text("${dish.name} · ${price(dish.priceMinor)}")
            val distance = dish.distanceMeters?.let {
              " · About " + String.format(Locale.ENGLISH, "%.1f km", it / 1000)
            }.orEmpty()
            Text(dish.area + distance)
            Text("Pickup ${clock.format(dish.start)} – ${clock.format(dish.end)} (Lagos time)")
            if (dish.menuAvailable) {
              TextButton(onClick = { openMenu(dish.name) }) { Text("Open pickup menu") }
            } else {
              Text("Haven checkout is unavailable at this branch.")
            }
          }
        }
      }
    }
  }, confirmButton = { TextButton(onClick = close) { Text("Close") } })
}
