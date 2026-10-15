package com.alperen.spendcraft.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Kategori ikon seçenekleri (SF Symbol adı → drawable). */
private val CategoryIconOptions = listOf(
    "cart.fill" to R.drawable.ic_cart_fill,
    "fork.knife" to R.drawable.ic_fork_knife,
    "house.fill" to R.drawable.ic_house_fill,
    "car.fill" to R.drawable.ic_car_fill,
    "airplane" to R.drawable.ic_airplane,
    "bolt.fill" to R.drawable.ic_bolt_fill,
    "bag.fill" to R.drawable.ic_bag_fill,
    "gift.fill" to R.drawable.ic_gift_fill,
    "book.fill" to R.drawable.ic_book_fill,
    "gamecontroller.fill" to R.drawable.ic_gamecontroller_fill,
    "film.fill" to R.drawable.ic_film_fill,
    "heart.fill" to R.drawable.ic_heart_fill,
    "creditcard.fill" to R.drawable.ic_creditcard_fill,
    "pills.fill" to R.drawable.ic_pills_fill,
    "briefcase.fill" to R.drawable.ic_briefcase_fill,
    "graduationcap.fill" to R.drawable.ic_graduationcap_fill,
    "phone.fill" to R.drawable.ic_phone_fill,
    "tram.fill" to R.drawable.ic_tram_fill
)

private val CategoryColorOptions = listOf(
    R.string.color_blue to IOSColors.Blue,
    R.string.color_green to IOSColors.Green,
    R.string.color_red to IOSColors.Red,
    R.string.color_orange to IOSColors.Orange,
    R.string.color_purple to IOSColors.Purple,
    R.string.color_pink to IOSColors.Pink,
    R.string.color_yellow to IOSColors.Yellow,
    R.string.color_brown to Color(0xFF8D6E63),
    R.string.color_indigo to Color(0xFF5E35B1),
    R.string.color_cyan to IOSColors.Cyan,
    R.string.color_mint to IOSColors.Mint,
    R.string.color_teal to IOSColors.Teal
)

private const val GridColumns = 6

/**
 * Yeni kategori bottom sheet'i.
 *
 * @param initialIsIncome Gelir/gider seçicisini gösterir ve başlangıç değerini verir.
 *   `null` ise tip seçici gösterilmez ve kategori gider olarak kaydedilir.
 * @param onSave (ad, ikon adı, #RRGGBB renk, gelir mi)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCategorySheet(
    onSave: (name: String, icon: String, color: String, isIncome: Boolean) -> Unit,
    onDismiss: () -> Unit,
    initialIsIncome: Boolean? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf(CategoryIconOptions.first().first) }
    var selectedColor by remember { mutableStateOf(IOSColors.Blue) }
    var isIncome by remember { mutableStateOf(initialIsIncome ?: false) }

    // Kapanış animasyonu bitmeden state'i kaldırmak sheet'i aniden yok ederdi.
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
        ) {
            Text(
                text = stringResource(R.string.category_new),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Spacer(Modifier.height(0.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.category_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    )
                )

                if (initialIsIncome != null) {
                    TypeSegmentedControl(isIncome = isIncome, onChange = { isIncome = it })
                }

                SectionTitle(stringResource(R.string.category_select_icon))
                IconGrid(
                    selectedIcon = selectedIcon,
                    color = selectedColor,
                    onSelect = { selectedIcon = it }
                )

                SectionTitle(stringResource(R.string.category_select_color))
                ColorGrid(selected = selectedColor, onSelect = { selectedColor = it })

                SectionTitle(stringResource(R.string.category_preview))
                PreviewCard(
                    name = name.ifBlank { stringResource(R.string.category_name) },
                    iconRes = CategoryIconOptions.firstOrNull { it.first == selectedIcon }?.second
                        ?: R.drawable.ic_circle_fill,
                    color = selectedColor,
                    isPlaceholder = name.isBlank()
                )

                Spacer(Modifier.height(4.dp))
            }

            Button(
                onClick = {
                    closeThen { onSave(name.trim(), selectedIcon, selectedColor.toHexString(), isIncome) }
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .height(52.dp)
            ) {
                Text(
                    text = stringResource(R.string.category_add_button),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun TypeSegmentedControl(isIncome: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(false to R.string.category_expense, true to R.string.category_income).forEach { (income, label) ->
            val selected = isIncome == income
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onChange(income) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(label),
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun IconGrid(selectedIcon: String, color: Color, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CategoryIconOptions.chunked(GridColumns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { (iconName, iconRes) ->
                    val selected = selectedIcon == iconName
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) color else color.copy(alpha = 0.15f))
                            .clickable { onSelect(iconName) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = if (selected) Color.White else color,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                // Son satır eksikse hücre genişlikleri bozulmasın.
                repeat(GridColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ColorGrid(selected: Color, onSelect: (Color) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CategoryColorOptions.chunked(GridColumns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { (nameRes, color) ->
                    val label = stringResource(nameRes)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .border(
                                width = 2.5.dp,
                                color = if (selected == color) color else Color.Transparent,
                                shape = CircleShape
                            )
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable { onSelect(color) }
                            .semantics { contentDescription = label }
                    )
                }
                repeat(GridColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PreviewCard(name: String, iconRes: Int, color: Color, isPlaceholder: Boolean) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaceholder) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun Color.toHexString(): String {
    val r = (red * 255).toInt()
    val g = (green * 255).toInt()
    val b = (blue * 255).toInt()
    return String.format("#%02X%02X%02X", r, g, b)
}
