package com.knittrack.app.domain.entity

/** Вид рукоделия. Имена хранятся в базе и бэкапе, подписи на языке пользователя даёт экран. */
enum class Category {
    /** Вязание спицами. */
    KNITTING,

    /** Вязание крючком. */
    CROCHET,

    /** Вышивка крестиком. */
    CROSS_STITCH,

    /** Бисероплетение. */
    BEADING,

    /** Макраме (узелковое плетение). */
    MACRAME,

    /** Другие виды рукоделия. */
    OTHER;

    /** Полотно тянется и меняется после стирки: так ведёт себя только вязаное. */
    val isElastic: Boolean get() = this == KNITTING || this == CROCHET

    /** Фабричные функции и константы [Category]. */
    companion object {
        /** Категория по хранимому имени; [OTHER], если имя испорчено или из будущей версии. */
        fun fromNameOrDefault(name: String): Category =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}
