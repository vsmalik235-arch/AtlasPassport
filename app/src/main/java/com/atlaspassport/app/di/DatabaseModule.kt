package com.atlaspassport.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.atlaspassport.app.data.local.AtlasDatabase
import com.atlaspassport.app.data.local.SeedDataProvider
import com.atlaspassport.app.data.local.dao.CachedRouteDao
import com.atlaspassport.app.data.local.dao.LocalPoiDao
import com.atlaspassport.app.data.local.dao.PassportStampDao
import com.atlaspassport.app.data.local.dao.TimelineEntryDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE passport_stamps ADD COLUMN photoPath TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideAtlasDatabase(
        @ApplicationContext context: Context,
        dbProvider: Provider<AtlasDatabase>
    ): AtlasDatabase {
        val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return Room.databaseBuilder(
            context,
            AtlasDatabase::class.java,
            "atlas_passport.db"
        )
            .addMigrations(MIGRATION_1_2)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedScope.launch {
                        val database = dbProvider.get()
                        val now = System.currentTimeMillis()
                        database.travelPlaceDao().upsertAll(SeedDataProvider.initialPlaces(now))
                        database.localPoiDao().upsertAll(SeedDataProvider.initialPois(now))
                        database.passportStampDao().upsert(SeedDataProvider.initialStamp(now))
                        database.timelineEntryDao().upsertAll(SeedDataProvider.initialTimelineEntries(now))
                    }
                }
            })
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideTravelPlaceDao(db: AtlasDatabase): TravelPlaceDao = db.travelPlaceDao()

    @Provides
    fun provideLocalPoiDao(db: AtlasDatabase): LocalPoiDao = db.localPoiDao()

    @Provides
    fun provideTimelineEntryDao(db: AtlasDatabase): TimelineEntryDao = db.timelineEntryDao()

    @Provides
    fun providePassportStampDao(db: AtlasDatabase): PassportStampDao = db.passportStampDao()

    @Provides
    fun provideCachedRouteDao(db: AtlasDatabase): CachedRouteDao = db.cachedRouteDao()
}
