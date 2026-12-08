package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sketches")
data class SketchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val boardName: String,
    val programJson: String,
    val blockCount: Int,
    val updatedAt: Long,
)
