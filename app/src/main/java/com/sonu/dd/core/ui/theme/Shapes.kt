package com.sonu.dd.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** One radius scale for the whole app; large, soft corners like iOS. */
object DDShapes {
    val small = RoundedCornerShape(10.dp)
    val chip = RoundedCornerShape(12.dp)
    val button = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(22.dp)
    val group = RoundedCornerShape(20.dp)
    val hero = RoundedCornerShape(28.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val pill = RoundedCornerShape(50)
}

val DDMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = DDShapes.small,
    medium = DDShapes.button,
    large = DDShapes.card,
    extraLarge = DDShapes.hero,
)
