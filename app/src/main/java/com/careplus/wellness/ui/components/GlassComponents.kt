package com.careplus.wellness.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.LocalCarePalette

object CareSprings {
    // ColorOS 17 / iOS 26 inspired silky wobbly spring
    val WobblyFloat = spring<Float>(
        dampingRatio = 0.56f,
        stiffness = 380f
    )
    val WobblyDp = spring<Dp>(
        dampingRatio = 0.62f,
        stiffness = 360f
    )
    val GentleFloat = spring<Float>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

@Composable
fun CarePlusAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalCarePalette.current
    val drift by rememberInfiniteTransition(label = "bg_drift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvasBg)
    ) {
        if (palette.glassEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.auraPrimary, Color.Transparent),
                        center = Offset(size.width * (0.18f + 0.08f * drift), size.height * 0.12f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * (0.18f + 0.08f * drift), size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.auraSecondary, Color.Transparent),
                        center = Offset(size.width * (0.86f - 0.06f * drift), size.height * 0.56f),
                        radius = size.width * 0.68f
                    ),
                    radius = size.width * 0.68f,
                    center = Offset(size.width * (0.86f - 0.06f * drift), size.height * 0.56f)
                )
            }
        }
        content()
    }
}

@Composable
fun ShadowGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    accentTint: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalCarePalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val wobbleScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.965f else 1f,
        animationSpec = CareSprings.WobblyFloat,
        label = "glass_wobble"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (palette.glassEnabled) {
        val tintTop = accentTint?.copy(alpha = if (palette.isDark) 0.22f else 0.16f) ?: palette.glassFillTop
        val tintBottom = accentTint?.copy(alpha = if (palette.isDark) 0.08f else 0.06f) ?: palette.glassFillBottom
        Brush.linearGradient(colors = listOf(tintTop, tintBottom))
    } else {
        Brush.linearGradient(colors = listOf(palette.solidCardBg, palette.solidCardBg))
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentTint?.copy(alpha = 0.55f) ?: palette.glassBorderTop,
            palette.glassBorderBottom
        )
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else Modifier

    Column(
        modifier = modifier
            .scale(wobbleScale)
            .shadow(
                elevation = if (palette.glassEnabled) 14.dp else 4.dp,
                shape = shape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(shape)
            .background(bgBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickMod)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun WobblyPillButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = CareEmerald,
    contentColor: Color = Color.Black,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = CareSprings.WobblyFloat,
        label = "pill_wobble"
    )
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = modifier
            .scale(scale)
            .shadow(10.dp, shape, ambientColor = containerColor.copy(alpha = 0.45f), spotColor = containerColor.copy(alpha = 0.45f))
            .clip(shape)
            .background(containerColor)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Box(Modifier.width(6.dp))
        }
        Text(text = text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
    }
}

data class NavTabItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun FloatingGlassBottomBar(
    items: List<NavTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCarePalette.current
    val shape = RoundedCornerShape(32.dp)
    val bgBrush = if (palette.glassEnabled) {
        Brush.linearGradient(
            listOf(
                if (palette.isDark) Color(0xCC0C1412) else Color(0xEBFFFFFF),
                if (palette.isDark) Color(0xDD060A09) else Color(0xE0EBF7F4)
            )
        )
    } else {
        Brush.linearGradient(listOf(palette.solidCardBg, palette.solidCardBg))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(18.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                .clip(shape)
                .background(bgBrush)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(palette.glassBorderTop, palette.glassBorderBottom)),
                    shape = shape
                )
                .padding(5.dp)
        ) {
            val tabWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = CareSprings.WobblyDp,
                label = "nav_pill_slide"
            )

            // Liquid glass sliding active capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .background(CareEmerald.copy(alpha = if (palette.isDark) 0.24f else 0.18f))
                    .border(1.dp, CareMint.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
            )

            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.14f else 0.96f,
                        animationSpec = CareSprings.WobblyFloat,
                        label = "tab_icon_wobble_$index"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelect(index) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (isSelected) CareMint else palette.secondaryText,
                            modifier = Modifier
                                .size(22.dp)
                                .scale(iconScale)
                        )
                        Text(
                            text = item.label,
                            color = if (isSelected) palette.primaryText else palette.secondaryText,
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
