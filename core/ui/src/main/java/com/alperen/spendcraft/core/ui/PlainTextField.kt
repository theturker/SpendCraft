package com.alperen.spendcraft.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign

/**
 * Kenarlıksız, kompakt metin alanı.
 *
 * Neden özel bir bileşen: Material3 [androidx.compose.material3.OutlinedTextField]
 * içeride `defaultMinSize(minHeight = 56.dp)` uyguluyor ve floating label için
 * dikey boşluk ayırıyor. Bu ekranlarda label kullanılmadığı ve kenarlık zaten
 * saydam yapıldığı için o alan boşa gidiyor; form satırları ~80dp'ye çıkıp
 * iOS'taki karşılıklarının iki katı görünüyordu. Burada yükseklik yalnızca
 * içeriğe göre oluşuyor, dış boşluğu çağıran taraf belirliyor.
 */
@Composable
fun PlainTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    readOnly: Boolean = false,
    textAlign: TextAlign? = null
) {
    val resolved = textStyle.copy(
        color = if (textStyle.color == Color.Unspecified) LocalContentColor.current else textStyle.color,
        textAlign = textAlign ?: textStyle.textAlign
    )

    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty() && placeholder != null) {
            Text(
                text = placeholder,
                style = resolved,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = resolved,
            keyboardOptions = keyboardOptions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            readOnly = readOnly,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
        )
    }
}
