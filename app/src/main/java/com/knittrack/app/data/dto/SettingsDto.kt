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
    /** Включены ли уведомления. */
    @SerializedName("notificationsEnabled") val notificationsEnabled: Boolean? = null,
    /** Видна ли кнопка добавления в легенде. */
    @SerializedName("legendAddButtonVisible") val legendAddButtonVisible: Boolean? = null,
    /** Код языка интерфейса. */
    @SerializedName("language") val language: String? = null
)
