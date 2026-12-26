package com.alperen.spendcraft.core.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reklam izni. Google'ın izin aracı (UMP) platform tarafında çalışır ve sonucu buraya yazar;
 * izin gelmeden hiçbir reklam istenmez.
 */
object AdConsent {
    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private var privacyOptionsPresenter: (() -> Unit)? = null

    fun update(canRequestAds: Boolean, privacyOptionsRequired: Boolean) {
        _canRequestAds.value = canRequestAds
        _privacyOptionsRequired.value = privacyOptionsRequired
    }

    fun setPrivacyOptionsPresenter(presenter: (() -> Unit)?) {
        privacyOptionsPresenter = presenter
    }

    fun showPrivacyOptions() {
        privacyOptionsPresenter?.invoke()
    }
}
