package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AvatarCharacter
import com.example.domain.model.LifelineEvent
import com.example.domain.model.LifelineType
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.VioletSoft
import com.example.utils.QrCodeGenerator

fun AvatarCharacter.iconVector(): ImageVector = when (this) {
    AvatarCharacter.ROBOT -> Icons.Rounded.SmartToy
    AvatarCharacter.WIZARD -> Icons.Rounded.AutoAwesome
    AvatarCharacter.CYBER -> Icons.Rounded.Pets
    AvatarCharacter.EXPLORER -> Icons.Rounded.Explore
    AvatarCharacter.PHOENIX -> Icons.Rounded.LocalFireDepartment
    AvatarCharacter.ASTRONAUT -> Icons.Rounded.RocketLaunch
}

@Composable
fun PlayerAvatarBadge(
    avatarId: String,
    size: Dp = 44.dp,
    borderColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val avatar = AvatarCharacter.fromId(avatarId)
    val primary = Color(avatar.primaryColorHex)
    val secondary = Color(avatar.secondaryColorHex)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(secondary, primary.copy(alpha = 0.25f))
                )
            )
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = avatar.iconVector(),
            contentDescription = avatar.label,
            tint = primary,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun CountdownTimerRing(
    secondsRemaining: Int,
    totalSeconds: Int = 10,
    modifier: Modifier = Modifier
) {
    val progress = (secondsRemaining.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val ringColor = when {
        secondsRemaining <= 3 -> CrimsonDanger
        secondsRemaining <= 6 -> ElectricViolet
        else -> IndigoDeep
    }

    Box(
        modifier = modifier.size(74.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 6.dp.toPx()
            drawArc(
                color = BorderHairline,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "${secondsRemaining}s",
            fontFamily = SpaceGroteskFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            color = ringColor
        )
    }
}

@Composable
fun QrCodeCard(
    roomCode: String,
    size: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val bitmap: Bitmap? = remember(roomCode) {
        QrCodeGenerator.generateQrBitmap("quizai://room/$roomCode", sizePx = 420)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline),
        shadowElevation = 1.dp
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "QR code for room $roomCode",
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun LifelineBroadcastBanner(
    event: LifelineEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        if (event != null) {
            val type = LifelineType.fromValue(event.lifelineType)
            val icon = when (type) {
                LifelineType.OPTION_SHUFFLE -> Icons.Rounded.Shuffle
                LifelineType.CHANGE_QUESTION -> Icons.Rounded.SwapHoriz
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clickable(onClick = onDismiss)
                    .testTag("lifeline_broadcast_banner"),
                shape = RoundedCornerShape(16.dp),
                color = IndigoDeep,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${event.username} used ${type.displayName}!",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
