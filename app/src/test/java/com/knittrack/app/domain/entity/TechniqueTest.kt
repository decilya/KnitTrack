package com.knittrack.app.domain.entity

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [Technique].
 */
class TechniqueTest {

    /** Техника KNITTING восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withKnitting_returnsKnitting() {
        assertEquals(Technique.KNITTING, Technique.fromNameOrDefault("KNITTING"))
    }

    /** Техника CROCHET восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withCrochet_returnsCrochet() {
        assertEquals(Technique.CROCHET, Technique.fromNameOrDefault("CROCHET"))
    }

    /** Техника CROSS_STITCH восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withCrossStitch_returnsCrossStitch() {
        assertEquals(Technique.CROSS_STITCH, Technique.fromNameOrDefault("CROSS_STITCH"))
    }

    /** Техника BEADING восстанавливается по имени. */
    @Test
    fun fromNameOrDefault_withBeading_returnsBeading() {
        assertEquals(Technique.BEADING, Technique.fromNameOrDefault("BEADING"))
    }

    /** Неизвестное имя заменяется на KNITTING. */
    @Test
    fun fromNameOrDefault_withUnknown_returnsKnitting() {
        assertEquals(Technique.KNITTING, Technique.fromNameOrDefault("UNKNOWN"))
    }

    /** Имена техник не меняются: они хранятся в базе. */
    @Test
    fun name_isStable() {
        assertEquals("KNITTING", Technique.KNITTING.name)
        assertEquals("CROCHET", Technique.CROCHET.name)
        assertEquals("CROSS_STITCH", Technique.CROSS_STITCH.name)
        assertEquals("BEADING", Technique.BEADING.name)
    }
}
