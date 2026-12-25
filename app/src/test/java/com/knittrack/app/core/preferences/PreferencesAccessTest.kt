package com.knittrack.app.core.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.knittrack.app.core.common.ErrorCode
import com.knittrack.app.core.common.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

/** Сбой файла настроек не роняет приложение: чтение отдаёт пустые настройки, запись — ошибку. */
class PreferencesAccessTest {

    private class BrokenDataStore(private val failure: Exception) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw failure }
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw failure
    }

    /** Нечитаемый файл даёт значения по умолчанию. */
    @Test
    fun ioErrorOnReadGivesEmptyPreferences() = runTest {
        assertEquals(emptyPreferences(), BrokenDataStore(IOException("disk")).safeData.first())
    }

    /** Ошибка программы не маскируется под пустые настройки. */
    @Test(expected = IllegalStateException::class)
    fun otherErrorOnReadIsRethrown() = runTest {
        BrokenDataStore(IllegalStateException("bug")).safeData.first()
    }

    /** Сбой записи возвращается типизированной ошибкой. */
    @Test
    fun ioErrorOnWriteBecomesIoError() = runTest {
        val result = BrokenDataStore(IOException("disk")).editSafely("test") {}

        assertEquals(ErrorCode.IO_ERROR, (result as Result.Error).error.code)
    }
}
