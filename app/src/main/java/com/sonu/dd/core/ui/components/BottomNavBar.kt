package com.sonu.dd.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonu.dd.core.ui.navigation.BottomNavTab
import com.sonu.dd.core.ui.theme.DDShapes
import com.sonu.dd.core.ui.theme.DDThemeColors

/**
 * Floating frosted tab bar with a sliding highlight. Sits above the system
 * navigation bar on every device (gesture or 3-button).
 */
@Composable
fun DDBottomNavBar(
    selectedTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DDThemeColors.current
    val haptic = rememberHaptic()

    Box(
        modifier = modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = 24.dp, shape = DDShapes.hero,
                    ambientColor = colors.accent.copy(alpha = 0.18f), spotColor = colors.accent.copy(alpha = 0.22f),
                )
                .clip(DDShapes.hero)
                .background(colors.glass)
                .border(1.dp, colors.cardBorder, DDShapes.hero)
                .padding(6.dp),
        ) {
            val tabs = BottomNavTab.entries
            val segment = maxWidth / tabs.size
            val index = tabs.indexOf(selectedTab)
            val offset by animateDpAsState(
                segment * index, spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f), label = "tab_thumb",
            )
            // Sliding highlight
            Box(
                Modifier.offset(x = offset).width(segment).fillMaxHeight().clip(DDShapes.card).background(colors.accentSoft),
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                tabs.forEach { tab ->
                    val selected = tab == selectedTab
                    val contentColor by animateColorAsState(if (selected) colors.accent else colors.textTertiary, label = "tab_color")
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                if (!selected) { haptic(); onTabSelected(tab) }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label, tint = contentColor, modifier = Modifier.size(24.dp),
                        )
                        Text(
                            tab.label, style = MaterialTheme.typography.labelSmall, color = contentColor,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
