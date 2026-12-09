package com.wtiaw.looplog.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Rounded warm surface card with subtle warm-tinted elevation in Light mode
 * and subtle warm-tone border contrast in Dark mode.
 */
@Composable
fun LoopLogCard(
    modifier: Modifier = Modifier,
    shape: Shape = LoopLogTheme.shapes.card,
    containerColor: Color = LoopLogTheme.colors.surface,
    border: BorderStroke? = if (LoopLogTheme.colors.isDark) {
        BorderStroke(1.dp, LoopLogTheme.colors.borderSubtle)
    } else {
        null
    },
    elevation: Dp = if (LoopLogTheme.colors.isDark) 4.dp else 6.dp,
    contentPadding: PaddingValues = PaddingValues(LoopLogTheme.spacing.cardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LoopLogTheme.colors
    val cardModifier = modifier
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = colors.cardShadow,
            spotColor = colors.cardShadow,
        )
        .clip(shape)
        .background(containerColor, shape)
        .then(if (border != null) Modifier.border(border, shape) else Modifier)
        .then(
            if (onClick != null) {
                Modifier.clickable(role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        )
        .padding(contentPadding)

    Box(modifier = cardModifier) {
        CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
            content()
        }
    }
}

/**
 * Descriptor for a tab inside [LoopLogFloatingBottomBar].
 */
@Immutable
data class NavTabItem(
    val id: String,
    val label: String,
    val activeColor: Color? = null,
    val pillColor: Color? = null,
    val icon: @Composable (isSelected: Boolean, tint: Color) -> Unit,
)

/**
 * Floating pill navigation bar supporting 2–4 dynamic tabs.
 *
 * Renders a persistent sliding capsule indicator whose offset and width both
 * animate via [LoopLogMotion.bottomNavSpring] whenever [selectedTabId] or [tabs] changes.
 */
@Composable
fun LoopLogFloatingBottomBar(
    tabs: List<NavTabItem>,
    selectedTabId: String,
    onTabSelected: (NavTabItem) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 62.dp,
) {
    if (tabs.isEmpty()) return

    val colors = LoopLogTheme.colors
    val shapes = LoopLogTheme.shapes
    val typography = LoopLogTheme.typography
    val barPadding = 6.dp

    val selectedIndex = tabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0)
    val selectedTab = tabs[selectedIndex]
    val targetPillColor = selectedTab.pillColor ?: colors.habitSoft
    val animatedPillColor by animateColorAsState(
        targetValue = targetPillColor,
        label = "NavPillColor",
    )

    val border = BorderStroke(
        width = 1.dp,
        color = if (colors.isDark) colors.borderStrong else colors.borderSubtle,
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(
                elevation = if (colors.isDark) 16.dp else 14.dp,
                shape = shapes.bottomBar,
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            ),
        shape = shapes.bottomBar,
        color = colors.surface,
        border = border,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(barPadding),
        ) {
            val slotWidth = maxWidth / tabs.size
            val targetOffset = slotWidth * selectedIndex

            val animatedOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = LoopLogMotion.bottomNavSpring(Dp.VisibilityThreshold),
                label = "NavPillOffset",
            )
            val animatedWidth by animateDpAsState(
                targetValue = slotWidth,
                animationSpec = LoopLogMotion.bottomNavSpring(Dp.VisibilityThreshold),
                label = "NavPillWidth",
            )

            // Persistent sliding capsule indicator
            Box(
                modifier = Modifier
                    .offset(x = animatedOffset)
                    .width(animatedWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(25.dp))
                    .background(animatedPillColor),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab.id == selectedTab.id
                    val targetTint = if (isSelected) {
                        tab.activeColor ?: colors.habit
                    } else {
                        colors.textSecondary
                    }
                    val tint by animateColorAsState(
                        targetValue = targetTint,
                        label = "NavTabTint_${tab.id}",
                    )
                    val iconScale = remember { Animatable(1f) }
                    LaunchedEffect(isSelected) {
                        if (isSelected) {
                            iconScale.snapTo(0.86f)
                            iconScale.animateTo(
                                targetValue = 1f,
                                animationSpec = LoopLogMotion.jellyCheckSpring(),
                            )
                        }
                    }

                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(25.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onTabSelected(tab) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale.value
                                scaleY = iconScale.value
                            },
                        ) {
                            tab.icon(isSelected, tint)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = typography.caption.copy(
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Unified 4-state habit matrix cell states.
 */
enum class LoopCheckState {
    DONE,
    TODAY_TODO,
    MISSED,
    REST,
}

/**
 * Unified 4-state Loop habit check cell supporting single-tap today toggle and
 * long-press past backfill with jelly bounce + animated checkmark draw.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoopCheckCell(
    state: LoopCheckState,
    modifier: Modifier = Modifier,
    accentColor: Color = LoopLogTheme.colors.habit,
    size: Dp = 30.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    val colors = LoopLogTheme.colors
    val shape = LoopLogTheme.shapes.checkCell
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.84f else 1f,
        animationSpec = LoopLogMotion.jellyCheckSpring(),
        label = "LoopCheckPressScale",
    )

    val jellyScale = remember { Animatable(1f) }
    var previousState by remember { mutableStateOf(state) }
    val checkDrawProgress = remember { Animatable(if (state == LoopCheckState.DONE) 1f else 0f) }

    LaunchedEffect(state) {
        if (state == LoopCheckState.DONE && previousState != LoopCheckState.DONE) {
            jellyScale.snapTo(0.86f)
            checkDrawProgress.snapTo(0f)
            checkDrawProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 220),
            )
            jellyScale.animateTo(
                targetValue = 1f,
                animationSpec = LoopLogMotion.jellyCheckSpring(),
            )
        } else if (state == LoopCheckState.DONE) {
            checkDrawProgress.snapTo(1f)
        } else {
            checkDrawProgress.snapTo(0f)
        }
        previousState = state
    }

    val combinedScale = pressScale * jellyScale.value
    val isInteractive = onClick != null || onLongClick != null

    val cellModifier = modifier
        .size(size)
        .graphicsLayer {
            scaleX = combinedScale
            scaleY = combinedScale
        }
        .clip(shape)
        .then(
            if (isInteractive) {
                Modifier.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Checkbox,
                    onClick = { onClick?.invoke() },
                    onLongClick = if (onLongClick != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick.invoke()
                        }
                    } else {
                        null
                    },
                )
            } else {
                Modifier
            },
        )
        .then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else {
                Modifier
            },
        )

    Box(
        modifier = cellModifier,
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            LoopCheckState.DONE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accentColor, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    CheckmarkAnimatedIcon(
                        progress = checkDrawProgress.value,
                        size = size * 0.48f,
                        tint = colors.onAccent,
                    )
                }
            }

            LoopCheckState.TODAY_TODO -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cornerPx = 11.dp.toPx().coerceAtMost(this.size.minDimension / 2f)
                    val strokePx = 1.5.dp.toPx()
                    val inset = strokePx / 2f
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.14f),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(
                            this.size.width - strokePx,
                            this.size.height - strokePx,
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(
                            width = strokePx,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                            ),
                            cap = StrokeCap.Round,
                        ),
                    )
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val arm = this.size.minDimension * 0.18f
                    drawLine(
                        color = accentColor,
                        start = Offset(cx - arm, cy),
                        end = Offset(cx + arm, cy),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = accentColor,
                        start = Offset(cx, cy - arm),
                        end = Offset(cx, cy + arm),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            LoopCheckState.MISSED -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surfaceMuted, shape),
                )
            }

            LoopCheckState.REST -> {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.surfaceRest, shape),
                ) {
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f
                    val halfDash = this.size.minDimension * 0.16f
                    drawLine(
                        color = colors.textMuted,
                        start = Offset(cx - halfDash, cy),
                        end = Offset(cx + halfDash, cy),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * Visual variants for [LoopLogPillButton].
 */
enum class LoopLogButtonStyle {
    PRIMARY,
    SOFT,
    SOFT_OUTLINED,
    MUTED,
    SURFACE,
}

/**
 * Warm Soft rounded pill button supporting solid primary, soft-filled,
 * soft-outlined secondary (for non-primary workout templates), muted, and crisp surface variants.
 */
@Composable
fun LoopLogPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LoopLogButtonStyle = LoopLogButtonStyle.PRIMARY,
    accentColor: Color = LoopLogTheme.colors.habit,
    softAccentColor: Color = LoopLogTheme.colors.habitSoft,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tapBounce = remember { Animatable(1f) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.93f else 1f,
        animationSpec = LoopLogMotion.jellyCheckSpring(),
        label = "PillButtonPressScale",
    )
    val scale = pressScale * tapBounce.value

    val containerColor = when (style) {
        LoopLogButtonStyle.PRIMARY -> accentColor
        LoopLogButtonStyle.SOFT -> softAccentColor
        LoopLogButtonStyle.SOFT_OUTLINED -> softAccentColor
        LoopLogButtonStyle.MUTED -> colors.surfaceMuted
        LoopLogButtonStyle.SURFACE -> colors.surface
    }
    val contentColor = when (style) {
        LoopLogButtonStyle.PRIMARY -> colors.onAccent
        LoopLogButtonStyle.SOFT -> accentColor
        LoopLogButtonStyle.SOFT_OUTLINED -> accentColor
        LoopLogButtonStyle.MUTED -> colors.textPrimary
        LoopLogButtonStyle.SURFACE -> colors.textPrimary
    }
    val border = when (style) {
        LoopLogButtonStyle.SOFT_OUTLINED -> BorderStroke(1.5.dp, accentColor.copy(alpha = 0.34f))
        else -> null
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = contentColor.copy(alpha = 0.25f)),
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        tapBounce.snapTo(0.91f)
                        tapBounce.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
                    }
                    onClick()
                },
            ),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Unified subtle circular `···` edit/manage affordance placed consistently in the
 * top-right of every editable card or row across Habits, Train, and Body screens.
 */
