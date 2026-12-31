package com.tahadeab.noorplayer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A timestamped study note or bookmark attached to a media item. Stored locally only. */
@Entity(tableName = "study_notes")
data class StudyNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: String,
    val mediaTitle: String,
    val positionMs: Long,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)
