package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.HavenColors

/** Opens Android's share sheet; copying is the fallback if no share activity is installed. */
@Composable
fun SharePublicLinkButton(url: String, title: String, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  IconButton(modifier = modifier.testTag("share_public_link"), onClick = {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, url)
      putExtra(Intent.EXTRA_SUBJECT, title)
    }
    try {
      context.startActivity(Intent.createChooser(intent, "Share"))
    } catch (_: ActivityNotFoundException) {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      clipboard.setPrimaryClip(ClipData.newPlainText(title, url))
      Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
    }
  }) {
    Icon(Icons.Outlined.Share, contentDescription = "Share", tint = HavenColors.TextPrimary)
  }
}
