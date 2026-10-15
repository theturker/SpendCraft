package com.alperen.spendcraft.ui.components.liquidglass

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import androidx.annotation.DrawableRes
import com.alperen.spendcraft.core.ui.R as CoreUiR
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Liquid Glass Bottom Navigation Bar
 *
 * Görsel kimlik (cam kapsül) korunuyor; Android tarafındaki davranışlar platform
 * beklentilerine göre düzeltildi:
 *
 *  - **Tema**: koyu/açık ayrımı artık `isSystemInDarkTheme()` yerine uygulamanın
 *    kendi temasından (MaterialTheme) türetiliyor. Kullanıcı Ayarlar'dan "Açık"
 *    seçtiğinde sistem koyu modda olsa bile bar da açık görünür.
 *  - **Erişilebilirlik**: her sekme `selectable(role = Role.Tab)`; TalkBack artık
 *    "sekme, seçili, 2/5" diye okur. Önceden yalnızca tıklanabilir bir kutuydu ve
 *    seçili sekme duyurulmuyordu.
 *  - **Haptik**: `FLAG_IGNORE_VIEW_SETTING` kaldırıldı; kullanıcı dokunsal geri
 *    bildirimi kapattıysa buna saygı duyulur. Ayrıca yalnızca sekme *değişince*
 *    titrer.
 *  - **Seçili ikon**: `selectedIcon` artık gerçekten kullanılıyor (dolu/ince ayrım).
 *  - **Etiket**: 8sp okunabilirlik sınırının altındaydı; 11sp'ye çıkarıldı, bar
 *    yüksekliği sabit değil minimum olarak tanımlandı ki büyük yazı tipi
 *    ayarlarında içerik kırpılmasın.
 *  - **Rozet**: okunmamış bildirim sayısı gibi durumlar için `badgeCount`.
 *  - **Yeniden seçim**: zaten seçili sekmeye basmak gereksiz navigasyon
 *    tetiklemez; ayrı bir [onReselect] geri çağrısına düşer.
 *
 * @param items Navigasyon öğeleri
 * @param selectedIndex Seçili sekme
 * @param onItemSelected Farklı bir sekme seçildiğinde
 * @param onReselect Zaten seçili sekmeye tekrar basıldığında (ör. başa dön)
 * @param floating Alttan boşluklu "yüzen" yerleşim
 * @param handleSafeInsets Navigation bar inset'ini bu bileşen mi eklesin
 * @param visible Görünürlük (klavye/scroll durumuna göre)
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<LiquidGlassNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    floating: Boolean = true,
    handleSafeInsets: Boolean = true,
    visible: Boolean = true,
    onReselect: (Int) -> Unit = {}
) {
    // Uygulamanın aktif teması. Sistem temasını doğrudan okumak, kullanıcının
    // uygulama içi tema tercihini görmezden gelirdi.
    val isDarkMode = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = androidx.compose.animation.core.tween(
                LiquidGlassThemeTokens.barShowHideDuration
            )
        ) + slideInVertically(
            animationSpec = androidx.compose.animation.core.tween(
                LiquidGlassThemeTokens.barShowHideDuration
            )
        ) { it },
        exit = fadeOut(
            animationSpec = androidx.compose.animation.core.tween(
                LiquidGlassThemeTokens.barShowHideDuration
            )
        ) + slideOutVertically(
            animationSpec = androidx.compose.animation.core.tween(
                LiquidGlassThemeTokens.barShowHideDuration
            )
        ) { it }
    ) {
        val borderColor = if (isDarkMode) {
            LiquidGlassThemeTokens.Dark.glassBorder
        } else {
            LiquidGlassThemeTokens.Light.glassBorder
        }
        val barShape = RoundedCornerShape(LiquidGlassThemeTokens.barCornerRadius)

        Box(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (handleSafeInsets) Modifier.navigationBarsPadding() else Modifier
                )
                .padding(
                    horizontal = LiquidGlassThemeTokens.barHorizontalPadding,
                    vertical = if (floating) LiquidGlassThemeTokens.barBottomOffset else 0.dp
                )
        ) {
            LiquidGlassBlurSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    // Sabit `height` yerine minimum: yazı tipi ölçeği büyütülünce
                    // etiketler kırpılmak yerine barı büyütür.
                    .heightIn(min = LiquidGlassThemeTokens.barHeight)
                    .shadow(
                        elevation = LiquidGlassThemeTokens.shadowElevation,
                        shape = barShape,
                        clip = false
                    )
                    .clip(barShape)
                    // Gerçek bir kenar çizgisi. (Önceki kod "border rim" adıyla
                    // yüzeyin tamamını yarı saydam bir dikdörtgenle boyuyordu.)
                    .border(width = 1.dp, color = borderColor, shape = barShape),
                isDarkMode = isDarkMode
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        // selectableGroup(): TalkBack'in "2 / 5" konum bilgisini
                        // verebilmesi için sekmelerin tek bir grup olduğunu bildirir.
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        LiquidGlassTabItem(
                            item = item,
                            isSelected = selectedIndex == index,
                            onClick = {
                                if (selectedIndex == index) onReselect(index) else onItemSelected(index)
                            },
                            isDarkMode = isDarkMode,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tek bir sekme.
 */
@Composable
private fun LiquidGlassTabItem(
    item: LiquidGlassNavItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current

    // Büyük yazı tipi ölçeğinde 5 etiket yan yana sığmıyor ve "Ayarl…" gibi
    // okunamaz kırpmalara dönüşüyor. Bu noktadan sonra etiketi gizleyip ikona
    // yer açmak Material'ın da önerdiği davranış; ekran okuyucu başlığı zaten
    // contentDescription'dan okuduğu için erişilebilirlikten kayıp yok.
    val showLabel = LocalDensity.current.fontScale <= 1.3f

    val iconColor = if (isSelected) {
        if (isDarkMode) LiquidGlassThemeTokens.Dark.iconSelected
        else LiquidGlassThemeTokens.Light.iconSelected
    } else {
        if (isDarkMode) LiquidGlassThemeTokens.Dark.iconDefault
        else LiquidGlassThemeTokens.Light.iconDefault
    }

    val labelColor = if (isSelected) {
        if (isDarkMode) LiquidGlassThemeTokens.Dark.labelSelected
        else LiquidGlassThemeTokens.Light.labelSelected
    } else {
        if (isDarkMode) LiquidGlassThemeTokens.Dark.labelDefault
        else LiquidGlassThemeTokens.Light.labelDefault
    }

    val pillBackground = if (isDarkMode) {
        LiquidGlassThemeTokens.Dark.pillBackground
    } else {
        LiquidGlassThemeTokens.Light.pillBackground
    }

    val labelAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.75f,
        animationSpec = androidx.compose.animation.core.tween(
            LiquidGlassThemeTokens.selectionAnimationDuration
        ),
        label = "labelAlpha"
    )

    // Token'larda tanımlıydı ama hiç kullanılmıyordu; seçimde hafif bir yay
    // hareketi platformdaki "seçildi" hissini veriyor.
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) {
            LiquidGlassThemeTokens.iconScaleSelected
        } else {
            LiquidGlassThemeTokens.iconScaleUnselected
        },
        animationSpec = LiquidGlassThemeTokens.iconScaleSpring,
        label = "iconScale"
    )

    Box(
        modifier = modifier
            // Materyal minimum dokunma hedefi. `fillMaxHeight()` DEĞİL: bar artık
            // sabit yükseklikte olmadığı için sekme, üstten gelen sınırsız yükseklik
            // kısıtını doldurup barı tüm ekrana yayardı.
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(LiquidGlassThemeTokens.pillCornerRadius))
            .then(if (isSelected) Modifier.background(pillBackground) else Modifier)
            .selectable(
                selected = isSelected,
                // Role.Tab: ekran okuyucu "sekme" ve "seçili" durumunu duyurur.
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = {
                    if (!isSelected) {
                        // FLAG_IGNORE_VIEW_SETTING yok: kullanıcı dokunsal geri
                        // bildirimi kapattıysa titremez.
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    }
                    onClick()
                }
            )
            .padding(
                horizontal = LiquidGlassThemeTokens.pillPaddingHorizontal,
                vertical = LiquidGlassThemeTokens.pillPaddingVertical
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            // İkon + etiket + rozet tek bir duyuru olsun; TalkBack başlığı iki kez
            // okumasın diye semantikler burada toplanıyor.
            modifier = Modifier.clearAndSetSemantics {
                this.contentDescription = item.contentDescription()
            }
        ) {
            val icon = if (isSelected) item.selectedIcon else item.icon

            BadgedBox(
                badge = {
                    val count = item.badgeCount
                    if (count != null && count > 0) {
                        Badge { Text(if (count > 99) "99+" else count.toString()) }
                    }
                }
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(LiquidGlassThemeTokens.iconSize)
                        .scale(iconScale)
                )
            }

            if (showLabel) {
                Spacer(modifier = Modifier.height(LiquidGlassThemeTokens.iconLabelSpacing))

                Text(
                    text = item.title,
                    fontSize = LiquidGlassThemeTokens.labelFontSize.sp,
                    // Tema bodyLarge'ın 24sp satır yüksekliğini miras alırsa etiket,
                    // ikondan görünür şekilde uzaklaşır; satırı fontla orantılı tut.
                    lineHeight = (LiquidGlassThemeTokens.labelFontSize + 2).sp,
                    style = androidx.compose.ui.text.TextStyle(
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both
                        )
                    ),
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = labelColor.copy(alpha = labelAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Rozet varsa ekran okuyucuya sayıyı da bildir. */
private fun LiquidGlassNavItem.contentDescription(): String {
    val count = badgeCount
    return if (count != null && count > 0) "$title, $count" else title
}

/**
 * Navigation Item Data Class
 */
data class LiquidGlassNavItem(
    val route: String,
    val title: String,
    /**
     * İkonlar `ImageVector` yerine drawable kaynağı olarak tutuluyor.
     *
     * `SFSymbolsTabBar` içindeki elle yazılmış vektörler ("simplified version"
     * notuyla) dişliyi 13 köşeli bir çokgen olarak çiziyordu ve ekranda dişli
     * gibi görünmüyordu. `core:ui` altındaki `ic_*` drawable'ları ise doğru
     * çizimler ve uygulamanın geri kalanı da zaten onları kullanıyor.
     */
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
    /** Rozet sayısı (ör. okunmamış bildirim). null/0 ise rozet gösterilmez. */
    val badgeCount: Int? = null
)

/**
 * Standart 5 sekme.
 *
 * @param unreadCount Bildirim rozetinin sayısı (0 ise rozet yok)
 */
@Composable
fun getParatikBottomNavItems(
    context: android.content.Context,
    unreadCount: Int = 0
): List<LiquidGlassNavItem> {
    return listOf(
        LiquidGlassNavItem(
            route = "home",
            title = context.getString(com.alperen.spendcraft.R.string.tab_home),
            icon = CoreUiR.drawable.ic_house_outline,
            selectedIcon = CoreUiR.drawable.ic_house_fill
        ),
        LiquidGlassNavItem(
            route = "transactions",
            title = context.getString(com.alperen.spendcraft.R.string.tab_transactions),
            icon = CoreUiR.drawable.ic_list_bullet_outline,
            selectedIcon = CoreUiR.drawable.ic_list_bullet
        ),
        LiquidGlassNavItem(
            route = "reports",
            title = context.getString(com.alperen.spendcraft.R.string.tab_reports),
            icon = CoreUiR.drawable.ic_chart_bar_outline,
            selectedIcon = CoreUiR.drawable.ic_chart_bar_fill
        ),
        LiquidGlassNavItem(
            route = "categories",
            title = context.getString(com.alperen.spendcraft.R.string.tab_categories),
            icon = CoreUiR.drawable.ic_folder_outline,
            selectedIcon = CoreUiR.drawable.ic_folder_fill
        ),
        LiquidGlassNavItem(
            route = "settings",
            title = context.getString(com.alperen.spendcraft.R.string.tab_settings),
            icon = CoreUiR.drawable.ic_gearshape_outline,
            selectedIcon = CoreUiR.drawable.ic_gearshape_fill,
            badgeCount = unreadCount
        )
    )
}
