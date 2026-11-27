package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.DiscoveryReferenceStore
import com.example.data.PlaceCandidate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DiscoveryReferenceStoreTest {
  private val context: Context get() = ApplicationProvider.getApplicationContext()
  @Before fun reset() { context.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE).edit().clear().commit() }

  @Test fun `one confirmed reference survives recreation and explicit off erases it`() {
    val selected = PlaceCandidate("Yaba", "reference-one", 123456L, 150f, true)
    DiscoveryReferenceStore(context).write(selected)
    assertEquals(selected, DiscoveryReferenceStore(context).read())
    val manual = PlaceCandidate("Ibadan", "reference-two")
    DiscoveryReferenceStore(context).write(manual)
    assertEquals(manual, DiscoveryReferenceStore(context).read())
    val keys = context.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE).all.keys
    assertEquals(setOf("reference"), keys)
    DiscoveryReferenceStore(context).write(null)
    assertNull(DiscoveryReferenceStore(context).read())
    assertTrue(context.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE).all.isEmpty())
  }

  @Test fun `corrupted saved data is discarded without acquiring another location`() {
    context.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE).edit().putString("reference", "invalid JSON").commit()
    assertNull(DiscoveryReferenceStore(context).read())
    assertTrue(context.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE).all.isEmpty())
  }
}
