package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HavenColors

/** Solid neutral loading placeholder; no gradient or animated overlay. */
@Composable
fun Modifier.placeholderBackground(
  shape: Shape = RoundedCornerShape(8.dp)
): Modifier = clip(shape).background(HavenColors.SurfaceContainer)

/** Loading preserves the square cover and exactly three text rows of FeedOfferCard. */
@Composable
fun OfferCardSkeleton(modifier: Modifier = Modifier) {
  Column(modifier.fillMaxWidth().testTag("offer_card_skeleton")) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).placeholderBackground(RoundedCornerShape(12.dp)))
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth(0.9f).height(18.dp).placeholderBackground())
    Spacer(Modifier.height(4.dp))
    Box(Modifier.fillMaxWidth(0.65f).height(16.dp).placeholderBackground())
    Spacer(Modifier.height(4.dp))
    Box(Modifier.fillMaxWidth(0.75f).height(16.dp).placeholderBackground())
  }
}

/**
 * 2-column Grid of Skeleton Cards for the Offers Feed
 */
@Composable
fun OffersGridSkeleton(
  modifier: Modifier = Modifier,
  itemCount: Int = 6
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    val rows = (itemCount + 1) / 2
    for (i in 0 until rows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(modifier = Modifier.weight(1f)) {
          OfferCardSkeleton()
        }
        Box(modifier = Modifier.weight(1f)) {
          if (i * 2 + 1 < itemCount) {
            OfferCardSkeleton()
          }
        }
      }
    }
  }
}
