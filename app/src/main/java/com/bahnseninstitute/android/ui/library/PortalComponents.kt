package com.bahnseninstitute.android.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.bahnseninstitute.android.ui.language.AppLanguageOption
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.bahnseninstitute.android.R
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    maxLines: Int = 1,
    testTag: String? = null,
    contentDescription: String? = label,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .then(if (minWidth != null) Modifier.widthIn(min = minWidth) else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .height(height)
            .clip(shape)
            .background(if (enabled) background else background.copy(alpha = 0.55f))
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics {
                this.role = Role.Button
                this.contentDescription = contentDescription ?: label
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = contentColor,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            maxLines = maxLines,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Clip,
            lineHeight = fontSize * 1.1f,
        )
    }
}

@Composable
fun CompactCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    testTag: String? = null,
    contentDescription: String,
    size: Dp = 34.dp,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    val bg = containerColor ?: if (pressed) Portal.CrimsonSoft else Color.White
    val border = borderColor ?: if (pressed) Color(0x388B0000) else Portal.ToggleBorder
    Box(
        modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics {
                this.role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun SearchPlayerToggle(
    selected: PhoneTab,
    onSelect: (PhoneTab) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val chipPad = if (compact) 8.dp else 10.dp
    val trackHeight = if (compact) 30.dp else 34.dp
    val chipHeight = if (compact) 24.dp else 26.dp
    val font = if (compact) 9.sp else 10.sp
    Row(
        modifier
            .testTag(LibraryTags.HEADER_TAB_PILL)
            .height(trackHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(Portal.HeaderNavBg)
            .border(1.dp, Portal.HeaderNavBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoneTabChip(
            label = stringResource(R.string.tab_search),
            selected = selected == PhoneTab.Search,
            testTag = LibraryTags.HEADER_SEARCH_TAB,
            chipHeight = chipHeight,
            chipPad = chipPad,
            fontSize = font,
        ) {
            onSelect(PhoneTab.Search)
        }
        PhoneTabChip(
            label = stringResource(R.string.tab_player),
            selected = selected == PhoneTab.Player,
            testTag = LibraryTags.HEADER_PLAYER_TAB,
            chipHeight = chipHeight,
            chipPad = chipPad,
            fontSize = font,
        ) {
            onSelect(PhoneTab.Player)
        }
    }
}

@Composable
private fun PhoneTabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    chipHeight: Dp,
    chipPad: Dp,
    fontSize: TextUnit,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .testTag(testTag)
            .height(chipHeight)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Portal.Amber else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = chipPad),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Portal.PlayGoldOn else Portal.HeaderNavMuted,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = 0.2.sp,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LanguageChip(
    spanish: Boolean,
    onSelect: (AppLanguageOption) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    height: Dp = HeaderLayout.ControlHeightDp.dp,
) {
    val label = when {
        compact && spanish -> stringResource(R.string.language_chip_es_compact)
        compact -> stringResource(R.string.language_chip_en_compact)
        spanish -> stringResource(R.string.language_chip_es)
        else -> stringResource(R.string.language_chip_en)
    }
    val description = stringResource(R.string.language_chip_cd)
    var open by remember { mutableStateOf(false) }
    Box(
        modifier
            .height(height)
            .wrapContentWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .testTag(LibraryTags.HEADER_LANGUAGE)
                .height(height)
                .wrapContentWidth()
                .defaultMinSize(minWidth = height)
                .clip(RoundedCornerShape(999.dp))
                .background(Portal.HeaderNavBg)
                .border(1.dp, Portal.HeaderNavBorder, RoundedCornerShape(999.dp))
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = description,
                    onClick = { open = true },
                    onLongClickLabel = description,
                    onLongClick = onLongPress,
                )
                .semantics {
                    this.role = Role.Button
                    this.contentDescription = description
                }
                .padding(horizontal = if (compact) 8.dp else 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = Portal.VersionText,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 11.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.testTag(LibraryTags.HEADER_LANGUAGE_MENU),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.language_english)) },
                onClick = {
                    onSelect(AppLanguageOption.English)
                    open = false
                },
                modifier = Modifier.testTag(LibraryTags.HEADER_LANGUAGE_EN),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.language_spanish)) },
                onClick = {
                    onSelect(AppLanguageOption.Spanish)
                    open = false
                },
                modifier = Modifier.testTag(LibraryTags.HEADER_LANGUAGE_ES),
            )
        }
    }
}

/**
 * Portal-faithful slim seekbar. Material 3 [androidx.compose.material3.Slider] uses a 48dp
 * minimum interactive height and will paint over adjacent rows when forced into a tight
 * player chrome — this custom bar keeps a 5dp track / 14dp thumb inside a dedicated 28dp row.
 */
