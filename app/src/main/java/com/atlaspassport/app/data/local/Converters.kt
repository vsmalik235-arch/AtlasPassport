package com.atlaspassport.app.data.local

import androidx.room.TypeConverter
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.domain.model.UnlockSource

class Converters {
    @TypeConverter
    fun fromPlaceStatus(value: PlaceStatus): String = value.name

    @TypeConverter
    fun toPlaceStatus(value: String): PlaceStatus = runCatching {
        PlaceStatus.valueOf(value)
    }.getOrDefault(PlaceStatus.PLANNED)

    @TypeConverter
    fun fromPoiCategory(value: PoiCategory): String = value.name

    @TypeConverter
    fun toPoiCategory(value: String): PoiCategory = runCatching {
        PoiCategory.valueOf(value)
    }.getOrDefault(PoiCategory.MONUMENT)

    @TypeConverter
    fun fromOfflinePackStatus(value: OfflinePackStatus): String = value.name

    @TypeConverter
    fun toOfflinePackStatus(value: String): OfflinePackStatus = runCatching {
        OfflinePackStatus.valueOf(value)
    }.getOrDefault(OfflinePackStatus.NONE)

    @TypeConverter
    fun fromSpecialtyType(value: SpecialtyType): String = value.name

    @TypeConverter
    fun toSpecialtyType(value: String): SpecialtyType = runCatching {
        SpecialtyType.valueOf(value)
    }.getOrDefault(SpecialtyType.COMPASS)

    @TypeConverter
    fun fromStampBorderShape(value: StampBorderShape): String = value.name

    @TypeConverter
    fun toStampBorderShape(value: String): StampBorderShape = runCatching {
        StampBorderShape.valueOf(value)
    }.getOrDefault(StampBorderShape.CIRCLE)

    @TypeConverter
    fun fromUnlockSource(value: UnlockSource): String = value.name

    @TypeConverter
    fun toUnlockSource(value: String): UnlockSource = runCatching {
        UnlockSource.valueOf(value)
    }.getOrDefault(UnlockSource.MANUAL)
}
