package com.example

import com.example.data.messaging.transport.sharedListingTitle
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
}
