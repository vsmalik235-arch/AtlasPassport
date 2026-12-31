package com.atlaspassport.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.atlaspassport.app.data.local.dao.CachedRouteDao
import com.atlaspassport.app.data.local.dao.LocalPoiDao
import com.atlaspassport.app.data.local.dao.PassportStampDao
import com.atlaspassport.app.data.local.dao.TimelineEntryDao
import com.atlaspassport.app.data.local.dao.TravelPlaceDao
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity

@Database(
    entities = [
        TravelPlaceEntity::class,
        LocalPoiEntity::class,
        TimelineEntryEntity::class,
        PassportStampEntity::class,
        CachedRouteEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun travelPlaceDao(): TravelPlaceDao
    abstract fun localPoiDao(): LocalPoiDao
    abstract fun timelineEntryDao(): TimelineEntryDao
    abstract fun passportStampDao(): PassportStampDao
    abstract fun cachedRouteDao(): CachedRouteDao
}
