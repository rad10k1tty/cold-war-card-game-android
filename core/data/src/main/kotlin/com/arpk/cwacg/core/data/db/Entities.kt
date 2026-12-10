package com.arpk.cwacg.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey val id: String,
    val schemaVersion: Int,
    val stateJson: String,
    val configJson: String,
    val updatedAt: Long,
    val mode: String,
    val status: String,
)

@Entity(
    tableName = "match_actions",
    primaryKeys = ["matchId", "sequence"],
    foreignKeys = [ForeignKey(entity = MatchEntity::class, parentColumns = ["id"], childColumns = ["matchId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("matchId")],
)
data class ActionEntity(
    val matchId: String,
    val sequence: Int,
    val actionJson: String,
)

@Entity(
    tableName = "match_summaries",
    foreignKeys = [ForeignKey(entity = MatchEntity::class, parentColumns = ["id"], childColumns = ["matchId"], onDelete = ForeignKey.CASCADE)],
)
data class MatchSummaryEntity(
    @PrimaryKey val matchId: String,
    val mode: String,
    val difficulty: String,
    val humanSide: String,
    val status: String,
    val round: Int,
    val ciaScore: Int,
    val kgbScore: Int,
    val winner: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val tutorial: Boolean,
    val actionCount: Int,
)
