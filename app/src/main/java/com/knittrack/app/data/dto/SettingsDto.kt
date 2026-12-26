package com.knittrack.app.data.dto

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

/**
 * Пользовательские предпочтения в бэкапе. Состояние устройства (снимок таймера,
 * показ туториала) сюда не входит.
 */
@Keep
data class SettingsDto(
    /** Имя [com.knittrack.app.domain.entity.ThemeMode]. */
    @SerializedName("themeMode") val themeMode: String? = null,
    /** Включена ли вибрация счётчика. */
    @SerializedName("hapticsEnabled") val hapticsEnabled: Boolean? = null,
    /** Не гаснет ли экран на счётчике. */
    @SerializedName("keepScreenOn") val keepScreenOn: Boolean? = null,
    /** Видна ли кнопка добавления в легенде. */
    @SerializedName("legendAddButtonVisible") val legendAddButtonVisible: Boolean? = null,
    /** Код языка интерфейса. */
    @SerializedName("language") val language: String? = null
)
