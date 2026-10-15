package com.alperen.spendcraft.core.ui

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * iOS "large title" davranışı: başlık sol altta büyük başlar, scroll ile küçülerek
 * üst ortaya süzülür.
 *
 * Önceki uygulama `collapsedFraction > 0.5f` eşiğinde yükseklik ve hizalamayı bir
 * anda değiştiriyordu (zıplama) ve her karede fontSize'ı yeniden hesaplayıp tüm
 * ekranı recompose ediyordu. Burada konum ve ölçek `collapsedFraction` ile sürekli
 * interpole edilir; state yalnızca layout/draw aşamasında okunduğu için scroll
 * sırasında recomposition olmaz.
 *
 * `LargeTopAppBar` ile aynı `Box` içinde, `Modifier.matchParentSize()` ile kullanılır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsingLargeTitle(
    title: String,
    collapsedFraction: () -> Float,
    modifier: Modifier = Modifier
) {
    val color = LocalContentColor.current
    Layout(
        content = {
            Text(
                text = title,
                fontSize = ExpandedTitleSizeSp.sp,
                lineHeight = (ExpandedTitleSizeSp + 6f).sp,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        modifier = modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets)
    ) { measurables, constraints ->
        val startPadding = 16.dp.roundToPx()
        val bottomPadding = 12.dp.roundToPx()
        val actionsReserve = 96.dp.roundToPx()

        val placeable = measurables.first().measure(
            Constraints(maxWidth = (constraints.maxWidth - startPadding - actionsReserve).coerceAtLeast(0))
        )
        val areaWidth = constraints.maxWidth
        val areaHeight = constraints.maxHeight

        layout(areaWidth, areaHeight) {
            val f = collapsedFraction().coerceIn(0f, 1f)
            val scale = 1f + (CollapsedTitleSizeSp / ExpandedTitleSizeSp - 1f) * f
            val scaledW = placeable.width * scale
            val scaledH = placeable.height * scale

            val expandedX = startPadding.toFloat()
            val collapsedX = (areaWidth - scaledW) / 2f
            val expandedY = (areaHeight - bottomPadding - placeable.height).toFloat()
            val collapsedY = (areaHeight - scaledH) / 2f

            placeable.placeWithLayer(
                x = (expandedX + (collapsedX - expandedX) * f).roundToInt(),
                y = (expandedY + (collapsedY - expandedY) * f).roundToInt()
            ) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

private const val ExpandedTitleSizeSp = 34f
private const val CollapsedTitleSizeSp = 17f
