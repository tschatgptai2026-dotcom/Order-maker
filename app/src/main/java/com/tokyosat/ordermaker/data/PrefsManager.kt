package com.tokyosat.ordermaker.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

data class AppSettings(
    val carNo: String = "",
    val managerPinHash: String = "",
    val lockPriceEdit: Boolean = false,
    val currency: String = "AED",
    val defaultVatPercent: String = "5",
    val defaultUnit: String = "PCS"
) {
    val isPinEnabled: Boolean get() = managerPinHash.isNotEmpty()
}

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("order_maker_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = AppSettings(
        carNo = prefs.getString(KEY_CAR_NO, "") ?: "",
        managerPinHash = prefs.getString(KEY_PIN_HASH, "") ?: "",
        lockPriceEdit = prefs.getBoolean(KEY_LOCK_PRICE_EDIT, false),
        currency = prefs.getString(KEY_CURRENCY, "AED") ?: "AED",
        defaultVatPercent = prefs.getString(KEY_VAT_PERCENT, "5") ?: "5",
        defaultUnit = prefs.getString(KEY_DEFAULT_UNIT, "PCS") ?: "PCS"
    )

    fun setCarNo(carNo: String) {
        prefs.edit().putString(KEY_CAR_NO, carNo.trim()).apply()
        _settings.value = load()
    }

    fun setManagerPin(pin: String) {
        val hash = if (pin.isBlank()) "" else sha256(pin.trim())
        prefs.edit().putString(KEY_PIN_HASH, hash).apply()
        if (hash.isEmpty()) {
            prefs.edit().putBoolean(KEY_LOCK_PRICE_EDIT, false).apply()
        }
        _settings.value = load()
    }

    fun verifyPin(pin: String): Boolean {
        val stored = _settings.value.managerPinHash
        if (stored.isEmpty()) return true
        return sha256(pin.trim()) == stored
    }

    fun setLockPriceEdit(locked: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_PRICE_EDIT, locked).apply()
        _settings.value = load()
    }

    fun setVatPercent(vat: String) {
        val cleaned = vat.trim().ifEmpty { "5" }
        prefs.edit().putString(KEY_VAT_PERCENT, cleaned).apply()
        _settings.value = load()
    }

    fun setDefaultUnit(unit: String) {
        val cleaned = unit.trim().uppercase().ifEmpty { "PCS" }
        prefs.edit().putString(KEY_DEFAULT_UNIT, cleaned).apply()
        _settings.value = load()
    }

    fun restoreFromBackup(carNo: String, vatPercent: String, defaultUnit: String) {
        prefs.edit()
            .putString(KEY_CAR_NO, carNo)
            .putString(KEY_VAT_PERCENT, vatPercent.ifBlank { "5" })
            .putString(KEY_DEFAULT_UNIT, defaultUnit.ifBlank { "PCS" })
            .apply()
        _settings.value = load()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_CAR_NO = "car_no"
        private const val KEY_PIN_HASH = "manager_pin_hash"
        private const val KEY_LOCK_PRICE_EDIT = "lock_price_edit"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_VAT_PERCENT = "vat_percent"
        private const val KEY_DEFAULT_UNIT = "default_unit"
    }
}
