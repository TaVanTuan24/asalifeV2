package io.github.tavantuan24.asalife.data.local

import androidx.room.RoomDatabaseConstructor

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AsaDatabaseConstructor : RoomDatabaseConstructor<AsaLifeDatabase> {
    override fun initialize(): AsaLifeDatabase
}