@Composable
fun LoopLogMoreEditButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "编辑",
    containerColor: Color = LoopLogTheme.colors.surfaceMuted,
    contentColor: Color = LoopLogTheme.colors.textSecondary,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val tapBounce = remember { Animatable(1f) }
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = LoopLogMotion.jellyCheckSpring(),
        label = "MoreEditPressScale",
    )
    val scale = pressScale * tapBounce.value

    Box(
        modifier = modifier
            .size(28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = contentColor.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        tapBounce.snapTo(0.88f)
                        tapBounce.animateTo(1f, animationSpec = LoopLogMotion.jellyCheckSpring())
                    }
                    onClick()
                },
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val r = 1.4.dp.toPx()
            val cy = size.height / 2f
            drawCircle(color = contentColor, radius = r, center = Offset(size.width * 0.22f, cy))
            drawCircle(color = contentColor, radius = r, center = Offset(size.width * 0.50f, cy))
            drawCircle(color = contentColor, radius = r, center = Offset(size.width * 0.78f, cy))
        }
    }
}

/**
 * Unified Warm Soft left-swipe-to-reveal container exposing primary "编辑" and
 * optional 2-tap-safe "删除" action pills on the right edge without blocking vertical scroll.
 */
@Composable
fun LoopLogSwipeActionContainer(
    onEdit: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    editLabel: String = "编辑",
    deleteLabel: String = "删除",
    content: @Composable () -> Unit,
) {
    val colors = LoopLogTheme.colors
    val typography = LoopLogTheme.typography
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val actionTrayWidthDp = if (onDelete != null) 136.dp else 72.dp
    val actionTrayWidthPx = with(density) { actionTrayWidthDp.toPx() }
    val offsetX = remember { Animatable(0f) }
    var confirmDelete by remember { mutableStateOf(false) }

    val revealFraction = (-offsetX.value / actionTrayWidthPx).coerceIn(0f, 1f)

    fun closeTray() {
        confirmDelete = false
        scope.launch {
            offsetX.animateTo(0f, animationSpec = LoopLogMotion.bottomNavSpring())
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        if (revealFraction > 0.02f) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(horizontal = 6.dp)
                    .graphicsLayer {
                        alpha = revealFraction
                        val scale = 0.88f + 0.12f * revealFraction
                        scaleX = scale
                        scaleY = scale
                    },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.habit)
                        .clickable(role = Role.Button) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            closeTray()
                            onEdit()
                        }
                        .padding(horizontal = 15.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = editLabel,
                        style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.onAccent,
                    )
                }

                if (onDelete != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (confirmDelete) colors.danger else colors.danger.copy(alpha = 0.88f))
                            .clickable(role = Role.Button) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (confirmDelete) {
                                    closeTray()
                                    onDelete()
                                } else {
                                    confirmDelete = true
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (confirmDelete) "确认" else deleteLabel,
                            style = typography.label.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-actionTrayWidthPx * 1.12f, 0f)
                            offsetX.snapTo(next)
                            if (next > -8f && confirmDelete) confirmDelete = false
                        }
                    },
                    onDragStopped = { velocity ->
                        val shouldOpen = velocity < -420f || offsetX.value < -actionTrayWidthPx * 0.42f
                        if (shouldOpen) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else {
                            confirmDelete = false
                        }
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = if (shouldOpen) -actionTrayWidthPx else 0f,
                                animationSpec = LoopLogMotion.bottomNavSpring(),
                            )
                        }
                    },
                )
                .then(
                    if (revealFraction > 0.08f) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { closeTray() }
                    } else {
                        Modifier
                    },
                ),
        ) {
            content()
        }
    }
}

