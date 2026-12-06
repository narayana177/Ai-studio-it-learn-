package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
@ReadOnlyComposable
fun screenHeadingColor(): Color = if (isDarkAppearance()) Color.White else RoyalBlue

@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = isDarkAppearance()
    val topGlow = if (isDark) Color(0xFF15438D).copy(alpha = 0.48f) else Color(0xFFBAE6FD).copy(alpha = 0.58f)
    val midGlow = if (isDark) Color(0xFF0E2E68).copy(alpha = 0.40f) else Color(0xFFDBEAFE).copy(alpha = 0.50f)
    val baseColor = colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(midGlow, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.45f),
                        radius = size.maxDimension * 0.45f,
                    ),
                    radius = size.maxDimension * 0.45f,
                    center = Offset(size.width * 0.12f, size.height * 0.45f),
                )
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = isDarkAppearance()
    val glassBg = containerColor ?: if (isDark) {
        DarkSurfaceElevated.copy(alpha = 0.94f)
    } else {
        Color.White.copy(alpha = 0.96f)
    }
    val resolvedContentColor = contentColor ?: if (glassBg.luminance() < 0.35f) {
        DarkOnSurface
    } else {
        LightOnSurface
    }
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color(0xFF60A5FA).copy(alpha = 0.32f),
                Color(0xFF335588).copy(alpha = 0.42f),
                Color(0xFF60A5FA).copy(alpha = 0.16f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.98f),
                AzurePrimary.copy(alpha = 0.18f),
                Color(0xFFBFDBFE).copy(alpha = 0.70f),
            )
        },
    )

    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it },
        shape = shape,
        color = glassBg,
        contentColor = resolvedContentColor,
        tonalElevation = if (isDark) 2.dp else 1.dp,
        shadowElevation = if (isDark) 4.dp else 4.dp,
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}

@Composable
fun SubjectCodePill(
    code: String,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val bgColor = if (isDark) Color(0xFF1B4584) else Color(0xFFDBEAFE)
    val textColor = if (isDark) Color(0xFFE0F2FE) else RoyalBlue
    val borderColor = if (isDark) Color(0xFF60A5FA).copy(alpha = 0.55f) else Color(0xFF93C5FD)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        contentColor = textColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassBadge(
    label: String,
    icon: ImageVector? = null,
    tint: Color? = null,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppearance()
    val resolvedTint = tint ?: if (isDark) Color(0xFF93C5FD) else AzurePrimary
    val bgColor = if (tint != null) {
        tint.copy(alpha = if (tint.luminance() > 0.7f) 0.18f else 0.14f)
    } else if (isDark) {
        Color(0xFF183A70)
    } else {
        Color(0xFFE8F1FF)
    }
    val borderColor = resolvedTint.copy(alpha = if (isDark) 0.40f else 0.28f)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bgColor,
        contentColor = resolvedTint,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedTint,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = resolvedTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun itLearnTextFieldColors(): TextFieldColors {
    val isDark = isDarkAppearance()
    val containerColor = if (isDark) Color(0xFF11264B) else Color(0xFFF8FBFF)
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = containerColor,
        unfocusedContainerColor = containerColor,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIconColor = MaterialTheme.colorScheme.primary,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun itLearnFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.primary,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

@Composable
fun itLearnFilterChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = 1.dp,
    color = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
    },
)

@Composable
fun itLearnOutlinedButtonColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(
    contentColor = MaterialTheme.colorScheme.primary,
)

@Composable
fun itLearnOutlinedButtonBorder(): BorderStroke = BorderStroke(
    width = 1.dp,
    color = MaterialTheme.colorScheme.outline,
)

@Composable
fun FooterBranding(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.footer_branding),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 8.dp),
    )
}
