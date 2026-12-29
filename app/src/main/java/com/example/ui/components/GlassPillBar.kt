package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BatterySaverBorder
import com.example.ui.theme.BatterySaverCard
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IcePearl
import com.example.ui.theme.LocalBatterySaver
import com.example.ui.theme.MistText
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismViolet

enum class ArthurPrimaryTab { HOME, LIBRARY }

/**
 * Translucent floating pill navigation bar matching the Liquid Glass reference design:
 * Primary pill holds Home & Library with a glowing active capsule; detached circular Search
 * and glowing Live voice buttons sit on the right. Respects WindowInsets.navigationBars.
 */
@Composable
fun GlassPillBar(
    selectedTab: ArthurPrimaryTab,
    onSelectTab: (ArthurPrimaryTab) -> Unit,
    onSearchClick: () -> Unit,
    onLiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val batterySaver = LocalBatterySaver.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Main translucent navigation pill (Home + Library)
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .then(
                    if (!batterySaver) {
                        Modifier.shadow(
                            elevation = 18.dp,
                            shape = RoundedCornerShape(32.dp),
                            ambientColor = ElectricCyan.copy(alpha = 0.25f),
                            spotColor = PrismViolet.copy(alpha = 0.22f)
                        )
                    } else Modifier
                )
        ) {
            // Dedicated blurred glass backdrop layer on Android 12+ (keeps foreground text ultra sharp)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(32.dp))
                    .let { base ->
                        if (batterySaver) {
                            base
                                .background(BatterySaverCard)
                                .border(1.dp, BatterySaverBorder, RoundedCornerShape(32.dp))
                        } else {
                            val glassBg = base
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF1D2E4E).copy(alpha = 0.80f),
                                            Color(0xFF0A1224).copy(alpha = 0.88f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = refractiveRimBrush(topAlpha = 0.56f, cyanAlpha = 0.42f, violetAlpha = 0.34f),
                                    shape = RoundedCornerShape(32.dp)
                                )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                glassBg.graphicsLayer {
                                    // Subtle edge softening without blurring text foreground layer
                                    renderEffect = RenderEffect.createBlurEffect(
                                        1.5f,
                                        1.5f,
                                        Shader.TileMode.CLAMP
                                    ).asComposeRenderEffect()
                                }
                            } else {
                                glassBg
                            }
                        }
                    }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillNavItem(
                    label = stringResource(R.string.nav_home),
                    selected = selectedTab == ArthurPrimaryTab.HOME,
                    selectedIcon = Icons.Rounded.AutoAwesome,
                    unselectedIcon = Icons.Outlined.AutoAwesome,
                    onClick = { onSelectTab(ArthurPrimaryTab.HOME) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_home_button")
                )
                PillNavItem(
                    label = stringResource(R.string.nav_library),
                    selected = selectedTab == ArthurPrimaryTab.LIBRARY,
                    selectedIcon = Icons.Rounded.Book,
                    unselectedIcon = Icons.Outlined.Book,
                    onClick = { onSelectTab(ArthurPrimaryTab.LIBRARY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nav_library_button")
                )
            }
        }

        // Detached circular Search glass action button
        val searchCd = stringResource(R.string.cd_open_search)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(
                    if (batterySaver) {
                        Brush.verticalGradient(listOf(BatterySaverCard, BatterySaverCard))
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1D2E4E).copy(alpha = 0.84f),
                                Color(0xFF0A1224).copy(alpha = 0.90f)
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = if (batterySaver) {
                        Brush.linearGradient(listOf(BatterySaverBorder, BatterySaverBorder))
                    } else {
                        refractiveRimBrush(topAlpha = 0.55f, cyanAlpha = 0.35f, violetAlpha = 0.30f)
                    },
                    shape = CircleShape
                )
                .semantics { contentDescription = searchCd }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = CyanGlow.copy(alpha = 0.3f)),
                    role = Role.Button,
                    onClick = onSearchClick
                )
                .testTag("nav_search_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = IcePearl,
                modifier = Modifier.size(22.dp)
            )
        }

        // Detached glowing Live voice orb trigger
        val liveCd = stringResource(R.string.cd_open_live)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .then(
                    if (!batterySaver) {
                        Modifier.shadow(
                            elevation = 16.dp,
                            shape = CircleShape,
                            ambientColor = ElectricCyan.copy(alpha = 0.55f),
                            spotColor = PrismViolet.copy(alpha = 0.45f)
                        )
                    } else Modifier
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            ElectricCyan,
                            PrismViolet
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                .semantics { contentDescription = liveCd }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.35f)),
                    role = Role.Button,
                    onClick = onLiveClick
                )
                .testTag("nav_live_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = null,
                tint = ObsidianVoid,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun PillNavItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val batterySaver = LocalBatterySaver.current
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && batterySaver -> ElectricCyan.copy(alpha = 0.16f)
            selected -> Color.White.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pill_bg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) IcePearl else MistText,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "pill_tint"
    )

    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(bgColor)
            .then(
                if (selected && !batterySaver) {
                    Modifier.border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(26.dp)
                    )
                } else Modifier
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = CyanGlow.copy(alpha = 0.24f)),
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = null,
            tint = if (selected) CyanGlow else contentTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentTint,
            maxLines = 1
        )
    }
}
