package com.alperen.spendcraft.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Premium durumunun composition boyunca taşındığı yer.
 *
 * `core:ui`, billing/premium modüllerine bağımlı değil (ve olmamalı); bu yüzden
 * gerçek değer uygulama kökünde `CompositionLocalProvider(LocalIsPremium provides ...)`
 * ile sağlanır. Reklam bileşenleri ve premium'a özel ekranlar bu değeri okur.
 *
 * Varsayılan `false`: preview'larda ve sağlayıcı unutulursa reklamlı (ücretsiz)
 * deneyim gösterilir — yanlışlıkla premium açmaktan iyidir.
 */
val LocalIsPremium = staticCompositionLocalOf { false }

/**
 * Kullanıcı premium mi?
 *
 * (Önceki hali sabit `false` döndürüyordu; abonelik satın alınsa bile reklamlar
 * kapanmıyordu.)
 */
@Composable
@ReadOnlyComposable
fun rememberIsPremium(): Boolean = LocalIsPremium.current
