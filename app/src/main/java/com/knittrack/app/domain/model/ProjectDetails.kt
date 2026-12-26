package com.knittrack.app.domain.model

import com.knittrack.app.domain.entity.Category
import com.knittrack.app.domain.entity.ProjectName
import com.knittrack.app.domain.entity.RowCount

/**
 * То, что вязальщица задаёт о проекте сама; счёт и место в схеме сюда не входят.
 *
 * @property targetRows Сколько рядов связать; null — цели нет.
 */
data class ProjectDetails(
    val name: ProjectName,
    val category: Category,
    val targetRows: RowCount?
)
