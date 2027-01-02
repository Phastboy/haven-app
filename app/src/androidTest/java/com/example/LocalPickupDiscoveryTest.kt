package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.network.HavenCioClient
import com.example.data.network.HavenNetwork
import com.example.ui.screens.NearbyFoodDialog
import com.example.ui.screens.parseFoodDiscovery
import com.example.ui.theme.HavenTheme
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalPickupDiscoveryTest {
  @get:Rule val compose = createComposeRule()

  @Test
  fun showsPickupDishFromLocalHaven() {
    val arguments = InstrumentationRegistry.getArguments()
    assumeTrue("Requires the disposable pickup stack", arguments.getString("localPickupDiscovery") == "true")
    val near = requireNotNull(arguments.getString("pickupNear"))
    val name = requireNotNull(arguments.getString("pickupDish"))
    val query = requireNotNull(arguments.getString("pickupQuery"))
    val network = HavenNetwork(HavenCioClient.client, "http://127.0.0.1:3901")

    compose.setContent {
      HavenTheme {
        NearbyFoodDialog(
          query, near, null, close = {}, chooseLocation = {}, turnOff = {}, openMenu = {},
          fetch = { term, reference ->
            val body = JSONObject().put("query", term).put("near", reference ?: JSONObject.NULL)
            val (status, response) = network.request("POST", "/api/v1/food/pickup/discovery", body.toString())
            check(status == 200) { "Local pickup discovery returned HTTP $status" }
            parseFoodDiscovery(response)
          },
        )
      }
    }
    compose.waitUntil(timeoutMillis = 20_000) {
      compose.onAllNodes(androidx.compose.ui.test.hasText(name, substring = true))
        .fetchSemanticsNodes().size == 1
    }
    compose.onNodeWithText(name, substring = true).assertIsDisplayed()
    compose.onNodeWithText("Open pickup menu").assertIsDisplayed()
  }
}
