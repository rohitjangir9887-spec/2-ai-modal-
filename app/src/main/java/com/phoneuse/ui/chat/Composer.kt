package com.phoneuse.ui.chat

import com.phoneuse.i18n.tr
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.ui.theme.IconBtn
import com.phoneuse.ui.theme.PlexSans
import com.phoneuse.ui.theme.PuIcons
import com.phoneuse.ui.theme.SendCircle
import com.phoneuse.ui.theme.StopCircle
import com.phoneuse.ui.theme.pu

/**
 * The pill-shaped input: attachment toggle, multiline text, and a send/stop control.
 * [hasAttachments] lets a message without text be sent.
 */
@Composable
fun Composer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    running: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    attachOpen: Boolean = false,
    onAttach: (() -> Unit)? = null,
    hasAttachments: Boolean = false,
) {
    val c = pu
    val hasText = value.text.isNotBlank()
    val shape = RoundedCornerShape(26.dp)
    val border by animateColorAsState(
        if (running) c.line else c.inputBorder,
        label = "composerBorder",
    )
    Box(
        modifier
            .fillMaxWidth()
            .then(if (running) Modifier.shadow(3.dp, shape, ambientColor = c.text, spotColor = c.text) else Modifier)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, border, shape)
            .padding(5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onAttach != null) AttachButton(attachOpen, onAttach)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .padding(start = if (onAttach != null) 4.dp else 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) {
                    Text(placeholder, fontSize = 16.sp, lineHeight = 22.sp, color = c.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = placeholder },
                    textStyle = TextStyle(fontFamily = PlexSans, fontSize = 16.sp, lineHeight = 22.sp, color = c.text),
                    cursorBrush = SolidColor(c.accent),
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            if (running && hasText) IconBtn(PuIcons.Send, tr("Send instruction", "지시 보내기"), onSend, tint = c.text, iconSize = 20.dp)
            if (running) StopCircle(onStop) else SendCircle(onSend, enabled = hasText || hasAttachments)
        }
    }
}

/** 44dp circle: + on the soft fill (화면, 사진, 파일 첨부), or a filled × while the sheet is open (ChatPhoto). */
@Composable
private fun AttachButton(open: Boolean, onClick: () -> Unit) {
    val c = pu
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (open) c.primary else c.bg)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (open) tr("Close attachments", "첨부 닫기") else tr("Attach screen, photo or file", "화면, 사진, 파일 첨부") },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (open) PuIcons.Close else PuIcons.Plus,
            contentDescription = null,
            tint = if (open) c.onPrimary else c.text,
            modifier = Modifier.size(if (open) 18.dp else 20.dp),
        )
    }
}
