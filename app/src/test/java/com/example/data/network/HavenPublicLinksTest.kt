package com.example.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HavenPublicLinksTest {
  @Test fun `public routes have no session or discovery state`() {
    assertEquals("https://haven-1-l032.onrender.com/offers/silk-ab12", HavenPublicLinks.offer("silk-ab12"))
    assertEquals("https://haven-1-l032.onrender.com/profiles/pelumi", HavenPublicLinks.profile("pelumi"))
  }
  @Test fun `untrusted identifiers cannot add query fragments or paths`() {
    listOf("", "//example.com", "abc?token=secret", "abc#fragment", "../abc", "abc/def").forEach { value ->
      assertThrows(IllegalArgumentException::class.java) { HavenPublicLinks.offer(value) }
      assertThrows(IllegalArgumentException::class.java) { HavenPublicLinks.profile(value) }
    }
  }
}
