package com.example

import com.example.data.messaging.transport.sharedListingTitle
import com.example.data.messaging.transport.sharedListingPath
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedListingTest {
  @Test fun sharesKeepTheirOwnContextAlongsideTheNote() {
    val message = JSONObject().put("body", "How about this one?")
    assertNull(message.sharedListingTitle())
    val share = JSONObject().put("title", "Lagos")
    message.put("share", share)
    for ((kind, label) in mapOf("offer" to "Offer", "venue" to "Venue or stay", "journey" to "Journey", "event" to "Event")) {
      share.put("kind", kind)
      assertEquals("$label · Lagos", message.sharedListingTitle())
      assertEquals("How about this one?", message.getString("body"))
    }
    share.put("kind", "unknown")
    assertNull(message.sharedListingTitle())
    share.put("kind", "event").put("title", JSONObject.NULL)
    assertNull(message.sharedListingTitle())
  }

  @Test fun linksStayBoundToTheSharedListingAndDeparture() {
    val share = JSONObject().put("kind", "journey").put("id", "j1").put("departure_id", "run-2")
    val message = JSONObject().put("share", share)
    fun path(value: String): String? {
      share.put("url", value)
      return message.sharedListingPath()
    }
    val selected = "/journeys/j1/departures/run-2"
    assertEquals(selected, path(selected))
    for (bad in listOf("/journeys/j1", "/journeys/j1/departures/run-1", "/journeys/j2/departures/run-2",
      "https://example.org$selected", "/$selected", "$selected?token=test", "$selected#other", "/journeys/../checkout")) {
      assertNull(path(bad))
    }
    share.remove("departure_id")
    assertEquals("/journeys/j1", path("/journeys/j1"))
    share.put("kind", "offer")
    assertEquals("/offers/oak-desk", path("/offers/oak-desk"))
    assertNull(path("/offers/oak-desk/departures/run-2"))
    share.put("kind", "venue")
    assertEquals("/venues/j1", path("/venues/j1"))
    share.put("kind", "event")
    assertEquals("/events/j1", path("/events/j1"))
    share.put("id", "checkout")
    assertNull(path("/events/checkout"))
  }
}
