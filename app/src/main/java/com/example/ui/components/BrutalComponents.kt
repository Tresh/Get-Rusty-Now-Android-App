package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBrutalPalette

@Composable
fun Modifier.brutalShadow(
    offset: Dp = 0.dp,
    shadowColor: Color = Color.Transparent,
): Modifier = this

@Composable
fun BrutalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shadowOffset: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val brutal = LocalBrutalPalette.current
    val shape = RoundedCornerShape(20.dp)
    val baseMod = modifier
        .let { if (testTag != null) it.testTag(testTag) else it }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = baseMod,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, brutal.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = baseMod,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, brutal.border),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun BrutalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    shadowOffset: Dp = 0.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val brutal = LocalBrutalPalette.current
    val bg = if (enabled) containerColor else brutal.sand
    val fg = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(14.dp)

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .let { if (testTag != null) it.testTag(testTag) else it }
            .defaultMinSize(minHeight = 48.dp),
        shape = shape,
        color = bg,
        contentColor = fg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BrutalChip(
    text: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    containerColor: Color? = null,
    testTag: String? = null,
) {
    val brutal = LocalBrutalPalette.current
    val bg = containerColor ?: if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fg = if (selected && containerColor == null) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = if (selected) {
        BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, brutal.border)
    }
    val shape = RoundedCornerShape(50)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .let { if (testTag != null) it.testTag(testTag) else it }
                .defaultMinSize(minHeight = 40.dp),
            shape = shape,
            color = bg,
            border = border,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else {
        Surface(
            modifier = modifier.let { if (testTag != null) it.testTag(testTag) else it },
            shape = shape,
            color = bg,
            border = border,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BrutalKicker(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
        ),
        color = color,
        modifier = modifier,
    )
}

@Composable
fun BrutalBadge(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalBrutalPalette.current.sand,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BrutalProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    fillColor: Color = MaterialTheme.colorScheme.primary,
) {
    val brutal = LocalBrutalPalette.current
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(brutal.sand),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(fillColor),
            )
        }
    }
}

@Composable
fun BrutalStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.surface,
    sublabel: String? = null,
) {
    BrutalCard(
        modifier = modifier,
        containerColor = accentColor,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        if (!sublabel.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun NetworkStatusPill(
    isOnline: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val brutal = LocalBrutalPalette.current
    val bg = if (isOnline) brutal.successContainer else brutal.highlight
    val dotColor = if (isOnline) brutal.success else Color(0xFFD97706)
    val fg = if (isOnline) brutal.success else Color(0xFF7C4D00)
    Surface(
        onClick = onClick,
        modifier = modifier
            .testTag("network_status_pill")
            .defaultMinSize(minHeight = 36.dp),
        color = bg,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = if (isOnline) "Online" else "Offline",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp,
                ),
                color = fg,
            )
        }
    }
}

/**
 * Custom transparent-background origami crab emblem (no black/dark box background).
 * Matches the distinctive geometric origami crab launcher icon.
 */
@Composable
fun CrabLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val shellDark = Color(0xFFD94A1E)
    val shellMid = Color(0xFFEA5E2E)
    val shellLight = Color(0xFFFF9B6A)
    val eyeInk = Color(0xFF1F1C18)

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "GetRustyNow Crab Emblem" },
    ) {
        val w = this.size.width
        val h = this.size.height

        // Left & right legs (clean faceted triangles)
        val leftLeg1 = Path().apply {
            moveTo(w * 0.25f, h * 0.66f)
            lineTo(w * 0.14f, h * 0.80f)
            lineTo(w * 0.26f, h * 0.78f)
            close()
        }
        val leftLeg2 = Path().apply {
            moveTo(w * 0.36f, h * 0.72f)
            lineTo(w * 0.28f, h * 0.88f)
            lineTo(w * 0.39f, h * 0.80f)
            close()
        }
        val rightLeg1 = Path().apply {
            moveTo(w * 0.75f, h * 0.66f)
            lineTo(w * 0.86f, h * 0.80f)
            lineTo(w * 0.74f, h * 0.78f)
            close()
        }
        val rightLeg2 = Path().apply {
            moveTo(w * 0.64f, h * 0.72f)
            lineTo(w * 0.72f, h * 0.88f)
            lineTo(w * 0.61f, h * 0.80f)
            close()
        }
        drawPath(leftLeg1, color = shellDark)
        drawPath(leftLeg2, color = shellMid)
        drawPath(rightLeg1, color = shellDark)
        drawPath(rightLeg2, color = shellMid)

        // Left & right raised origami pincers
        val leftArm = Path().apply {
            moveTo(w * 0.26f, h * 0.56f)
            lineTo(w * 0.08f, h * 0.44f)
            lineTo(w * 0.15f, h * 0.20f)
            lineTo(w * 0.25f, h * 0.28f)
            lineTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.33f, h * 0.30f)
            lineTo(w * 0.23f, h * 0.44f)
            lineTo(w * 0.33f, h * 0.50f)
            close()
        }
        val rightArm = Path().apply {
            moveTo(w * 0.74f, h * 0.56f)
            lineTo(w * 0.92f, h * 0.44f)
            lineTo(w * 0.85f, h * 0.20f)
            lineTo(w * 0.75f, h * 0.28f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.67f, h * 0.30f)
            lineTo(w * 0.77f, h * 0.44f)
            lineTo(w * 0.67f, h * 0.50f)
            close()
        }
        drawPath(leftArm, color = shellLight)
        drawPath(rightArm, color = shellLight)

        // Shell base (left light facet + right mid facet)
        drawOval(
            color = shellMid,
            topLeft = Offset(w * 0.22f, h * 0.34f),
            size = Size(w * 0.56f, h * 0.42f),
        )
        val rightShellFacet = Path().apply {
            moveTo(w * 0.50f, h * 0.34f)
            lineTo(w * 0.76f, h * 0.50f)
            lineTo(w * 0.68f, h * 0.74f)
            lineTo(w * 0.50f, h * 0.76f)
            close()
        }
        drawPath(rightShellFacet, color = shellDark)

        // Warm peach eye sockets & friendly expressive eyes
        drawCircle(color = shellLight, radius = w * 0.088f, center = Offset(w * 0.39f, h * 0.51f))
        drawCircle(color = shellLight, radius = w * 0.088f, center = Offset(w * 0.61f, h * 0.51f))

        drawCircle(color = eyeInk, radius = w * 0.064f, center = Offset(w * 0.39f, h * 0.51f))
        drawCircle(color = eyeInk, radius = w * 0.064f, center = Offset(w * 0.61f, h * 0.51f))

        // Tiny sparkle highlights in eyes
        drawCircle(color = Color.White, radius = w * 0.022f, center = Offset(w * 0.37f, h * 0.485f))
        drawCircle(color = Color.White, radius = w * 0.022f, center = Offset(w * 0.59f, h * 0.485f))
    }
}
