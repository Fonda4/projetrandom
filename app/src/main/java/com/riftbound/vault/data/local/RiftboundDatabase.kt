package com.riftbound.vault.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.riftbound.vault.data.local.dao.CardJournalDao
import com.riftbound.vault.data.local.dao.CatalogDao
import com.riftbound.vault.data.local.dao.CollectionDao
import com.riftbound.vault.data.local.dao.DeckDao
import com.riftbound.vault.data.local.dao.FavoriteDao
import com.riftbound.vault.data.local.dao.ExhibitionDao
import com.riftbound.vault.data.local.dao.PriceDao
import com.riftbound.vault.data.local.dao.PriceHistoryDao
import com.riftbound.vault.data.local.entity.CardEntity
import com.riftbound.vault.data.local.entity.CardJournalEntity
import com.riftbound.vault.data.local.entity.CardPriceEntity
import com.riftbound.vault.data.local.entity.CardSetEntity
import com.riftbound.vault.data.local.entity.DeckCardEntity
import com.riftbound.vault.data.local.entity.DeckEntity
import com.riftbound.vault.data.local.entity.FavoriteCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionCardEntity
import com.riftbound.vault.data.local.entity.ExhibitionEntity
import com.riftbound.vault.data.local.entity.OwnedCardEntity
import com.riftbound.vault.data.local.entity.PortfolioSnapshotEntity
import com.riftbound.vault.data.local.entity.PriceHistoryEntity
import com.riftbound.vault.data.local.entity.WatchlistAlertEntity

