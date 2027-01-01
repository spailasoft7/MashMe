package com.spaila.mashme.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.spaila.mashme.core.model.TransportStatus
import com.spaila.mashme.presentation.theme.AmberPending
import com.spaila.mashme.presentation.theme.EmeraldConnected
import com.spaila.mashme.presentation.theme.NavyBorder
import com.spaila.mashme.presentation.theme.NavyCard
import com.spaila.mashme.presentation.theme.RoseAlert
import com.spaila.mashme.presentation.theme.RoyalBlue
import com.spaila.mashme.presentation.theme.RoyalBlueSoft
import com.spaila.mashme.presentation.theme.TextSecondary

/**
 * Custom vector-drawn MashMe mesh emblem: three interconnected nodes forming
 * a resilient offline triangle.
 */
@Composable
fun MashmeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(RoyalBlue.copy(alpha = 0.16f))
            .border(1.dp, RoyalBlue.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val top = Offset(this.size.width * 0.5f, this.size.height * 0.16f)
            val left = Offset(this.size.width * 0.16f, this.size.height * 0.80f)
            val right = Offset(this.size.width * 0.84f, this.size.height * 0.80f)

            drawLine(
                color = RoyalBlueSoft,
                start = top,
                end = left,
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = RoyalBlueSoft,
                start = top,
                end = right,
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = RoyalBlue,
                start = left,
                end = right,
                strokeWidth = 3.2f,
                cap = StrokeCap.Round
            )

            drawCircle(color = Color.White, radius = 4.6f, center = top)
            drawCircle(color = RoyalBlue, radius = 5.2f, center = left)
            drawCircle(color = EmeraldConnected, radius = 5.2f, center = right)
        }
    }
}

@Composable
fun TransportStatusPill(
    status: TransportStatus,
    connectedCount: Int,
    modifier: Modifier = Modifier
) {
    val isActive = status != TransportStatus.IDLE && status != TransportStatus.ERROR
    val dotColor by animateColorAsState(
        targetValue = when {
            connectedCount > 0 -> EmeraldConnected
            status == TransportStatus.ERROR -> RoseAlert
            isActive -> RoyalBlueSoft
            else -> TextSecondary
        },
        label = "statusDot"
    )

    val pulseAlpha = if (isActive) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val alpha by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        alpha
    } else {
        1f
    }

    val label = when {
        connectedCount > 0 -> "$connectedCount Connected"
        status == TransportStatus.ACTIVE_BOTH -> "Mesh Radio Active"
        status == TransportStatus.ADVERTISING -> "Advertising"
        status == TransportStatus.DISCOVERING -> "Scanning Nearby"
        status == TransportStatus.ERROR -> "Radio Error"
        else -> "Offline Idle"
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(NavyCard)
            .border(1.dp, NavyBorder, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = pulseAlpha))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PhaseBadge(
    text: String,
    isPending: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tint = if (isPending) AmberPending else EmeraldConnected
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}
