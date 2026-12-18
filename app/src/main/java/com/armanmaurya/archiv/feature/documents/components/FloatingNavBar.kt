package com.armanmaurya.archiv.feature.documents.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

private val FloatingNavShape = RoundedCornerShape(32.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberMorphShape(
    startPolygon: RoundedPolygon,
    endPolygon: RoundedPolygon,
    progress: Float,
): Shape {
    val morph = remember(startPolygon, endPolygon) { Morph(startPolygon, endPolygon) }
    return remember(morph, progress) {
        object : Shape {
            private var workPath: Path? = null
            private var lastSize = Size.Unspecified

            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density,
            ): Outline {
                if (size != lastSize || workPath == null) {
                    lastSize = size
                    workPath = Path()
                } else {
                    workPath!!.rewind()
                }
                val path = workPath!!
                morph.toPath(progress = progress, path = path)
                val scaleMatrix = Matrix().apply { scale(x = size.width, y = size.height) }
                path.transform(scaleMatrix)
                path.translate(size.center - path.getBounds().center)
                return Outline.Generic(path)
            }
        }
    }
}

// ── Nav destinations ─────────────────────────────────────────────────────────

enum class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DOCUMENTS("Library", Icons.Filled.Description, Icons.Outlined.Description),
    RECENTS("Recent", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

// ── Root composable ───────────────────────────────────────────────────────────

/**
 * Centered pill nav bar with an expandable FAB on the right.
 * Mirrors the layout from the Remember app by bikram-agarwal.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomBarWithFab(
    currentDestination: NavDestination,
    onNavigate: (NavDestination) -> Unit,
    onOpenScanner: () -> Unit,
    onImportPdf: () -> Unit,
    onClearRecents: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var fabExpanded by rememberSaveable { mutableStateOf(false) }

    CenteredPillWithSideFab(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                bottom = navBarPadding + 16.dp,
                start = 16.dp,
                end = 16.dp,
            ),
        pill = {
            // ── Centred pill nav bar ──────────────────────────────────────────────
        Surface(
            shape = FloatingNavShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 0.dp,
            tonalElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavDestination.entries.forEach { dest ->
                    NavPill(
                        destination = dest,
                        isSelected = dest == currentDestination,
                        onClick = {
                            fabExpanded = false
                            onNavigate(dest)
                        },
                    )
                }
            }
        }
        },
        fab = {
            // ── Expandable FAB menu (opens upward) ──
            Column(horizontalAlignment = Alignment.End) {
            // Speed-dial items
            AnimatedVisibility(
                visible = fabExpanded && currentDestination != NavDestination.RECENTS,
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    expandFrom = Alignment.Bottom,
                ),
                exit = fadeOut(tween(120)) + shrinkVertically(
                    animationSpec = tween(150),
                    shrinkTowards = Alignment.Bottom,
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    FabMenuItem(
                        icon = Icons.Filled.UploadFile,
                        label = "Import File",
                        onClick = {
                            fabExpanded = false
                            onImportPdf()
                        },
                    )
                    FabMenuItem(
                        icon = Icons.Filled.CameraAlt,
                        label = "Scan",
                        onClick = {
                            fabExpanded = false
                            onOpenScanner()
                        },
                    )
                }
            }

            // The toggle FAB itself
            val isRecents = currentDestination == NavDestination.RECENTS
            val fabRotation by animateFloatAsState(
                targetValue = if (fabExpanded && !isRecents) 45f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "fabRotation",
            )
            val fabMorphProgress by animateFloatAsState(
                targetValue = if (fabExpanded && !isRecents) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "fabMorphProgress",
            )
            val fabShape = if (isRecents) {
                CircleShape
            } else {
                rememberMorphShape(
                    startPolygon = MaterialShapes.Cookie4Sided,
                    endPolygon = MaterialShapes.Circle,
                    progress = fabMorphProgress,
                )
            }
            val fabContainerColor by animateColorAsState(
                targetValue = if (fabExpanded && !isRecents)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.primaryContainer,
                animationSpec = tween(220),
                label = "fabContainerColor",
            )
            val fabContentColor by animateColorAsState(
                targetValue = if (fabExpanded && !isRecents)
                    MaterialTheme.colorScheme.onPrimary
                else
                    MaterialTheme.colorScheme.onPrimaryContainer,
                animationSpec = tween(220),
                label = "fabContentColor",
            )

            FloatingActionButton(
                onClick = {
                    if (isRecents) {
                        onClearRecents()
                    } else {
                        fabExpanded = !fabExpanded
                    }
                },
                shape = fabShape,
                containerColor = fabContainerColor,
                contentColor = fabContentColor,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 4.dp,
                    focusedElevation = 2.dp,
                    hoveredElevation = 3.dp,
                ),
            ) {
                Icon(
                    imageVector = if (isRecents) Icons.Filled.DeleteSweep else Icons.Filled.Add,
                    contentDescription = if (isRecents) "Clear History" else if (fabExpanded) "Close" else "Add",
                    modifier = Modifier.graphicsLayer { rotationZ = fabRotation },
                )
            }
        }
        }
    )
}

// ── Speed-dial item ───────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FabMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val cookieShape = MaterialShapes.Cookie4Sided.toShape()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        // Label chip
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        // Mini FAB
        SmallFloatingActionButton(
            onClick = onClick,
            shape = cookieShape,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(2.dp, 4.dp, 2.dp, 3.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// ── Nav pill item ─────────────────────────────────────────────────────────────

@Composable
private fun NavPill(
    destination: NavDestination,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val targetBg = if (isSelected) MaterialTheme.colorScheme.background
    else androidx.compose.ui.graphics.Color.Transparent
    val targetContent = if (isSelected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onPrimary

    val background by animateColorAsState(targetBg, tween(220), label = "navBg")
    val contentColor by animateColorAsState(targetContent, tween(220), label = "navContent")

    val interactionSource = remember { MutableInteractionSource() }
    var pressed by remember { mutableStateOf(false) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> pressed = true
                is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
            }
        }
    }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "pressScale",
    )

    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(CircleShape)
            .background(background)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = if (isSelected) 20.dp else 16.dp, vertical = 12.dp)
            .animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedContent(
            targetState = isSelected,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f, animationSpec = spring(Spring.DampingRatioMediumBouncy)))
                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.7f, animationSpec = tween(120)))
            },
            label = "navIcon",
        ) { sel ->
            Icon(
                imageVector = if (sel) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = if (sel) null else destination.label,
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        }
        AnimatedVisibility(
            visible = isSelected,
            enter = fadeIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) +
                expandHorizontally(animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), expandFrom = Alignment.Start) +
                scaleIn(initialScale = 0.8f, animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)),
            exit = fadeOut(tween(120)) +
                shrinkHorizontally(animationSpec = tween(150), shrinkTowards = Alignment.Start) +
                scaleOut(targetScale = 0.8f, animationSpec = tween(120)),
        ) {
            Text(
                text = destination.label,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// ── Custom Layout ─────────────────────────────────────────────────────────────

@Composable
fun CenteredPillWithSideFab(
    pill: @Composable () -> Unit,
    fab: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 16.dp,
    fabCoreSize: Dp = 56.dp,
) {
    Layout(
        content = {
            Box { pill() }
            Box { fab() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0)
        val pillPlaceable = measurables[0].measure(looseConstraints)
        val fabPlaceable = measurables[1].measure(looseConstraints)

        val width = constraints.maxWidth
        val height = maxOf(pillPlaceable.height, fabPlaceable.height)

        layout(width, height) {
            // Center the pill exactly in the available width
            var pillX = (width - pillPlaceable.width) / 2
            
            // Align the entire FAB column to the far right
            val fabX = width - fabPlaceable.width

            // The physical FAB button at the bottom is consistently 56dp wide.
            // Check for overlap against this core width instead of the expanded column width.
            val gapPx = gap.roundToPx()
            val fabCorePx = fabCoreSize.roundToPx()
            val coreFabLeftEdge = width - fabCorePx
            
            // Check if they overlap. If yes, shift the pill to the left.
            if (pillX + pillPlaceable.width + gapPx > coreFabLeftEdge) {
                pillX = coreFabLeftEdge - gapPx - pillPlaceable.width
            }
            // Ensure pill doesn't overflow to the left edge
            if (pillX < 0) {
                pillX = 0
            }

            // Align vertically to the bottom
            val pillY = height - pillPlaceable.height
            val fabY = height - fabPlaceable.height

            pillPlaceable.placeRelative(pillX, pillY)
            fabPlaceable.placeRelative(fabX, fabY)
        }
    }
}