@Database(
    entities = [
        CardSetEntity::class,
        CardEntity::class,
        OwnedCardEntity::class,
        CardJournalEntity::class,
        CardPriceEntity::class,
        DeckEntity::class,
        DeckCardEntity::class,
        PriceHistoryEntity::class,
        PortfolioSnapshotEntity::class,
        WatchlistAlertEntity::class,
        FavoriteCardEntity::class,
        ExhibitionEntity::class,
        ExhibitionCardEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class RiftboundDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun collectionDao(): CollectionDao
    abstract fun priceDao(): PriceDao
    abstract fun deckDao(): DeckDao
    abstract fun priceHistoryDao(): PriceHistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun cardJournalDao(): CardJournalDao
    abstract fun exhibitionDao(): ExhibitionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `decks` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `isGeneral` INTEGER NOT NULL,
                        `uniqueByCardName` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `deck_cards` (
                        `deckId` TEXT NOT NULL,
                        `cardId` TEXT NOT NULL,
                        `cardCleanName` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`deckId`, `cardId`),
                        FOREIGN KEY(`deckId`) REFERENCES `decks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_deck_cards_deckId` ON `deck_cards` (`deckId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_deck_cards_cardId` ON `deck_cards` (`cardId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_deck_cards_deckId_cardCleanName` ON `deck_cards` (`deckId`, `cardCleanName`)")
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `decks` (`id`, `name`, `description`, `isGeneral`, `uniqueByCardName`, `createdAt`, `updatedAt`)
                    VALUES ('${DeckEntity.GENERAL_DECK_ID}', '${DeckEntity.GENERAL_DECK_NAME}', '${DeckEntity.GENERAL_DECK_DESCRIPTION}', 1, 0, $now, $now)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `lowestWithShipping` REAL")
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `listingsCount` INTEGER")
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `lastSalePrice` REAL")
                db.execSQL("ALTER TABLE `card_prices` ADD COLUMN `lastSaleDate` TEXT")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `owned_cards` ADD COLUMN `purchaseCurrency` TEXT NOT NULL DEFAULT 'EUR'")
                db.execSQL("DROP INDEX IF EXISTS `index_owned_cards_cardId`")
                db.execSQL("DROP INDEX IF EXISTS `index_card_prices_cardId`")
                db.execSQL("DROP INDEX IF EXISTS `index_deck_cards_deckId`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_setId_collectorNumber_name` ON `cards` (`setId`, `collectorNumber`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_prices_source` ON `card_prices` (`source`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_deck_cards_deckId_addedAt` ON `deck_cards` (`deckId`, `addedAt`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `deckFormat` TEXT NOT NULL DEFAULT 'SINGLETON'")
                db.execSQL("UPDATE `decks` SET `deckFormat` = 'CONSTRUCTED' WHERE `isGeneral` = 1")
                db.execSQL("ALTER TABLE `deck_cards` ADD COLUMN `quantity` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `deck_cards` ADD COLUMN `zone` TEXT NOT NULL DEFAULT 'MAIN'")

                db.execSQL("DROP INDEX IF EXISTS `index_cards_setId`")
                db.execSQL("DROP INDEX IF EXISTS `index_cards_name`")
                db.execSQL("DROP INDEX IF EXISTS `index_cards_collectorNumber`")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_history` (
                        `cardId` TEXT NOT NULL,
                        `printing` TEXT NOT NULL,
                        `dayEpoch` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `marketPrice` REAL,
                        `lowPrice` REAL,
                        PRIMARY KEY(`cardId`, `printing`, `dayEpoch`),
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_history_dayEpoch` ON `price_history` (`dayEpoch`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `portfolio_snapshots` (
                        `dayEpoch` INTEGER NOT NULL,
                        `currency` TEXT NOT NULL,
                        `estimatedTotalValue` REAL NOT NULL,
                        `totalInvestedValue` REAL NOT NULL,
                        `totalCopies` INTEGER NOT NULL,
                        PRIMARY KEY(`dayEpoch`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watchlist_alerts` (
                        `cardId` TEXT NOT NULL,
                        `printing` TEXT NOT NULL,
                        `targetPrice` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL DEFAULT 1,
                        `lastTriggeredAt` INTEGER,
                        PRIMARY KEY(`cardId`, `printing`, `direction`),
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_cards` (
                        `cardId` TEXT NOT NULL,
                        `favoritedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cardId`),
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `primaryRegion` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_primaryRegion` ON `cards` (`primaryRegion`)")
                db.execSQL(
                    """
                    UPDATE `cards` SET `primaryRegion` = CASE
                        WHEN `tagsCsv` LIKE '%Shadow Isles%' THEN 'Shadow Isles'
                        WHEN `tagsCsv` LIKE '%Mount Targon%' THEN 'Mount Targon'
                        WHEN `tagsCsv` LIKE '%The Void%' THEN 'The Void'
                        WHEN `tagsCsv` LIKE '%Bandle City%' THEN 'Bandle City'
                        WHEN `tagsCsv` LIKE '%Bilgewater%' THEN 'Bilgewater'
                        WHEN `tagsCsv` LIKE '%Freljord%' THEN 'Freljord'
                        WHEN `tagsCsv` LIKE '%Demacia%' THEN 'Demacia'
                        WHEN `tagsCsv` LIKE '%Shurima%' THEN 'Shurima'
                        WHEN `tagsCsv` LIKE '%Piltover%' THEN 'Piltover'
                        WHEN `tagsCsv` LIKE '%Noxus%' THEN 'Noxus'
                        WHEN `tagsCsv` LIKE '%Ionia%' THEN 'Ionia'
                        WHEN `tagsCsv` LIKE '%Ixtal%' THEN 'Ixtal'
                        WHEN `tagsCsv` LIKE '%Zaun%' THEN 'Zaun'
                        ELSE NULL
                    END
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exhibitions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `coverCardId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exhibition_cards` (
                        `exhibitionId` TEXT NOT NULL,
                        `cardId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`exhibitionId`, `cardId`),
                        FOREIGN KEY(`exhibitionId`) REFERENCES `exhibitions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_exhibition_cards_exhibitionId_position` ON `exhibition_cards` (`exhibitionId`, `position`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_exhibition_cards_cardId` ON `exhibition_cards` (`cardId`)"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `owned_cards` ADD COLUMN `acquiredAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `owned_cards` SET `acquiredAt` = `updatedAt`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `card_journal` (
                        `cardId` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cardId`),
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): RiftboundDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                RiftboundDatabase::class.java,
                "riftbound_vault.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build()
    }
}
