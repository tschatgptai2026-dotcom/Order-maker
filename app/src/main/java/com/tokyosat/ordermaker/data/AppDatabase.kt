package com.tokyosat.ordermaker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CompanyEntity::class,
        ItemEntity::class,
        OrderEntity::class,
        OrderItemEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun companyDao(): CompanyDao
    abstract fun itemDao(): ItemDao
    abstract fun orderDao(): OrderDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Increment CATALOG_VERSION whenever Admin updates tokyosat_items.csv or
         * mahabub_items.csv and releases a new APK update. Existing phones will
         * automatically refresh their item catalog & prices on first launch after
         * updating the app, while preserving all saved order history.
         */
        const val CATALOG_VERSION = 1

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE orders ADD COLUMN salesmanId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE orders ADD COLUMN salesmanName TEXT NOT NULL DEFAULT ''")
            }
        }

        val DEFAULT_COMPANIES = listOf(
            CompanyEntity(
                id = CompanyIds.TOKYO_SAT,
                key = "tokyosat",
                nameEn = "TOKYO SAT L.L.C.",
                nameAr = "طوكيوسات (ش.ذ.م.م)",
                taglineEn = "IMPORTERS, EXPORTER OF SATELLITE SYSTEM & ELECTRONICS",
                taglineAr = "المستوردون والمصدرون لأنظمة الإلكترونيات",
                tel = "+971 4 2280271 / 2219249",
                telAr = "+٩٧١ ٤ ٢٢١٩٢٤٩ / ٢٢٨٠٢٧١",
                fax = "+971 4 2280291",
                faxAr = "+٩٧١ ٤ ٢٢٨٠٢٩١",
                poBox = "90812",
                shopNo = "11",
                addressLine1 = "Shaikh Musthafa Building",
                addressLine2 = "Al Nakheel Road, Dubai - U.A.E.",
                addressLine1Ar = "بناية شيخ مصطفى",
                addressLine2Ar = "شارع النخيل، دبي - ا.ع.م",
                email = "tokyosat2004@gmail.com",
                trn = "100260566300003",
                orderPrefix = "TS-",
                nextOrderSeq = 1
            ),
            CompanyEntity(
                id = CompanyIds.MAHABUB_PERFUMES,
                key = "mahabub",
                nameEn = "MOHAMMED MAHABUB PERFUMES L.L.C.",
                nameAr = "محمد محبوب للعطور ش.ذ.م.م",
                taglineEn = "",
                taglineAr = "",
                tel = "+971 4 2280271",
                telAr = "+٩٧١ ٤ ٢٢٨٠٢٧١",
                fax = "+971 4 2280291",
                faxAr = "+٩٧١ ٤ ٢٢٨٠٢٩١",
                poBox = "90812",
                shopNo = "07",
                addressLine1 = "Near Al Khayam Hotel",
                addressLine2 = "Gold Souq Area, Dubai, U.A.E.",
                addressLine1Ar = "قريب فندق الخيمة",
                addressLine2Ar = "منطقة سوق الذهب، دبي - ا.ع.م",
                email = "mmperfumesdubai@gmail.com",
                trn = "100256614700003",
                orderPrefix = "MP-",
                nextOrderSeq = 1
            )
        )

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "order_maker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
