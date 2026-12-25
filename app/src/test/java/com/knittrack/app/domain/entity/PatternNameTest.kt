package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [PatternName].
 */
class PatternNameTest {

    /** Корректное имя сохраняется. */
    @Test
    fun create_withValidName_returnsValue() {
        assertEquals("Свитер", PatternName.create("Свитер").value)
    }

    /** Пустое имя бросает исключение. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withBlankName_throws() {
        PatternName.create("   ")
    }

    /** Имя предельной длины допустимо. */
    @Test
    fun create_withExactlyMaxLength_ok() {
        val name = "a".repeat(PatternName.MAX_LENGTH)
        assertEquals(PatternName.MAX_LENGTH, PatternName.create(name).value.length)
    }

    /** Слишком длинное имя отклоняется. */
    @Test(expected = IllegalArgumentException::class)
    fun create_withTooLongName_throws() {
        PatternName.create("a".repeat(PatternName.MAX_LENGTH + 1))
    }

    /** Для пустого имени возвращается null. */
    @Test
    fun createOrNull_withBlankName_returnsNull() {
        assertNull(PatternName.createOrNull("   "))
    }

    /** Пустое имя заменяется именем по умолчанию. */
    @Test
    fun createOrDefault_withBlankName_returnsDefault() {
        assertEquals(PatternName.DEFAULT, PatternName.createOrDefault("   "))
    }

    /** Равные имена равны как значения. */
    @Test
    fun valueClass_structuralEquality() {
        assertEquals(PatternName.create("A"), PatternName.create("A"))
    }

    /** Предельная длина совпадает с ограничением имени проекта. */
    @Test
    fun maxLength_isSynchronizedWithProjectName() {
        assertEquals(ProjectName.MAX_LENGTH, PatternName.MAX_LENGTH)
    }
}
