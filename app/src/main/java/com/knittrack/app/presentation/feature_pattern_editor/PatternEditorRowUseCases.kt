package com.knittrack.app.presentation.feature_pattern_editor

import com.knittrack.app.domain.service.AddPatternRowUseCase
import com.knittrack.app.domain.service.DeletePatternRowUseCase
import com.knittrack.app.domain.service.UpdatePatternRowNumberUseCase
import javax.inject.Inject

/**
 * Ряды схемы: добавить в конец, перенести, удалить.
 */
data class PatternEditorRowUseCases @Inject constructor(
    val addPatternRow: AddPatternRowUseCase,
    val updatePatternRowNumber: UpdatePatternRowNumberUseCase,
    val deletePatternRow: DeletePatternRowUseCase
)
