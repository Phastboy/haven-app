package com.example

import com.example.data.EditorImage
import com.example.data.OfferFormOptions
import com.example.ui.model.OfferEditorState
import com.example.ui.model.OfferEditorViewModel
import org.junit.Assert.*
import org.junit.Test

class OfferEditorValidationTest {
  private fun valid() = OfferEditorState(
    title = "House in Ibadan", description = "A house available for rent.", category = "housing-real-estate",
    price = "150000", currency = "NGN", images = listOf(EditorImage(url = "content://photo")),
    options = OfferFormOptions(listOf("housing-real-estate" to "Housing & real estate"), listOf("NGN"), emptyList(), ""), loading = false
  )
  @Test fun lostUploadAcknowledgementKeepsTheConfirmedPhoto() {
    val pending = EditorImage(url = "content://photo", uploadId = "stable-upload")
    val existing = EditorImage(id = "existing", url = "https://cdn/existing")
    val uploaded = EditorImage(id = "uploaded", url = "https://cdn/offers/offer/stable-upload")
    val recovered = OfferEditorViewModel.reconcileUploadedImages(listOf(existing, pending), listOf(existing, uploaded))
    assertEquals(listOf("existing", "uploaded"), recovered.map { it.id })
    assertEquals(existing, recovered.first())
    assertEquals(listOf(pending), OfferEditorViewModel.reconcileUploadedImages(listOf(pending), emptyList()))
  }
  @Test fun restoredR2UploadsKeepDraftOrderAcrossStorageLayouts() {
    val first = EditorImage(url = "content://first")
    val second = EditorImage(url = "content://second")
    val legacy = EditorImage(id = "a", url = "https://cdn/offers/o/${first.uploadId}/t_detail.webp")
    val nested = EditorImage(id = "b", url = "https://cdn/offers/o/attempt/${second.uploadId}/t_detail.webp?version=1")
    val remote = listOf(nested, legacy)
    assertEquals(listOf(legacy, nested), OfferEditorViewModel.reconcileUploadedImages(listOf(first, second), remote))
    assertEquals(nested, OfferEditorViewModel.confirmedUpload(second, remote, setOf("a", "b")))
  }

  @Test fun uploadIdentityRequiresAnExactPathSegment() {
    val pending = EditorImage(url = "content://pending")
    val key = pending.uploadId
    val unrelated = listOf("other?next=/$key", "prefix-$key/t_detail.webp", "$key/other/t_detail.webp",
      "other%2F$key", "other#/$key").mapIndexed { index, path -> EditorImage(id = "$index", url = "https://cdn/$path") }
    assertEquals(listOf(pending), OfferEditorViewModel.reconcileUploadedImages(listOf(pending), unrelated))
    assertNull(OfferEditorViewModel.confirmedUpload(pending, unrelated, emptySet()))
    assertEquals(unrelated.first(), OfferEditorViewModel.confirmedUpload(pending, unrelated.take(1), emptySet()))
  }

  @Test fun existingPrivateOffersCanSaveWithoutBeingPublished() {
    assertNull(OfferEditorViewModel.validate(valid().copy(images = emptyList(), allowPrivateSave = true)))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(images = emptyList(), allowPrivateSave = false)))
  }
  @Test fun acceptsFreeAndPaidOffersWithoutRequiringLocation() {
    assertNull(OfferEditorViewModel.validate(valid()))
    assertNull(OfferEditorViewModel.validate(valid().copy(price = "0")))
  }
  @Test fun rejectsInvalidMoneyAndMissingPicturesBeforeSubmitting() {
    for (price in listOf("-1", "1.5", "", "2147483648")) assertNotNull(OfferEditorViewModel.validate(valid().copy(price = price)))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(images = emptyList())))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(images = List(6) { EditorImage(url = "content://photo/$it") })))
  }
  @Test fun usesBackendCharacterBoundsIncludingUnicode() {
    assertNull(OfferEditorViewModel.validate(valid().copy(title = "🏡".repeat(50))))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(title = "a".repeat(51))))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(description = "short")))
    assertNotNull(OfferEditorViewModel.validate(valid().copy(category = "invented")))
  }
}
