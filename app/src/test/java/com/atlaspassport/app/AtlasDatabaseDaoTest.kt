package com.atlaspassport.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.atlaspassport.app.data.local.AtlasDatabase
import com.atlaspassport.app.data.local.entity.CachedRouteEntity
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TimelineEntryEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.SpecialtyType
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.domain.model.UnlockSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class AtlasDatabaseDaoTest {

    private lateinit var db: AtlasDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AtlasDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun travelPlaceAndPendingSyncQueue_workCorrectly() = runTest {
        val onlinePlace = TravelPlaceEntity("p1", "Kyoto", "Japan", latitude = 35.0, longitude = 135.7, syncPending = false)
        val offlinePlace = TravelPlaceEntity("p2", "Cusco", "Peru", latitude = -13.5, longitude = -71.9, syncPending = true)
        db.travelPlaceDao().upsertAll(listOf(onlinePlace, offlinePlace))

        val pending = db.travelPlaceDao().getPendingSync()
        assertEquals(1, pending.size)
        assertEquals("Cusco", pending.first().name)

        db.travelPlaceDao().updateOfflinePack("p1", OfflinePackStatus.READY, 100, 99L)
        val updated = db.travelPlaceDao().getById("p1")
        assertNotNull(updated)
        assertEquals(OfflinePackStatus.READY, updated?.offlinePackStatus)
        assertEquals(99L, updated?.offlineRegionId)
    }

    @Test
    fun deletingPlace_cascadesPoisTimelineStampsAndRoutes() = runTest {
        val place = TravelPlaceEntity("p-del", "Reykjavik", "Iceland", latitude = 64.14, longitude = -21.94, status = PlaceStatus.VISITED)
        db.travelPlaceDao().upsert(place)
        db.localPoiDao().upsertAll(
            listOf(LocalPoiEntity("poi1", "p-del", PoiCategory.MONUMENT, "Hallgrimskirkja", 64.14, -21.92))
        )
        db.timelineEntryDao().upsert(
            TimelineEntryEntity("e1", "p-del", "Iceland", "Northern lights!", capturedAtEpochMs = 1000L)
        )
        db.passportStampDao().upsert(
            PassportStampEntity(
                id = "st1",
                placeId = "p-del",
                placeName = "Reykjavik",
                country = "Iceland",
                specialtyLabel = "Glacier & Peaks",
                specialtyType = SpecialtyType.MOUNTAIN,
                emblemResName = "ic_stamp_mountain",
                borderShape = StampBorderShape.OCTAGON,
                inkColorHex = "#1E4D5C",
                rotationDeg = 2.0f,
                arrivalDateText = "29 DEC 2026",
                unlockedVia = UnlockSource.GEOFENCE,
                unlockedAtEpochMs = 1000L
            )
        )
        db.cachedRouteDao().upsert(
            CachedRouteEntity("r1", "p-del", 64.0, -22.0, 64.14, -21.94, "driving", 15000.0, 900.0, "[]", true)
        )

        db.travelPlaceDao().deleteById("p-del")

        assertEquals(0, db.localPoiDao().countByPlace("p-del"))
        assertEquals(0, db.timelineEntryDao().observeByPlace("p-del").first().size)
        assertNull(db.passportStampDao().getByPlace("p-del"))
        assertNull(db.cachedRouteDao().getLatestForPlace("p-del", "driving"))
    }
}
