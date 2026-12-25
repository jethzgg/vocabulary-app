package com.group10.vocabulary.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val BrutalBorderWidth = 2.dp
val BrutalThinBorderWidth = 1.5.dp
val BrutalCornerRadius = 2.dp
val BrutalCardShape: Shape = RoundedCornerShape(BrutalCornerRadius)

/**
 * Draws a crisp Neo-Brutalist solid hard-offset drop shadow behind a component.
 */
fun Modifier.brutalHardShadow(
    offsetX: Dp = 4.dp,
    offsetY: Dp = 4.dp,
    cornerRadius: Dp = BrutalCornerRadius,
    color: Color = BrutalPalette.Ink,
): Modifier = this
    .padding(end = offsetX, bottom = offsetY)
    .drawBehind {
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
            size = size,
            cornerRadius = CornerRadius(r, r),
        )
    }

@Composable
fun BrutalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalPalette.Cream,
    contentColor: Color = BrutalPalette.Ink,
    disabledContainerColor: Color = containerColor,
    disabledContentColor: Color = contentColor,
    shadowOffset: Dp = 4.dp,
    borderWidth: Dp = BrutalBorderWidth,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedContainer = if (enabled) containerColor else disabledContainerColor
    val resolvedContent = if (enabled) contentColor else disabledContentColor
    val shadowModifier = if (shadowOffset > 0.dp) {
        Modifier.brutalHardShadow(offsetX = shadowOffset, offsetY = shadowOffset, color = BrutalPalette.Ink)
    } else {
        Modifier
    }

    Box(modifier = modifier.then(shadowModifier)) {
        if (onClick != null) {
            Surface(
                onClick = onClick,
                enabled = enabled,
                shape = BrutalCardShape,
                color = resolvedContainer,
                contentColor = resolvedContent,
                border = BorderStroke(borderWidth, BrutalPalette.Ink),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(content = content)
            }
        } else {
            Surface(
                shape = BrutalCardShape,
                color = resolvedContainer,
                contentColor = resolvedContent,
                border = BorderStroke(borderWidth, BrutalPalette.Ink),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(content = content)
            }
        }
    }
}

@Composable
fun BrutalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = BrutalPalette.Orange,
    contentColor: Color = BrutalPalette.Ink,
    shadowOffset: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val borderColor = if (enabled) BrutalPalette.Ink else BrutalPalette.DisabledContent
    val shadowMod = if (enabled) {
        Modifier.brutalHardShadow(offsetX = shadowOffset, offsetY = shadowOffset)
    } else {
        Modifier.padding(end = shadowOffset, bottom = shadowOffset)
    }

    Box(modifier = modifier.then(shadowMod)) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = BrutalCardShape,
            border = BorderStroke(BrutalBorderWidth, borderColor),
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = BrutalPalette.DisabledContainer,
                disabledContentColor = BrutalPalette.DisabledContent,
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                disabledElevation = 0.dp,
            ),
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxWidth(),
            content = content,
        )
    }
}

@Composable
fun BrutalWrapButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = BrutalPalette.Orange,
    contentColor: Color = BrutalPalette.Ink,
    shadowOffset: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val borderColor = if (enabled) BrutalPalette.Ink else BrutalPalette.DisabledContent
    val shadowMod = if (enabled) {
        Modifier.brutalHardShadow(offsetX = shadowOffset, offsetY = shadowOffset)
    } else {
        Modifier.padding(end = shadowOffset, bottom = shadowOffset)
    }

    Box(modifier = modifier.then(shadowMod)) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = BrutalCardShape,
            border = BorderStroke(BrutalBorderWidth, borderColor),
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = BrutalPalette.DisabledContainer,
                disabledContentColor = BrutalPalette.DisabledContent,
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                disabledElevation = 0.dp,
            ),
            contentPadding = contentPadding,
            content = content,
        )
    }
}

@Composable
fun BrutalSquareIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalPalette.White,
    iconTint: Color = BrutalPalette.Ink,
    size: Dp = 40.dp,
    shadowOffset: Dp = 3.dp,
) {
    Box(
        modifier = modifier
            .brutalHardShadow(offsetX = shadowOffset, offsetY = shadowOffset)
            .size(size)
            .background(containerColor, BrutalCardShape)
            .border(BrutalBorderWidth, BrutalPalette.Ink, BrutalCardShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun BrutalBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BrutalSquareIconButton(
        icon = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back",
        onClick = onClick,
        containerColor = BrutalPalette.White,
        iconTint = BrutalPalette.Ink,
        modifier = modifier,
    )
}

@Composable
fun BrutalFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    BrutalSquareIconButton(
        icon = Icons.Default.Add,
        contentDescription = contentDescription,
        onClick = onClick,
        containerColor = BrutalPalette.Orange,
        iconTint = BrutalPalette.Ink,
        size = 54.dp,
        shadowOffset = 4.dp,
        modifier = modifier,
    )
}

@Composable
fun BrutalBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalPalette.White,
    contentColor: Color = BrutalPalette.Ink,
) {
    Surface(
        modifier = modifier,
        shape = BrutalCardShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(BrutalThinBorderWidth, BrutalPalette.Ink),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun BrutalIconBox(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalPalette.Charcoal,
    iconTint: Color = BrutalPalette.White,
    size: Dp = 36.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(containerColor, BrutalCardShape)
            .border(BrutalThinBorderWidth, BrutalPalette.Ink, BrutalCardShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun BrutalFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    selectedColor: Color = BrutalPalette.Cream,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = BrutalCardShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = BrutalPalette.White,
            labelColor = BrutalPalette.Ink,
            selectedContainerColor = selectedColor,
            selectedLabelColor = BrutalPalette.Ink,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = BrutalPalette.Ink,
            selectedBorderColor = BrutalPalette.Ink,
            borderWidth = BrutalThinBorderWidth,
            selectedBorderWidth = BrutalBorderWidth,
        ),
        modifier = modifier,
    )
}

@Composable
fun BrutalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .brutalHardShadow(offsetX = 3.dp, offsetY = 3.dp),
        ) {
            Surface(
                shape = BrutalCardShape,
                color = BrutalPalette.White,
                border = BorderStroke(
                    width = BrutalBorderWidth,
                    color = if (isError) BrutalPalette.Danger else BrutalPalette.Ink,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextField(
                    value = value,
                    onValueChange = onValueChange,
                    label = { Text(label) },
                    singleLine = singleLine,
                    isError = isError,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    trailingIcon = trailingIcon,
                    shape = BrutalCardShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = BrutalPalette.White,
                        unfocusedContainerColor = BrutalPalette.White,
                        errorContainerColor = BrutalPalette.White,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        errorIndicatorColor = Color.Transparent,
                        focusedTextColor = BrutalPalette.Ink,
                        unfocusedTextColor = BrutalPalette.Ink,
                        errorTextColor = BrutalPalette.Ink,
                        focusedLabelColor = BrutalPalette.Ink,
                        unfocusedLabelColor = BrutalPalette.InkMuted,
                        errorLabelColor = BrutalPalette.Danger,
                        cursorColor = BrutalPalette.Ink,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        supportingText?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) BrutalPalette.Danger else BrutalPalette.InkMuted,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
    }
}
