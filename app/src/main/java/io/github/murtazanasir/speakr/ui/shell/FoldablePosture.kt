package io.github.murtazanasir.speakr.ui.shell

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo

enum class LayoutWidthClass {
    COMPACT, // < 600dp: standard phone, folded Fold cover screen
    MEDIUM,  // 600..839dp: portrait foldable / small tablet
    EXPANDED, // >= 840dp: unfolded Pixel Fold (841dp), tablets (1280dp)
}

sealed interface FoldingPosture {
    data object Normal : FoldingPosture
    data class Book(val hingeWidthPx: Int, val isSeparating: Boolean) : FoldingPosture
    data class Tabletop(val hingeHeightPx: Int, val isSeparating: Boolean) : FoldingPosture
}

@Immutable
data class AdaptiveLayoutState(
    val widthDp: Dp = 411.dp,
    val heightDp: Dp = 891.dp,
    val posture: FoldingPosture = FoldingPosture.Normal,
) {
    val widthClass: LayoutWidthClass
        get() = when {
            widthDp >= 840.dp -> LayoutWidthClass.EXPANDED
            widthDp >= 600.dp -> LayoutWidthClass.MEDIUM
            else -> LayoutWidthClass.COMPACT
        }

    val useNavigationRail: Boolean get() = widthClass != LayoutWidthClass.COMPACT
    val showTwoPaneListDetail: Boolean
        get() = widthDp >= 720.dp || posture is FoldingPosture.Book
    val showSplitDetailPanels: Boolean
        get() = widthDp >= 1040.dp
    val isTabletop: Boolean
        get() = posture is FoldingPosture.Tabletop
    val listPaneWeight: Float
        get() = when {
            posture is FoldingPosture.Book -> 0.48f
            widthDp >= 1100.dp -> 0.34f
            else -> 0.42f
        }
}

val LocalAdaptiveLayout = staticCompositionLocalOf { AdaptiveLayoutState() }

fun WindowLayoutInfo.toFoldingPosture(): FoldingPosture {
    val fold = displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
        ?: return FoldingPosture.Normal
    return when {
        fold.orientation == FoldingFeature.Orientation.VERTICAL &&
            (fold.state == FoldingFeature.State.HALF_OPENED || fold.isSeparating) ->
            FoldingPosture.Book(hingeWidthPx = fold.bounds.width(), isSeparating = fold.isSeparating)

        fold.orientation == FoldingFeature.Orientation.HORIZONTAL &&
            fold.state == FoldingFeature.State.HALF_OPENED ->
            FoldingPosture.Tabletop(hingeHeightPx = fold.bounds.height(), isSeparating = fold.isSeparating)

        else -> FoldingPosture.Normal
    }
}
