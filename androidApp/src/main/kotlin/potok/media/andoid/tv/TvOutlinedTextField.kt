package potok.media.andoid.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun TvOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Search
) {
    var isEditing by remember { mutableStateOf(false) }
    var wasEditing by remember { mutableStateOf(false) }
    val rowFocusRequester = remember { FocusRequester() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            wasEditing = true
        } else if (wasEditing) {
            wasEditing = false
            try {
                rowFocusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    if (isEditing) {
        var hasGainedFocus by remember { mutableStateOf(false) }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = PotokTheme.colors.textSecondary) },
            singleLine = true,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            modifier = modifier
                .focusRequester(focusRequester)
                .onFocusChanged { 
                    if (it.isFocused) {
                        hasGainedFocus = true
                    }
                    if (hasGainedFocus && !it.isFocused) {
                        isEditing = false
                    }
                },
            shape = RoundedCornerShape(8.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = PotokTheme.colors.bgSurfaceHigh,
                unfocusedContainerColor = PotokTheme.colors.bgSurface,
                focusedTextColor = PotokTheme.colors.textPrimary,
                unfocusedTextColor = PotokTheme.colors.textSecondary,
                focusedIndicatorColor = PotokTheme.colors.accent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onSearch = { isEditing = false },
                onDone = { isEditing = false },
                onGo = { isEditing = false },
                onNext = { isEditing = false }
            )
        )
        LaunchedEffect(Unit) {
            try {
                focusRequester.requestFocus()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    } else {
        var isFocused by remember { mutableStateOf(false) }
        val borderCol = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = 0.15f)
        val bgCol = if (isFocused) PotokTheme.colors.bgSurfaceHigh else PotokTheme.colors.bgSurface

        Row(
            modifier = modifier
                .focusRequester(rowFocusRequester)
                .clip(RoundedCornerShape(8.dp))
                .background(bgCol)
                .border(1.5.dp, borderCol, RoundedCornerShape(8.dp))
                .onFocusChanged { isFocused = it.isFocused }
                .clickable { isEditing = true }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(placeholder, color = PotokTheme.colors.textSecondary, fontSize = 16.sp)
                } else {
                    val displayValue = if (visualTransformation is PasswordVisualTransformation) {
                        "•".repeat(value.length)
                    } else {
                        value
                    }
                    Text(displayValue, color = PotokTheme.colors.textPrimary, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailingIcon != null) {
                trailingIcon()
            }
        }
    }
}
