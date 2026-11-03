package io.github.tavantuan24.asalife.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.tavantuan24.asalife.data.local.dao.ProfileDao
import io.github.tavantuan24.asalife.data.local.dao.WalletDao
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity

@Database(
    entities = [UserProfileEntity::class, WalletTransactionEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(AsaDatabaseConstructor::class)
abstract class AsaLifeDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun walletDao(): WalletDao
}
