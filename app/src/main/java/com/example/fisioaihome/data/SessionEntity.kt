package com.example.fisioaihome.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    val reps: Int,

    // duração da sessão em SEGUNDOS
    val durationSeconds: Long,

    // data/hora da sessão
    val timestamp: Long = System.currentTimeMillis()
)
