package com.knittrack.app.data.mapper

import com.knittrack.app.data.dto.PatternDto
import com.knittrack.app.data.dto.PatternRowDto
import com.knittrack.app.data.local.entity.PatternRowEntity
import com.knittrack.app.domain.entity.Pattern
import com.knittrack.app.domain.entity.PatternDirection
import com.knittrack.app.domain.entity.PatternId
import com.knittrack.app.domain.entity.PatternName
import com.knittrack.app.domain.entity.PatternRow
import com.knittrack.app.domain.entity.PatternRowId
import com.knittrack.app.domain.entity.PatternUuid
import com.knittrack.app.domain.entity.RowNumber
import com.knittrack.app.domain.entity.Technique

/** Преобразует в DTO бэкапа. */
fun Pattern.toDto(): PatternDto = PatternDto(
    id = id.value,
    name = name.value,
    technique = technique.name,
    direction = direction.name,
    isReversible = isReversible,
    backgroundImageUri = backgroundImageUri,
    imageOffsetX = imageOffsetX,
    imageOffsetY = imageOffsetY,
    imageScale = imageScale,
    uuid = uuid?.value
)

/** Только метаданные. Ряды, легенда и раппорты приходят отдельными массивами. */
fun PatternDto.toDomain(): Pattern = Pattern(
    id = PatternId.create(id),
    name = PatternName.create(name),
    technique = Technique.fromNameOrDefault(technique),
    direction = PatternDirection.fromNameOrDefault(direction),
    isReversible = isReversible,
    backgroundImageUri = backgroundImageUri,
    imageOffsetX = imageOffsetX,
    imageOffsetY = imageOffsetY,
    imageScale = imageScale,
    uuid = uuid?.let { PatternUuid.createOrNull(it) }
)

/** Преобразует в DTO бэкапа. */
fun PatternRow.toDto(patternId: Long): PatternRowDto = PatternRowDto(
    id = id.value,
    patternId = patternId,
    rowNumber = rowNumber.value
)

/** Восстанавливает доменный объект из DTO. */
fun PatternRowDto.toDomain(): PatternRow = PatternRow(
    id = PatternRowId.create(id),
    rowNumber = RowNumber.create(rowNumber)
)

/** Преобразует DTO в Room Entity. */
fun PatternRowDto.toEntity(): PatternRowEntity = PatternRowEntity(
    id = id,
    patternId = patternId,
    rowNumber = rowNumber
)
