package com.example.location

import com.example.data.PlaceCandidate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryLocationCaptureTest {
  private val point = CapturedLocation(6.5, 3.4, 150f, true, capturedAtMillis = 123456L)

  @Test fun `discovery captures once after a tap and permission and never refreshes itself`() = runTest {
    var acquisitions = 0
    var selected: PlaceCandidate? = null
    val capture = LocationCapture<PlaceCandidate>(this, { acquisitions++; point }, {
      PlaceCandidate("Yaba", "fixed-reference", it.capturedAtMillis, it.accuracyMeters, it.approximate)
    }, { selected = it })
    runCurrent()
    assertEquals(0, acquisitions)
    val request = capture.begin()
    assertEquals(0, acquisitions)
    capture.permissionResult(request, true)
    runCurrent()
    assertEquals(1, acquisitions)
    assertEquals(123456L, selected?.capturedAtMillis)
    assertEquals(150f, selected?.accuracyMeters)
    advanceTimeBy(86_400_000)
    runCurrent()
    assertEquals(1, acquisitions)
    assertEquals("fixed-reference", selected?.near)
  }

  @Test fun `manual replacement rejects a late discovery lookup and stale permission callback`() = runTest {
    val response = CompletableDeferred<PlaceCandidate>()
    val manual = PlaceCandidate("Manual choice", "manual-reference")
    var selected = manual
    var acquisitions = 0
    val capture = LocationCapture<PlaceCandidate>(this, { acquisitions++; point }, {
      withContext(NonCancellable) { response.await() }
    }, { selected = it })
    val request = capture.begin()
    capture.permissionResult(request, true)
    runCurrent()
    capture.cancel()
    response.complete(PlaceCandidate("Late device choice", "late-reference"))
    runCurrent()
    capture.permissionResult(request, true)
    runCurrent()
    assertEquals(manual, selected)
    assertEquals(1, acquisitions)
    assertFalse(capture.state.value.pending)
  }
}
