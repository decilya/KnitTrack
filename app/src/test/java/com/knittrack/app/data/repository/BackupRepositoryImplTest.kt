package com.knittrack.app.data.repository

import javax.inject.Singleton
import org.junit.Assert.assertFalse
import org.junit.Test

/** Тесты соглашений DI для [BackupRepositoryImpl]. */
class BackupRepositoryImplTest {

    /**
     * PHILOSOPHY §9: `@Singleton` ставится только на `@Binds` в модуле,
     * а не на реализацию — иначе скоуп задан в двух местах.
     */
    @Test
    fun implementationIsNotAnnotatedWithSingleton() {
        assertFalse(BackupRepositoryImpl::class.java.isAnnotationPresent(Singleton::class.java))
    }
}