@Composable
fun SlimSeekBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 4.dp,
    thumbDiameter: Dp = 14.dp,
    touchHeight: Dp = 28.dp,
    activeColor: Color = Portal.SeekThumb,
    thumbColor: Color = Portal.SeekThumb,
    inactiveColor: Color = Color(0x33FFFFFF),
) {
    val fraction = value.coerceIn(0f, 1f)
    val seekDescription = stringResource(R.string.seek)
    Box(
        modifier
            .fillMaxWidth()
            .height(touchHeight)
            .testTag(LibraryTags.PLAYER_SEEK)
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                contentDescription = seekDescription
                if (!enabled) disabled()
                setProgress { target ->
                    if (!enabled) return@setProgress false
                    onValueChange(target.coerceIn(0f, 1f))
                    onValueChangeFinished()
                    true
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val thumbPx = thumbDiameter.toPx() / 2f
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat()
                    fun at(x: Float): Float {
                        val start = thumbPx
                        val end = width - thumbPx
                        if (end <= start) return 0f
                        return ((x - start) / (end - start)).coerceIn(0f, 1f)
                    }
                    onValueChange(at(down.position.x))
                    drag(down.id) { change ->
                        change.consume()
                        onValueChange(at(change.position.x))
                    }
                    onValueChangeFinished()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val thumbR = thumbDiameter.toPx() / 2f
            val y = size.height / 2f
            val startX = thumbR
            val endX = size.width - thumbR
            val span = (endX - startX).coerceAtLeast(0f)
            val x = startX + span * fraction
            val stroke = trackHeight.toPx()
            drawLine(
                color = inactiveColor,
                start = Offset(startX, y),
                end = Offset(endX, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            if (span > 0f) {
                drawLine(
                    color = activeColor,
                    start = Offset(startX, y),
                    end = Offset(x, y),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(
                color = thumbColor,
                radius = thumbR,
                center = Offset(x, y),
            )
        }
    }
}

@Composable
fun ViewToggle(
    label: String,
    pressed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    testTag: String? = null,
    compact: Boolean = false,
    dark: Boolean = false,
    height: Dp = HeaderLayout.ControlHeightDp.dp,
) {
    val bg = when {
        danger -> Portal.OfflineDanger
        dark && pressed -> Portal.Amber
        dark -> Portal.HeaderNavBg
        pressed -> Portal.RowActive
        else -> Color.White
    }
    val fg = when {
        danger -> Color.White
        dark && pressed -> Portal.PlayGoldOn
        dark -> Portal.HeaderNavText
        pressed -> Portal.Ink
        else -> Portal.Ink
    }
    val border = when {
        danger -> Portal.OfflineDangerBorder
        dark && pressed -> Portal.Amber
        dark -> Portal.HeaderNavBorder
        pressed -> Portal.Amber
        else -> Portal.ToggleBorder
    }
    Box(
        modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 10.dp else 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = fg,
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 11.sp else 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
fun PanelCard(modifier: Modifier = Modifier, radius: Dp = 14.dp, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .shadow(elevation = 6.dp, shape = shape, ambientColor = Color(0x12000000), spotColor = Color(0x14000000))
            .clip(shape)
            .background(Portal.Panel)
            .border(1.dp, Portal.Line, shape),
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
    compact: Boolean = false,
) {
    val bg = if (active) Portal.RowActive else Color.Transparent
    Row(
        modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = if (compact) 48.dp else 56.dp)
                .background(if (active) Portal.Amber else Color.Transparent),
        )
        Row(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                if (titleContent != null) titleContent()
                else {
                    Text(
                        title,
                        color = Portal.Ink,
                        fontFamily = DmSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 14.sp else 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = Portal.Muted,
                        fontFamily = DmSansFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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

@Composable
fun OfflineSaveControl(
    mp3Path: String,
    title: String,
    seriesName: String,
    ui: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    testTag: String = LibraryTags.INDEX_LESSON_SAVE,
) {
    if (mp3Path.isBlank()) return
    val percent = ui.downloadPercentFor(mp3Path)
    val saved = ui.isSaved(mp3Path)
    CompactCircleButton(
        onClick = {
            if (saved) actions.onRemoveOffline(mp3Path)
            else actions.onSaveOffline(mp3Path, title, seriesName)
        },
        modifier = modifier,
        pressed = saved,
        testTag = testTag,
        contentDescription = if (saved) stringResource(R.string.remove_offline) else stringResource(R.string.save_offline),
        size = 30.dp,
        containerColor = if (saved) Portal.CrimsonSoft else Color.White,
        borderColor = if (saved) Color(0x388B0000) else Portal.ToggleBorder,
    ) {
        if (percent != null && percent < 100) {
            Text(
                "$percent",
                color = Portal.Crimson,
                fontFamily = DmSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
            )
        } else {
            Icon(
                if (saved) Icons.Outlined.DownloadDone else Icons.Outlined.Download,
                contentDescription = null,
                tint = if (saved) Portal.Crimson else Portal.InkSoft,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun OfflinePill(
    label: String = stringResource(R.string.offline),
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .testTag(LibraryTags.OFFLINE_PILL)
            .height(32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF3D3530))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            color = Color(0xFFF5EBE6),
            fontFamily = DmSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
        )
    }
}
