package com.cutedit.app.domain.usecase

import com.cutedit.app.core.common.newId
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect

object ProjectFactory {
    fun empty(
        name: String,
        aspect: ProjectAspect = ProjectAspect.LANDSCAPE_16_9,
        now: Long = System.currentTimeMillis(),
        exportSettings: ExportSettings = ExportSettings(),
    ): Project = Project(
        id = newId(),
        name = name,
        createdAt = now,
        updatedAt = now,
        aspect = aspect,
        exportSettings = exportSettings,
    )

    fun defaultName(now: Long = System.currentTimeMillis()): String {
        val formatter = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
        return "Project · ${formatter.format(java.util.Date(now))}"
    }
}