@Preview(showBackground = true, name = "Components - Light")
@Composable
private fun LoopLogComponentsLightPreview() {
    LoopLogTheme(darkTheme = false) {
        ComponentsPreviewBody()
    }
}

@Preview(showBackground = true, name = "Components - Dark")
@Composable
private fun LoopLogComponentsDarkPreview() {
    LoopLogTheme(darkTheme = true) {
        ComponentsPreviewBody()
    }
}

@Composable
private fun ComponentsPreviewBody() {
    val colors = LoopLogTheme.colors
    var selectedTab by remember { mutableStateOf("habits") }
    var todayState by remember { mutableStateOf(LoopCheckState.TODAY_TODO) }
    var tapCount by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        NavTabItem(
            id = "habits",
            label = "习惯",
            activeColor = colors.habit,
            pillColor = colors.habitSoft,
        ) { _, tint -> HabitCheckIcon(size = 18.dp, tint = tint) },
        NavTabItem(
            id = "train",
            label = "训记",
            activeColor = colors.workout,
            pillColor = colors.workoutSoft,
        ) { _, tint -> DumbbellIcon(size = 18.dp, tint = tint) },
        NavTabItem(
            id = "body",
            label = "身体",
            activeColor = colors.habit,
            pillColor = colors.habitSoft,
        ) { _, tint -> BodyTrendIcon(size = 18.dp, tint = tint) },
        NavTabItem(
            id = "track",
            label = "轨迹",
            activeColor = colors.habit,
            pillColor = colors.habitSoft,
        ) { _, tint ->
            TrackCalendarDotsIcon(
                showTrainDot = true,
                showBodyDot = true,
                size = 18.dp,
                tint = tint,
            )
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.canvas)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LoopLogCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "LoopCheckCell 4 States ($tapCount)",
                    style = LoopLogTheme.typography.titleSm,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopCheckCell(state = LoopCheckState.DONE, accentColor = colors.habit)
                    LoopCheckCell(
                        state = todayState,
                        accentColor = colors.habit,
                        onClick = {
                            todayState = if (todayState == LoopCheckState.DONE) {
                                LoopCheckState.TODAY_TODO
                            } else {
                                LoopCheckState.DONE
                            }
                            tapCount++
                        },
                    )
                    LoopCheckCell(state = LoopCheckState.MISSED)
                    LoopCheckCell(state = LoopCheckState.REST)
                }
                WaterWaveProgressBar(progress = 0.72f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoopLogPillButton(
                        text = "+ 新建",
                        onClick = {},
                        style = LoopLogButtonStyle.PRIMARY,
                        accentColor = colors.habit,
                    )
                    LoopLogPillButton(
                        text = "开练",
                        onClick = {},
                        style = LoopLogButtonStyle.SOFT_OUTLINED,
                        accentColor = colors.workout,
                        softAccentColor = colors.workoutSoft,
                    )
                    LoopLogPillButton(
                        text = "动作库",
                        onClick = {},
                        style = LoopLogButtonStyle.MUTED,
                    )
                }
            }
        }

        LoopLogFloatingBottomBar(
            tabs = tabs,
            selectedTabId = selectedTab,
            onTabSelected = { selectedTab = it.id },
        )
    }
}
