package com.knittrack.app.data.repository

import com.knittrack.app.data.dto.SettingsDto
import io.mockk.coEvery
import io.mockk.mockk

/** Предпочтения-пустышка для тестов, где настройки не участвуют. */
internal fun noBackupPreferences(): BackupPreferences = mockk(relaxUnitFun = true) {
    coEvery { read() } returns SettingsDto()
}
