package com.trangnx.ttsbrowser.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Spacing scale on a 4 dp grid. Use these instead of literal dp in new code. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/** Minimum height of a full-width tappable row (settings, voice choices). */
val MinRowHeight = 64.dp

/** A row of an options sheet ([com.trangnx.ttsbrowser.ui.common.OptionsSheet]) and its leading icon. */
val OptionRowHeight = 60.dp
val OptionIconSize = 22.dp

/** The number box beside a slider ([com.trangnx.ttsbrowser.ui.common.SliderField]). */
val NumberFieldWidth = 64.dp
val NumberFieldHeight = 40.dp

/** SliderField: round thumb and thin track, like the mockup's plain range input. */
val SliderThumbSize = 20.dp
val SliderTrackHeight = 4.dp

/** Tab bar at the bottom of the tabs, and the pill behind the selected tab's icon. */
val TabBarHeight = 80.dp
val TabIndicatorWidth = 56.dp
val TabIndicatorHeight = 30.dp

/** Mini player above the tab bar, and its round play/pause button. */
val MiniPlayerHeight = 64.dp
val MiniPlayButtonSize = 48.dp

/** Chapter progress line along the top edge of the mini player. */
val ProgressLineThin = 2.dp

/** Title row at the top of a tab ("Thư viện"). */
val TopBarHeight = 56.dp

/** Progress line under the text of a running task (the library's download card), and the chapter
 * progress along the top of the reader's TTS bar. */
val ProgressLineMedium = 3.dp

/** Sleep timer pill in the reader's top bar while a timer runs. */
val TimerPillHeight = 32.dp

/** A duration cell of the sleep timer sheet's grid. */
val TimerCellHeight = 64.dp

/** Small wait inside a row or card. */
val InlineSpinnerSize = 24.dp
val InlineSpinnerStroke = 2.dp

/** Cover of the library's "Nghe tiếp" card, and the small cover of a list row (3:4). */
val ContinueCoverWidth = 84.dp
val ContinueCoverHeight = 112.dp
val ListCoverWidth = 56.dp

/** Tick on a cover whose story has chapters downloaded for offline reading. */
val CoverTickSize = 20.dp

/** Round badge behind the icon of an empty state, and the numbered circles of its steps. */
val EmptyStateBadgeSize = 88.dp
val EmptyStateIconSize = 40.dp
val StepNumberSize = 26.dp

/** Tallest a [com.trangnx.ttsbrowser.ui.common.MenuField] menu gets (about five choices); more scroll. */
val MenuMaxHeight = 320.dp

/** Outline of a focused [com.trangnx.ttsbrowser.ui.common.AppTextField] with focusOutline. */
val FocusOutlineWidth = 2.dp

/** Field for a count typed on the number pad (chapters to download). */
val NumberEntryWidth = 120.dp

/** Shortest [com.trangnx.ttsbrowser.ui.common.FullScreenDialog] that still pins its actions at the bottom. */
val PinnedActionsMinHeight = 280.dp

/** Hairline used for card outlines and table dividers. */
val Hairline = 1.dp

/**
 * Radius grows with the size of the thing: chips and fields 10, cards 14, sheets and floating bars
 * 20, dialogs 28. Buttons and the floating "Đọc" action are full pills (M3 default for buttons).
 */
internal val ZenPaperShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Spinner beside a chapter row's step; smaller than [InlineSpinnerSize] so it fits the step icon. */
val SmallSpinnerSize = 20.dp

/** Smallest tappable area of an icon or a row action (Material accessibility minimum). */
val MinTouchTarget = 48.dp

/** Outline of the selected swatch (reader colours), thicker than [Hairline] so it reads as chosen. */
val SelectionOutlineWidth = 3.dp

/**
 * Largest system font scale followed by text in a fixed space (tab bar labels, the chapter badge on a
 * cover); past it they would wrap or cut. Use with [com.trangnx.ttsbrowser.ui.common.MaxFontScale].
 */
const val FixedSpaceMaxFontScale = 1.5f

/** Narrowest cover of the library grid: three columns on a 360–412 dp wide phone, more in landscape. */
val GridCoverMinWidth = 96.dp
