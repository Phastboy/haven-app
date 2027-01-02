package com.example

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.PickupPanel
import com.example.ui.screens.PickupBasket
import com.example.ui.screens.NearbyFoodDialog
import com.example.ui.screens.parseFoodDiscovery
import androidx.compose.runtime.mutableStateOf
import com.example.ui.screens.pickupMenuSearchTerm
import com.example.ui.screens.pickupMessage
import com.example.ui.screens.pickupCollectionResult
import kotlinx.coroutines.runBlocking
import com.example.ui.screens.recentPickupChoices
import com.example.ui.screens.pickupReportOptions
import com.example.ui.screens.reorderCounts
import com.example.ui.screens.pickupCancelProof
import com.example.ui.screens.pickupCollectProof
import com.example.ui.screens.parsePickup
import com.example.ui.screens.checkedReview
import com.example.ui.screens.review
import org.json.JSONObject
import com.example.ui.components.OfferCardSkeleton
import com.example.ui.components.OffersGridSkeleton
import com.example.ui.model.SessionManager
import com.example.ui.theme.HavenTheme
import com.example.ui.theme.ThemeManager
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileScreenRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `food menu search recognizes location intent without putting it in the dish name`() {
    assertEquals("jollof", pickupMenuSearchTerm(" jollof near me "))
    assertEquals("jollof rice", pickupMenuSearchTerm("jollof rice"))
  }

  @Test
  fun `jollof search shows matching dish price and the branch pickup window`() {
    val menu = JSONObject("""{
      "branchId":"main","currency":"NGN",
      "fulfilment":{"method":"pickup","responsible":"buyer","feeMinor":0,"place":"Market Gate",
        "start":"2030-01-01T10:00:00Z","end":"2099-01-01T12:00:00Z"},
      "items":[{"itemId":"rice","name":"Smoky jollof rice","priceMinor":275000},
        {"itemId":"water","name":"Bottled water","priceMinor":5000}]
    }""")
    composeTestRule.setContent { HavenTheme {
      PickupBasket(close = {}, search = "jollof near me", fetch = { menu })
    } }
    composeTestRule.onNodeWithText("Smoky jollof rice · ₦2750.00").assertExists()
    composeTestRule.onNodeWithText("Free pickup · Market Gate").assertExists()
    composeTestRule.onNodeWithText("1 Jan, 11:00 – 1 Jan, 13:00 (Lagos time)").assertExists()
    composeTestRule.onNodeWithTag("add_water").assertDoesNotExist()
  }

  @Test
  fun `nearby food sends the selected reference and turning it off hides distance`() {
    val reference = mutableStateOf("chosen-market")
    var selected = false
    var seenReference: String? = null
    val results = parseFoodDiscovery("""{"dishes":[{
      "name":"Smoky jollof rice","priceMinor":275000,"area":"Market area","distanceMeters":1100,
      "start":"2030-01-01T10:00:00Z","end":"2030-01-01T12:00:00Z","menuAvailable":false
    }]}""")
    composeTestRule.setContent { HavenTheme {
      NearbyFoodDialog("jollof near me", reference.value, "Market", close = {},
        chooseLocation = { selected = true }, turnOff = { reference.value = "off" }, openMenu = {},
        fetch = { query, near ->
          assertEquals("jollof near me", query)
          seenReference = near
          if (near == "off") results.map { it.copy(distanceMeters = null) } else results
        })
    } }
    composeTestRule.onNodeWithText("Smoky jollof rice · ₦2750.00").assertExists()
    composeTestRule.onNodeWithText("Market area · About 1.1 km").assertExists()
    composeTestRule.onNodeWithText("Haven checkout is unavailable at this branch.").assertExists()
    composeTestRule.onNodeWithText("Open pickup menu").assertDoesNotExist()
    composeTestRule.onNodeWithText("Change location").performClick()
    composeTestRule.runOnIdle { assertTrue(selected) }
    composeTestRule.onNodeWithText("Turn off proximity").performClick()
    composeTestRule.onNodeWithText("Market area").assertExists()
    composeTestRule.onNodeWithText("Market area · About 1.1 km").assertDoesNotExist()
    composeTestRule.runOnIdle { assertEquals("off", seenReference) }
  }

  @Test
  fun `collection shows the receipt and stays confirmed if tracking is unavailable`() = runBlocking {
    val (receipt, reorder, report) = pickupCollectionResult {
      200 to """{
        "state":"ordered","orderStatus":"collected","reportProof":"test-proof",
        "reorder":{"branchId":"main","lines":[{"itemId":"tea","quantity":1}]},
        "summary":{"currency":"NGN","collectedAt":"2030-01-01T10:00:00Z","totalMinor":100,
          "lines":[{"name":"Tea","quantity":1,"amountMinor":100}]}
      }"""
    }
    assertTrue(receipt.startsWith("Collection confirmed."))
    assertTrue(receipt.contains("1 × Tea"))
    assertEquals("main", reorder?.optString("branchId"))
    assertEquals("test-proof", report?.optString("reportProof"))
    val (fallback, unavailableReorder, unavailableReport) = pickupCollectionResult { 503 to "" }
    assertEquals(null, unavailableReorder)
    assertEquals(null, unavailableReport)
    assertEquals("Collection confirmed.\nRefresh status to check for your pickup receipt.",
      fallback)
  }

  @Test
  fun `pickup requires unchanged terms and matching basket arithmetic`() {
    val data = JSONObject("""{
      "branchId":"main","currency":"NGN",
      "fulfilment":{"method":"pickup","responsible":"buyer","feeMinor":0,"place":"Gate A",
        "start":"2030-01-01T10:00:00Z","end":"2099-01-01T11:00:00Z"},
      "items":[{"itemId":"a","name":"Rice","priceMinor":12505}],
      "lines":[{"itemId":"a","name":"Rice","quantity":2,"unitMinor":12505,"amountMinor":25010}],
      "totalMinor":25010
    }""")
    val menu = parsePickup(data)
    val basket = mapOf("a" to 2)
    assertEquals(basket, menu.reorderCounts(data))
    assertTrue(runCatching { menu.copy(branch = "other").reorderCounts(data) }.isFailure)
    assertTrue(runCatching { menu.copy(dishes = emptyList()).reorderCounts(data) }.isFailure)
    assertEquals(25010L, menu.review(data, basket))
    val id = java.util.UUID.randomUUID().toString()
    val reviewed = menu.checkedReview(JSONObject().put("requestId", id).put("review", "proof").put("quote", data), basket)
    val confirmation = JSONObject(reviewed.confirmation())
    assertTrue(confirmation.getBoolean("agree"))
    assertEquals("proof", confirmation.getString("review"))
    assertEquals(2, confirmation.length())
    val response = JSONObject().put("state", "ordered").put("requestId", id)
    assertTrue(reviewed.matches(response))
    assertFalse(reviewed.matches(response.put("requestId", "other")))
    assertTrue(runCatching { menu.review(data, mapOf("a" to 1)) }.isFailure)
    assertTrue(runCatching { menu.review(data.put("totalMinor", 1), basket) }.isFailure)
    data.put("totalMinor", 25010).getJSONObject("fulfilment").put("place", "Gate B")
    assertTrue(runCatching { menu.review(data, basket) }.isFailure)
  }

  @Test
  fun `refund requirement remains separate from pickup progress`() {
    val data = JSONObject().put("state", "unknown").put("refundRequired", true)
    assertEquals("This test payment needs a sandbox refund. Keep your checkout reference.", pickupMessage(data))
    data.put("refundProcessed", true)
    assertEquals("Paystack confirmed the sandbox refund.", pickupMessage(data))
    data.remove("refundProcessed")
    data.put("state", "ordered").put("orderStatus", "collected")
    assertTrue(pickupMessage(data).startsWith("Collection confirmed."))
    assertTrue(pickupMessage(data).contains("needs a sandbox refund"))
    data.put("refundRequired", "true")
    assertEquals("Collection confirmed.", pickupMessage(data))
  }

  @Test
  fun `recent pickups preserve references and display Lagos time across midnight`() {
    val id = "11111111-1111-4111-8111-111111111111"
    val row = JSONObject().put("requestId", id).put("orderedAt", "2030-01-01T23:30:00.000Z")
    val data = JSONObject().put("orders", org.json.JSONArray().put(row))
    assertEquals(listOf(id to "2 Jan 2030, 00:30 · 11111111"), recentPickupChoices(data))
    row.put("requestId", "invalid")
    assertTrue(runCatching { recentPickupChoices(data) }.isFailure)
  }

  @Test
  fun `tracking opens natively and never treats placement alone as readiness`() {
    composeTestRule.setContent { HavenTheme { PickupPanel {} } }
    composeTestRule.onNodeWithTag("pickup_track").performClick()
    composeTestRule.onNodeWithTag("pickup_reference").assertExists()
    val order = JSONObject().put("state", "ordered")
    assertTrue(runCatching { pickupMessage(order) }.isFailure)
    val proof = "1700000000000." + "a".repeat(43)
    order.put("orderStatus", "pending")
    assertTrue(pickupCancelProof(order) == null)
    assertEquals(proof, pickupCancelProof(order.put("cancelProof", proof)))
    assertTrue(pickupCancelProof(order.put("orderStatus", "accepted")) == null)
    assertTrue(pickupCollectProof(order.put("collectProof", proof)) == null)
    assertEquals(proof, pickupCollectProof(order.put("orderStatus", "ready")))
    assertTrue(pickupCancelProof(order) == null)
    assertTrue(pickupMessage(order.put("orderStatus", "ready")).contains("Pickup details are unavailable"))
    order.put("pickup", JSONObject().put("place", "Gate A")
      .put("start", "2030-01-01T23:30:00Z").put("end", "2030-01-02T00:30:00Z"))
    assertTrue(pickupMessage(order).contains("Gate A\n2 Jan 2030, 00:30 – 2 Jan 2030, 01:30 (Lagos time)"))
    assertTrue(!pickupMessage(order).contains("Pickup details are unavailable"))
    val before = java.time.Instant.parse("2030-01-01T23:29:59Z")
    val opens = java.time.Instant.parse("2030-01-01T23:30:00Z")
    assertTrue(pickupMessage(order, before).startsWith("Your order is ready. Wait until your pickup window opens"))
    assertTrue(pickupMessage(order, opens).startsWith("Ready for pickup."))
    order.getJSONObject("pickup").put("end", "invalid")
    assertTrue(pickupMessage(order).contains("Pickup details are unavailable"))
    assertEquals("Order cancelled.", pickupMessage(order.put("orderStatus", "cancelled")))
  }

  @Test
  fun `pickup reports distinguish receipt from resolution without trusting arbitrary labels`() {
    val report = JSONObject().put("category", "missing_item").put("acknowledged", false)
    val data = JSONObject().put("state", "ordered").put("orderStatus", "collected")
      .put("reports", org.json.JSONArray().put(report))
    assertTrue(pickupMessage(data).contains("Missing item report — awaiting merchant acknowledgement"))
    assertTrue(pickupReportOptions(data).isEmpty())
    data.put("reportProof", "test")
    assertTrue("missing_item" !in pickupReportOptions(data))
    assertTrue("quality" in pickupReportOptions(data))
    report.put("acknowledged", true)
    assertTrue(pickupMessage(data).contains("acknowledged by merchant"))
    report.put("acknowledged", "true")
    assertEquals("Collection confirmed.", pickupMessage(data))
    report.put("category", "private").put("acknowledged", true)
    assertEquals("Collection confirmed.", pickupMessage(data))
  }

  @Test
  fun `session manager handles sign in and display name formatting`() {
    SessionManager.signInPerson("person-1", "Adaeze Obi", "adaeze")
    val session = SessionManager.session.value

    assertTrue(session.isAuthenticated)
    assertEquals("person-1", session.personId)
    assertEquals("Adaeze Obi", session.displayName)
    assertEquals("A", session.initial)
  }

  @Test
  fun `session manager sign out clears user state`() {
    SessionManager.signInPerson("person-1", "Adaeze Obi", "adaeze")
    assertTrue(SessionManager.session.value.isAuthenticated)

    SessionManager.signOut()
    val session = SessionManager.session.value
    assertFalse(session.isAuthenticated)
    assertEquals(null, session.email)
  }

  @Test
  fun `theme manager updates modes between system light and dark`() {
    ThemeManager.setMode(ThemeMode.LIGHT)
    assertEquals(ThemeMode.LIGHT, ThemeManager.themeMode)

    ThemeManager.setMode(ThemeMode.DARK)
    assertEquals(ThemeMode.DARK, ThemeManager.themeMode)

    ThemeManager.setMode(ThemeMode.SYSTEM)
    assertEquals(ThemeMode.SYSTEM, ThemeManager.themeMode)
  }

  @Test
  fun `offer card skeleton renders with correct test tag`() {
    composeTestRule.setContent {
      HavenTheme {
        OfferCardSkeleton()
      }
    }

    composeTestRule.onNodeWithTag("offer_card_skeleton").assertExists()
  }

  @Test
  fun `saved offers screen renders with back button and title`() {
    composeTestRule.setContent {
      HavenTheme {
        com.example.ui.screens.SavedOffersScreen(
          onBack = {},
          onBrowseOffers = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("saved_offers_screen").assertExists()
    composeTestRule.onNodeWithTag("saved_offers_back_button").assertExists()
    composeTestRule.onNodeWithTag("saved_offers_title").assertExists()
  }

  @Test
  fun `following screen renders with back button and title`() {
    composeTestRule.setContent {
      HavenTheme {
        com.example.ui.screens.FollowingScreen(
          onBack = {},
          onDiscoverOffers = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("following_screen").assertExists()
    composeTestRule.onNodeWithTag("following_back_button").assertExists()
    composeTestRule.onNodeWithTag("following_title").assertExists()
  }

  @Test
  fun `my offers screen renders with back button and create action`() {
    composeTestRule.setContent {
      HavenTheme {
        com.example.ui.screens.MyOffersScreen(
          onBack = {},
          onCreateOffer = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("my_offers_screen").assertExists()
    composeTestRule.onNodeWithTag("my_offers_back_button").assertExists()
    composeTestRule.onNodeWithTag("my_offers_title").assertExists()
    composeTestRule.onNodeWithTag("create_offer_action_button", useUnmergedTree = true).assertExists()
  }
}
