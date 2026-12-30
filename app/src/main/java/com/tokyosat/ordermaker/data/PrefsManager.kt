package com.tokyosat.ordermaker.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

data class AppSettings(
    val carNo: String = "",
    val salesmanId: String = "",
    val salesmanName: String = "",
    val managerPinHash: String = "",
    val lockPriceEdit: Boolean = false,
    val currency: String = "AED",
    val defaultVatPercent: String = "5",
    val defaultUnit: String = "PCS",
    val lastLoadedCatalogVersion: Int = 0,
    val appUpdateUrl: String = PrefsManager.DEFAULT_UPDATE_URL,
    val lastUpdateCheckMs: Long = 0L
) {
    val isPinEnabled: Boolean get() = managerPinHash.isNotEmpty()
    val hasSalesmanId: Boolean get() = salesmanId.isNotBlank()
}

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("order_maker_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings = AppSettings(
        carNo = prefs.getString(KEY_CAR_NO, "") ?: "",
        salesmanId = prefs.getString(KEY_SALESMAN_ID, "") ?: "",
        salesmanName = prefs.getString(KEY_SALESMAN_NAME, "") ?: "",
        managerPinHash = prefs.getString(KEY_PIN_HASH, "") ?: "",
        lockPriceEdit = prefs.getBoolean(KEY_LOCK_PRICE_EDIT, false),
        currency = prefs.getString(KEY_CURRENCY, "AED") ?: "AED",
        defaultVatPercent = prefs.getString(KEY_VAT_PERCENT, "5") ?: "5",
        defaultUnit = prefs.getString(KEY_DEFAULT_UNIT, "PCS") ?: "PCS",
        lastLoadedCatalogVersion = prefs.getInt(KEY_CATALOG_VERSION, 0),
        appUpdateUrl = prefs.getString(KEY_APP_UPDATE_URL, "")?.takeIf { it.isNotBlank() } ?: DEFAULT_UPDATE_URL,
        lastUpdateCheckMs = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
    )

    fun setCarNo(carNo: String) {
        prefs.edit().putString(KEY_CAR_NO, carNo.trim()).apply()
        _settings.value = load()
    }

    fun setSalesmanProfile(salesmanId: String, salesmanName: String, carNo: String) {
        prefs.edit()
            .putString(KEY_SALESMAN_ID, salesmanId.trim().uppercase())
            .putString(KEY_SALESMAN_NAME, salesmanName.trim())
            .putString(KEY_CAR_NO, carNo.trim())
            .apply()
        _settings.value = load()
    }

    fun setLastLoadedCatalogVersion(version: Int) {
        prefs.edit().putInt(KEY_CATALOG_VERSION, version).apply()
        _settings.value = load()
    }

    fun setAppUpdateUrl(url: String) {
        prefs.edit().putString(KEY_APP_UPDATE_URL, url.trim()).apply()
        _settings.value = load()
    }

    fun markUpdateCheckedNow() {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis()).apply()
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

    fun restoreFromBackup(
        carNo: String,
        vatPercent: String,
        defaultUnit: String,
        salesmanId: String = "",
        salesmanName: String = "",
        appUpdateUrl: String = ""
    ) {
        prefs.edit()
            .putString(KEY_CAR_NO, carNo)
            .putString(KEY_VAT_PERCENT, vatPercent.ifBlank { "5" })
            .putString(KEY_DEFAULT_UNIT, defaultUnit.ifBlank { "PCS" })
            .putString(KEY_SALESMAN_ID, salesmanId)
            .putString(KEY_SALESMAN_NAME, salesmanName)
            .putString(KEY_APP_UPDATE_URL, appUpdateUrl.ifBlank { DEFAULT_UPDATE_URL })
            .apply()
        _settings.value = load()
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_UPDATE_URL = "https://drive.google.com/file/d/1f-TmgcQJWLiN1FAaxqTBtuTIN-nzIOdf/view?usp=sharing"
        private const val KEY_CAR_NO = "car_no"
        private const val KEY_SALESMAN_ID = "salesman_id"
        private const val KEY_SALESMAN_NAME = "salesman_name"
        private const val KEY_PIN_HASH = "manager_pin_hash"
        private const val KEY_LOCK_PRICE_EDIT = "lock_price_edit"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_VAT_PERCENT = "vat_percent"
        private const val KEY_DEFAULT_UNIT = "default_unit"
        private const val KEY_CATALOG_VERSION = "catalog_version"
        private const val KEY_APP_UPDATE_URL = "app_update_url"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
    }
}
