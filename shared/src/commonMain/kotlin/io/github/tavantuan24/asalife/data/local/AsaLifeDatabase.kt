package io.github.tavantuan24.asalife.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.tavantuan24.asalife.data.local.dao.AlarmDao
import io.github.tavantuan24.asalife.data.local.dao.ChatDao
import io.github.tavantuan24.asalife.data.local.dao.CompanionDao
import io.github.tavantuan24.asalife.data.local.dao.DecorationSlotDao
import io.github.tavantuan24.asalife.data.local.dao.InventoryDao
import io.github.tavantuan24.asalife.data.local.dao.ItemConsumptionDao
import io.github.tavantuan24.asalife.data.local.dao.NudgeStateDao
import io.github.tavantuan24.asalife.data.local.dao.ProfileDao
import io.github.tavantuan24.asalife.data.local.dao.QuestDao
import io.github.tavantuan24.asalife.data.local.dao.ScheduleDao
import io.github.tavantuan24.asalife.data.local.dao.SettingsDao
import io.github.tavantuan24.asalife.data.local.dao.ShopDao
import io.github.tavantuan24.asalife.data.local.dao.WalletDao
import io.github.tavantuan24.asalife.data.local.dao.asahome.AsaHomeCatalogDao
import io.github.tavantuan24.asalife.data.local.dao.asahome.AsaHomeFurnitureDao
import io.github.tavantuan24.asalife.data.local.dao.asahome.AsaHomePurchaseDao
import io.github.tavantuan24.asalife.data.local.dao.asahome.AsaHomeStateDao
import io.github.tavantuan24.asalife.data.local.entity.AlarmEntity
import io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmMissEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmRewardClaimEntity
import io.github.tavantuan24.asalife.data.local.entity.AlarmSessionEntity
import io.github.tavantuan24.asalife.data.local.entity.AppSettingsEntity
import io.github.tavantuan24.asalife.data.local.entity.CompanionStateEntity
import io.github.tavantuan24.asalife.data.local.entity.DecorationSlotEntity
import io.github.tavantuan24.asalife.data.local.entity.InventoryEntryEntity
import io.github.tavantuan24.asalife.data.local.entity.ItemConsumptionEntity
import io.github.tavantuan24.asalife.data.local.entity.NudgeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.ScheduleRuleEntity
import io.github.tavantuan24.asalife.data.local.entity.QuestDefinitionEntity
import io.github.tavantuan24.asalife.data.local.entity.QuestProgressEntity
import io.github.tavantuan24.asalife.data.local.entity.ShopItemEntity
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.FurnitureInventoryEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeMetaEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeProjectEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomePurchaseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HomeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.HouseCatalogEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.OwnedHouseEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.PlacementEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomAppearanceEntity
import io.github.tavantuan24.asalife.data.local.entity.asahome.RoomCatalogEntity

@Database(
    entities = [
        UserProfileEntity::class,
        WalletTransactionEntity::class,
        AppSettingsEntity::class,
        CompanionStateEntity::class,
        QuestDefinitionEntity::class,
        QuestProgressEntity::class,
        ShopItemEntity::class,
        InventoryEntryEntity::class,
        ItemConsumptionEntity::class,
        DecorationSlotEntity::class,
        AlarmEntity::class,
        AlarmSessionEntity::class,
        AlarmMissEntity::class,
        AlarmRewardClaimEntity::class,
        ChatMessageEntity::class,
        NudgeStateEntity::class,
        ScheduleRuleEntity::class,
        HouseCatalogEntity::class,
        RoomCatalogEntity::class,
        FurnitureCatalogEntity::class,
        OwnedHouseEntity::class,
        HomeStateEntity::class,
        FurnitureInventoryEntity::class,
        PlacementEntity::class,
        RoomAppearanceEntity::class,
        HomeProjectEntity::class,
        HomePurchaseEntity::class,
        HomeMetaEntity::class,
    ],
    version = 16,
    exportSchema = true,
)
@ConstructedBy(AsaDatabaseConstructor::class)
abstract class AsaLifeDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun walletDao(): WalletDao

    abstract fun settingsDao(): SettingsDao

    abstract fun companionDao(): CompanionDao

    abstract fun questDao(): QuestDao

    abstract fun shopDao(): ShopDao

    abstract fun inventoryDao(): InventoryDao

    abstract fun itemConsumptionDao(): ItemConsumptionDao

    abstract fun decorationSlotDao(): DecorationSlotDao

    abstract fun alarmDao(): AlarmDao

    abstract fun chatDao(): ChatDao

    abstract fun scheduleDao(): ScheduleDao

    abstract fun nudgeStateDao(): NudgeStateDao

    abstract fun asaHomeCatalogDao(): AsaHomeCatalogDao

    abstract fun asaHomeStateDao(): AsaHomeStateDao

    abstract fun asaHomeFurnitureDao(): AsaHomeFurnitureDao

    abstract fun asaHomePurchaseDao(): AsaHomePurchaseDao
}
