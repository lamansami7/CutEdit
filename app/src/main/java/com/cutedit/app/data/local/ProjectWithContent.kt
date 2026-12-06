package com.cutedit.app.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class ProjectWithContent(
    @Embedded val project: ProjectEntity,
    @Relation(parentColumn = "id", entityColumn = "projectId")
    val assets: List<AssetEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId")
    val clips: List<ClipEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId")
    val audioClips: List<AudioClipEntity>,
    @Relation(parentColumn = "id", entityColumn = "projectId")
    val textOverlays: List<TextOverlayEntity>,
)
