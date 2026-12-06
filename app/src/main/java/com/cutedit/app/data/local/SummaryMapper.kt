package com.cutedit.app.data.local

import com.cutedit.app.domain.model.ProjectSummary

fun ProjectSummaryRow.toSummaryDomain(): ProjectSummary = ProjectSummary(
    id = id,
    name = name,
    updatedAt = updatedAt,
    thumbnailPath = thumbnailPath,
    durationMs = durationMs,
    clipCount = clipCount,
)
