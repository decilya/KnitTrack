package com.knittrack.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.knittrack.app.data.local.entity.CardMeasurementEntity
import com.knittrack.app.data.local.entity.CraftCardEntity
import com.knittrack.app.data.local.entity.CraftCardWithMeasurements

/** DAO карточек вещей. */
@Dao
interface CraftCardDao {

    /** Карточка проекта или null, если её не заполняли. */
    @Transaction
    @Query("SELECT * FROM craft_cards WHERE project_id = :projectId")
    suspend fun getCard(projectId: Long): CraftCardWithMeasurements?

    /** Все карточки. */
    @Transaction
    @Query("SELECT * FROM craft_cards ORDER BY project_id")
    suspend fun getAllCards(): List<CraftCardWithMeasurements>

    /** Заменяет карточку вместе с мерками. */
    @Transaction
    suspend fun replaceCard(card: CraftCardWithMeasurements) {
        deleteCard(card.card.projectId)
        insertCard(card.card)
        insertMeasurements(card.measurements)
    }

    /** Удаляет карточку, мерки уходят каскадом. Вызывается из [replaceCard]. */
    @Query("DELETE FROM craft_cards WHERE project_id = :projectId")
    suspend fun deleteCard(projectId: Long)

    /** Вставка карточки. Вызывается из [replaceCard]. */
    @Insert
    suspend fun insertCard(card: CraftCardEntity)

    /** Вставка мерок. Вызывается из [replaceCard]. */
    @Insert
    suspend fun insertMeasurements(measurements: List<CardMeasurementEntity>)
}
