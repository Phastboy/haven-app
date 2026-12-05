package com.example.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject

/** One device-local discovery choice, overwritten on selection and erased on off. No history. */
class DiscoveryReferenceStore(context: Context) {
  private val preferences = context.applicationContext.getSharedPreferences("haven_discovery", Context.MODE_PRIVATE)

  fun read(): PlaceCandidate? {
    val raw = preferences.getString("reference", null) ?: return null
    return try {
      val value = JSONObject(raw)
      val label = value.getString("label")
      val near = value.getString("near")
      require(label.isNotBlank() && near.isNotBlank() && near.length <= 1200)
      val captured = if (value.has("capturedAtMillis")) value.getLong("capturedAtMillis") else null
      val accuracy = if (value.has("accuracyMeters")) value.getDouble("accuracyMeters").toFloat() else null
      require(captured == null || captured > 0L)
      require(accuracy == null || (accuracy.isFinite() && accuracy >= 0f))
      PlaceCandidate(label, near, captured, accuracy, value.optBoolean("approximate", false))
    } catch (_: Exception) {
      preferences.edit { remove("reference") }
      null
    }
  }

  fun write(reference: PlaceCandidate?) {
    preferences.edit {
      if (reference == null) remove("reference") else {
        val value = JSONObject().put("label", reference.label).put("near", reference.near)
          .put("approximate", reference.approximate)
        reference.capturedAtMillis?.let { value.put("capturedAtMillis", it) }
        reference.accuracyMeters?.let { value.put("accuracyMeters", it.toDouble()) }
        putString("reference", value.toString())
      }
    }
  }
}
