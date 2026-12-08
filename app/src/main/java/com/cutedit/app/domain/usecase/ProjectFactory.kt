package com.cutedit.app.domain.usecase

import com.cutedit.app.core.common.newId
import com.cutedit.app.domain.model.ExportSettings
import com.cutedit.app.domain.model.Project
import com.cutedit.app.domain.model.ProjectAspect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    fun defaultName(now: Long = System.currentTimeMillis()): String = datedName("Project", now)

    /** "Neon Pulse · 7 Dec" — a dated name keeps template projects distinguishable. */
    fun datedName(base: String, now: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("d MMM", Locale.getDefault())
        return "$base · ${formatter.format(Date(now))}"
    }
}
