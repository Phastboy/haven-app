package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.HavenPlacesRepository
import com.example.data.PlaceCandidate
import com.example.location.AndroidDeviceLocationSource
import com.example.location.LocationCapture
import com.example.ui.model.SessionManager

/** Shares offer capture cancellation/permission semantics; never captures on composition. */
@Composable
fun DiscoveryLocationCapture(
  repository: HavenPlacesRepository,
  cancelEpoch: Int,
  onSelected: (PlaceCandidate) -> Unit,
) {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val scope = rememberCoroutineScope()
  val selected by rememberUpdatedState(onSelected)
  val session by SessionManager.session.collectAsState()
  val capture = remember(repository, scope, session.personId) {
    val expectedPerson = session.personId
    LocationCapture(scope, AndroidDeviceLocationSource(context), repository::resolveCurrentLocation,
      { if (SessionManager.session.value.personId == expectedPerson) selected(it) }, validate = { it.near.isNotBlank() && it.label.isNotBlank() })
  }
  val state by capture.state.collectAsState()
  var permissionRequest by remember(capture) { mutableStateOf<Long?>(null) }
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
    permissionRequest?.let { request ->
      permissionRequest = null
      capture.permissionResult(request, grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
        grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
    }
  }
  DisposableEffect(capture, lifecycle) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) { permissionRequest = null; capture.cancel() }
    }
    lifecycle.addObserver(observer)
    onDispose { lifecycle.removeObserver(observer); capture.cancel() }
  }
  LaunchedEffect(cancelEpoch) { permissionRequest = null; capture.cancel() }
  TextButton(enabled = !state.pending, onClick = {
    val request = capture.begin()
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (granted) capture.permissionResult(request, true) else {
      permissionRequest = request
      permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
  }) { Text("Use my current location") }
  if (state.pending) TextButton(onClick = { permissionRequest = null; capture.cancel() }) { Text("Cancel") }
  state.status?.let { Text(it) }
  state.error?.let { Text(it) }
}
