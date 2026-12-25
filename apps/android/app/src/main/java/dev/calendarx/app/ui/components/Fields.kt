package dev.calendarx.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.calendarx.app.ui.theme.CxDims
import dev.calendarx.app.ui.theme.CxType
import dev.calendarx.app.ui.theme.LocalCxColors

/** 48 dp bordered field with a label above and a supporting error line (design §4.7/§4.9). */
@Composable
fun CxField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
    mono: Boolean = false,
    singleLine: Boolean = true,
    minHeightDp: Int = 48,
) {
    val c = LocalCxColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(CxDims.fieldRadius)
    val borderColor = when {
        error != null -> c.dangerFill
        focused -> c.accent
        else -> c.inputBorder
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(label, style = CxType.xsMedium, color = c.textMuted)
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeightDp.dp)
                .background(c.surface, shape)
                .border(if (focused) 1.5.dp else 1.dp, borderColor, shape)
                .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 10.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f), contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = (if (mono) CxType.sm else CxType.md), color = c.textMuted)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = singleLine,
                        textStyle = (if (mono) CxType.sm.copy(fontSize = 13.sp) else CxType.md).copy(color = c.text),
                        cursorBrush = SolidColor(c.accent),
                        visualTransformation = visualTransformation,
                        interactionSource = interaction,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                        keyboardActions = KeyboardActions(
                            onNext = { if (onImeAction != null) onImeAction() else Unit },
                            onDone = { if (onImeAction != null) onImeAction() else Unit },
                            onGo = { if (onImeAction != null) onImeAction() else Unit },
                            onSearch = { if (onImeAction != null) onImeAction() else Unit },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (trailing != null) {
                    Spacer(Modifier.width(4.dp))
                    trailing()
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.heightIn(min = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CxIconView(CxIcon.ALERT, tint = c.dangerText, size = 14.dp)
                Spacer(Modifier.width(4.dp))
                Text(error, style = CxType.xs, color = c.dangerText)
            }
        }
    }
}

/** Inline notice / feedback box (grey with danger or accent left bar). */
@Composable
fun CxFeedbackBox(
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = true,
    success: Boolean = false,
) {
    val c = LocalCxColors.current
    val fill = if (success) c.accentSoft else c.surfaceHover
    val bar = if (success) c.accentFill else c.dangerFill
    val textColor = if (success) c.accentOnSoft else c.text
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(fill, shape)
            .border(1.dp, if (success) c.accentBorder else c.border, shape),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Box(Modifier.width(3.dp).heightIn(min = 20.dp).background(bar))
            Spacer(Modifier.width(10.dp))
            CxIconView(if (success) CxIcon.CHECK else CxIcon.ALERT, tint = if (success) c.accentOnSoft else c.dangerText, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            Text(message, style = CxType.xs.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = textColor, modifier = Modifier.weight(1f).padding(end = 10.dp))
        }
    }
}

/** Soft accent info card with a title and body — used to explain how undated reminders work. */
@Composable
fun CxInfoCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: CxIcon = CxIcon.REPEAT,
) {
    val c = LocalCxColors.current
    val shape = RoundedCornerShape(CxDims.cardRadius)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.accentSoft, shape)
            .border(1.dp, c.accentBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        CxIconView(icon, tint = c.accentOnSoft, size = 18.dp, modifier = Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = CxType.smSemi, color = c.text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = CxType.xs.copy(lineHeight = 17.sp), color = c.textSubtle)
        }
    }
}

/** Amber warning banner (cleartext HTTP). */
@Composable
fun CxWarningBanner(message: String, modifier: Modifier = Modifier) {
    val c = LocalCxColors.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(c.bannerBg, shape)
            .border(1.dp, c.bannerBorder, shape),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).heightIn(min = 20.dp).background(c.amber))
            Spacer(Modifier.width(10.dp))
            CxIconView(CxIcon.ALERT, tint = c.amber, size = 16.dp)
            Spacer(Modifier.width(8.dp))
            Text(message, style = CxType.xs.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = c.warningText, modifier = Modifier.weight(1f).padding(end = 10.dp))
        }
    }
}
