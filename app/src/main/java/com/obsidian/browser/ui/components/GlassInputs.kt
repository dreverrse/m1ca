package com.obsidian.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.obsidian.browser.design.FrostedGlassContainer
import com.obsidian.browser.design.ObsidianColors
import com.obsidian.browser.design.ObsidianIcons
import com.obsidian.browser.design.ObsidianRadius

/**
 * 5. GlassSearchBar — Translucent floating search / URL omnibox with Ice Blue active accents.
 */
@Composable
fun GlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search privately or enter URL",
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(ObsidianRadius.capsule)

    FrostedGlassContainer(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        surfaceColor = ObsidianColors.GlassSurfaceStrong,
        borderColor = if (value.isNotEmpty()) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = ObsidianIcons.Search,
                contentDescription = null,
                tint = if (value.isNotEmpty()) ObsidianColors.IceBlue else ObsidianColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (readOnly) {
                    Text(
                        text = value.ifEmpty { placeholder },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = if (value.isEmpty()) ObsidianColors.TextMuted else ObsidianColors.TextPrimary
                        ),
                        maxLines = 1
                    )
                } else {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge.copy(color = ObsidianColors.TextMuted),
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = ObsidianColors.TextPrimary),
                        cursorBrush = SolidColor(ObsidianColors.IceBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (value.isNotEmpty() && !readOnly) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ObsidianIcons.Close,
                        contentDescription = "Clear",
                        tint = ObsidianColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            } else if (trailingAction != null) {
                Spacer(Modifier.width(8.dp))
                trailingAction()
            }
        }
    }
}

/**
 * 6. AIAgentComposer — Translucent prompt input bar for AI Chat, Agent Mode, and Research Mode.
 */
@Composable
fun AIAgentComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask Liquid Obsidian AI or run an agent task…",
    isProcessing: Boolean = false
) {
    val shape = RoundedCornerShape(ObsidianRadius.lg)
    val canSend = value.isNotBlank() && !isProcessing

    FrostedGlassContainer(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        surfaceColor = ObsidianColors.GlassSurfaceStrong,
        borderColor = if (value.isNotBlank()) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = ObsidianIcons.Sparkle,
                contentDescription = null,
                tint = ObsidianColors.IceBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(color = ObsidianColors.TextMuted),
                        maxLines = 2
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = ObsidianColors.TextPrimary),
                    cursorBrush = SolidColor(ObsidianColors.IceBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (canSend) ObsidianColors.IceBlueFill else ObsidianColors.GlassSurfaceSubtle)
                    .border(
                        1.dp,
                        if (canSend) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorderSubtle,
                        CircleShape
                    )
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ObsidianIcons.Send,
                    contentDescription = "Send",
                    tint = if (canSend) ObsidianColors.IceBlueBright else ObsidianColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * 7. AIMessageBubble — Frosted chat bubble distinguishing User vs Liquid Obsidian AI responses.
 */
@Composable
fun AIMessageBubble(
    text: String,
    isUser: Boolean,
    modifier: Modifier = Modifier,
    metaLabel: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        val shape = RoundedCornerShape(
            topStart = ObsidianRadius.md,
            topEnd = ObsidianRadius.md,
            bottomStart = if (isUser) ObsidianRadius.md else 6.dp,
            bottomEnd = if (isUser) 6.dp else ObsidianRadius.md
        )
        FrostedGlassContainer(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = shape,
            surfaceColor = if (isUser) ObsidianColors.IceBlueFill else ObsidianColors.GlassSurface,
            borderColor = if (isUser) ObsidianColors.IceBlueBorder else ObsidianColors.GlassBorder,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (!metaLabel.isNullOrBlank()) {
                    Text(
                        text = metaLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUser) ObsidianColors.IceBlueBright else ObsidianColors.IceBlue
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = ObsidianColors.TextPrimary
                    )
                )
                if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                    Spacer(Modifier.height(10.dp))
                    GlassCapsule(selected = true, onClick = onActionClick) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(color = ObsidianColors.IceBlueBright)
                        )
                    }
                }
            }
        }
    }
}
