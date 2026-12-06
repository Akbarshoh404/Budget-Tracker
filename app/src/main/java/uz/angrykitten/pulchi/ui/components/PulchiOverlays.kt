package uz.angrykitten.pulchi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import uz.angrykitten.pulchi.ui.glass.GlassShapes
import uz.angrykitten.pulchi.ui.theme.PulchiTheme

/**
 * Glass sheet. The sheet is its own window, so it can't blur the screen behind it —
 * instead it carries its own faint aurora so the glass controls on it have colour
 * to refract, in light mode as much as in dark.
 *
 * The container is opaque: a translucent sheet let the screen underneath (e.g. Home's
 * transaction rows) ghost through and slide under the fields while scrolling, and left the
 * strip under the sheet (gesture-bar inset) see-through grey, which is what showed during the
 * swipe-home animation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulchiBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PulchiTheme.colors
    val sheetBase = if (colors.isDark) colors.surface1 else Color(0xFFF7F5FF)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = sheetBase,
        scrimColor = colors.scrim,
        shape = GlassShapes.sheet,
        tonalElevation = 0.dp,
        dragHandle = null,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(remember { NoUpwardSheetOverscroll() })
                .glassPanel(GlassShapes.sheet, elevation = 0.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 10.dp, bottom = 10.dp)
                    .width(40.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.contentTertiary.copy(alpha = 0.35f))
            )
            content()
        }
    }
}

/**
 * Swallows the upward scroll / fling a list inside the sheet has left over once it hits its
 * end. Without this the sheet itself took that leftover: it rode up past its resting position
 * and snapped back on every swipe up (keypad and Save button jumping). Downward leftovers still
 * pass through, so pulling down from the top of the content keeps dismissing the sheet.
 */
private class NoUpwardSheetOverscroll : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y < 0f) Velocity(0f, available.y) else Velocity.Zero
}
