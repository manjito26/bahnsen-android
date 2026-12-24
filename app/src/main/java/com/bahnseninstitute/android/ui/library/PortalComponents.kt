package com.bahnseninstitute.android.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bahnseninstitute.android.ui.theme.DmSansFamily
import com.bahnseninstitute.android.ui.theme.Portal

@Composable
fun PortalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Portal.Ink,
    contentColor: Color = Color.White,
    border: Color? = null,
    height: Dp = 40.dp,
    radius: Dp = 10.dp,
    fontSize: TextUnit = 13.sp,
    enabled: Boolean = true,
    minWidth: Dp? = null,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .then(if (minWidth != null) Modifier.padding(0.dp) else Modifier)
            .height(height)
            .clip(shape)
            .background(if (enabled) background else background.copy(alpha = 0.55f))
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = contentColor,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            maxLines = 1,
        )
    }
}

@Composable
fun ViewToggle(
    label: String,
    pressed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
) {
    val bg = when {
        danger -> Color(0xFFB42318)
        pressed -> Portal.CrimsonSoft
        else -> Color.White
    }
    val fg = when {
        danger -> Color.White
        pressed -> Portal.Crimson
        else -> Portal.Ink
    }
    val border = when {
        danger -> Color(0xFF912018)
        pressed -> Color(0x388B0000)
        else -> Portal.ToggleBorder
    }
    Box(
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
        )
    }
}

@Composable
fun PanelCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Portal.Panel)
            .border(1.dp, Portal.Line, RoundedCornerShape(14.dp)),
    ) { content() }
}

@Composable
fun ResultRow(
    title: String,
    subtitle: String?,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    titleContent: @Composable (() -> Unit)? = null,
) {
    val bg = if (active) Portal.CrimsonSoft else Color.Transparent
    Row(
        modifier
            .background(bg)
            .clickable(onClick = onClick)
            .then(if (active) Modifier.border(width = 0.dp, color = Color.Transparent) else Modifier)
            .padding(start = if (active) 0.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 56.dp)
                .background(if (active) Portal.Crimson else Color.Transparent),
        )
        Row(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                if (titleContent != null) titleContent()
                else {
                    Text(
                        title,
                        color = Portal.Ink,
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = Portal.Muted,
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (trailing != null) trailing()
        }
    }
}

val SearchFieldShape = RoundedCornerShape(10.dp)
val CardShape = RoundedCornerShape(14.dp)
val SearchCardPadding = PaddingValues(16.dp)
