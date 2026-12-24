package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SentinelTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    isError: Boolean = false,
    errorText: String? = null,
    accentColor: Color = SentinelTheme.colors.secondary,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    useMonospace: Boolean = false
) {
    val c = SentinelTheme.colors
    val shape = RoundedCornerShape(SentinelTheme.shapes.inputRadius)

    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            placeholder = placeholder?.let {
                {
                    Text(
                        text = it,
                        color = c.textDim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            singleLine = singleLine,
            isError = isError,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            textStyle = LocalTextStyle.current.copy(
                fontSize = 13.5.sp,
                fontFamily = if (useMonospace) FontFamily.Monospace else FontFamily.Default,
                color = c.textPrimary
            ),
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isError) c.danger else accentColor,
                unfocusedBorderColor = if (isError) c.danger else c.border,
                focusedContainerColor = c.bgInputFocus,
                unfocusedContainerColor = c.bgInput,
                errorContainerColor = c.dangerContainer,
                focusedLabelColor = if (isError) c.danger else accentColor,
                unfocusedLabelColor = c.textMuted,
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary,
                cursorColor = accentColor
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (isError && !errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                color = c.danger,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 8.dp, top = 3.dp)
            )
        }
    }
}
