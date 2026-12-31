package com.atlaspassport.app.data.local

import com.atlaspassport.app.core.common.DateFormatters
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

object SeedDataProvider {
    const val KYOTO_ID = "seed-kyoto-jp"
    const val ZERMATT_ID = "seed-zermatt-ch"
    const val JAIPUR_ID = "seed-jaipur-in"
    private const val DAY_MS = 86_400_000L

    fun initialPlaces(nowMs: Long = System.currentTimeMillis()): List<TravelPlaceEntity> = listOf(
        TravelPlaceEntity(
            id = KYOTO_ID,
            name = "Kyoto",
            country = "Japan",
            region = "Kansai",
            latitude = 35.0116,
            longitude = 135.7681,
            status = PlaceStatus.VISITED,
            notes = "Walk Fushimi Inari before 7am and stop at Uji tea houses along the Kamo River.",
            guidelinesTitle = "Kyoto Travel Guide",
            guidelinesSummary = "Kyoto is Japan's cultural heartland, celebrated for classical Buddhist temples, wooden machiya townhouses, tranquil bamboo groves, kaiseki dining, and ceremonial Uji matcha tea. Navigate efficiently by bus and subway using IC cards, respect quiet zones in Gion, and explore Arashiyama early in the morning.",
            wikivoyageUrl = "https://en.wikivoyage.org/wiki/Kyoto",
            detectedSpecialty = "Matcha & Kaiseki",
            specialtyType = SpecialtyType.TEA_COFFEE,
            visitedAtEpochMs = nowMs - 4 * DAY_MS,
            offlinePackStatus = OfflinePackStatus.READY,
            offlineProgress = 100,
            poiCount = 6,
            syncPending = false,
            lastSyncedAtEpochMs = nowMs - 4 * DAY_MS,
            createdAtEpochMs = nowMs - 10 * DAY_MS
        ),
        TravelPlaceEntity(
            id = ZERMATT_ID,
            name = "Zermatt",
            country = "Switzerland",
            region = "Valais",
            latitude = 46.0207,
            longitude = 7.7491,
            status = PlaceStatus.CURRENT_TRAVEL,
            notes = "Car-free alpine village beneath the Matterhorn. Download offline trails and Gornergrat ridge map.",
            guidelinesTitle = "Zermatt Travel Guide",
            guidelinesSummary = "Zermatt is a car-free mountain resort in the Swiss Alps framed by the iconic Matterhorn peak. Known for alpine lodges, fondue, glaciers, high-altitude hiking trails, and the historic Gornergrat cogwheel railway. Pack layered clothing as ridge weather changes rapidly.",
            wikivoyageUrl = "https://en.wikivoyage.org/wiki/Zermatt",
            detectedSpecialty = "Alpine Peaks & Fondue",
            specialtyType = SpecialtyType.MOUNTAIN,
            offlinePackStatus = OfflinePackStatus.NONE,
            offlineProgress = 0,
            poiCount = 6,
            syncPending = false,
            lastSyncedAtEpochMs = nowMs - DAY_MS,
            createdAtEpochMs = nowMs - 5 * DAY_MS
        ),
        TravelPlaceEntity(
            id = JAIPUR_ID,
            name = "Jaipur",
            country = "India",
            region = "Rajasthan",
            latitude = 26.9124,
            longitude = 75.7873,
            status = PlaceStatus.PLANNED,
            notes = "Pink City fortresses, block-print textile bazaars, and rooftop sunset chai.",
            guidelinesTitle = "Jaipur Travel Guide",
            guidelinesSummary = "Jaipur, the Pink City of Rajasthan, forms part of India's Golden Triangle. Highlights include Amber Fort, Hawa Mahal's honeycomb facade, Jantar Mantar astronomical observatory, vibrant Johari Bazaar gemstones, hand block-printed textiles, and traditional Rajasthani dal baati churma.",
            wikivoyageUrl = "https://en.wikivoyage.org/wiki/Jaipur",
            detectedSpecialty = "Pink City Architecture",
            specialtyType = SpecialtyType.ARCHITECTURE,
            offlinePackStatus = OfflinePackStatus.NONE,
            offlineProgress = 0,
            poiCount = 3,
            syncPending = false,
            lastSyncedAtEpochMs = nowMs - 2 * DAY_MS,
            createdAtEpochMs = nowMs - 2 * DAY_MS
        )
    )

    fun initialPois(nowMs: Long = System.currentTimeMillis()): List<LocalPoiEntity> = listOf(
        // Kyoto POIs (all 6 categories)
        LocalPoiEntity("seed_kyoto_monument", KYOTO_ID, PoiCategory.MONUMENT, "Kiyomizu-dera Temple", 34.9949, 135.7850, "Higashiyama Ward, Kyoto", openingHours = "06:00-18:00", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_kyoto_restaurant", KYOTO_ID, PoiCategory.RESTAURANT, "Nishiki Ramen & Tea Bar", 35.0050, 135.7649, "Nakagyo Ward, Kyoto", cuisine = "japanese;ramen;matcha", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_kyoto_shop", KYOTO_ID, PoiCategory.SHOP, "Ippodo Tea Co.", 35.0138, 135.7676, "Teramachi Street, Kyoto", openingHours = "10:00-18:00", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_kyoto_hotel", KYOTO_ID, PoiCategory.HOTEL, "Hoshinoya Kyoto", 35.0135, 135.6725, "Arashiyama, Kyoto", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_kyoto_lodge", KYOTO_ID, PoiCategory.LODGE, "Gion Machiya Guest House", 35.0037, 135.7756, "Gion, Kyoto", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_kyoto_camp", KYOTO_ID, PoiCategory.CAMP, "Kasagi Riverside Camp", 34.7568, 135.9369, "Southern Kyoto Prefecture", fetchedAtEpochMs = nowMs),
        // Zermatt POIs (all 6 categories)
        LocalPoiEntity("seed_zermatt_monument", ZERMATT_ID, PoiCategory.MONUMENT, "Matterhorn Viewpoint (Kirchbrücke)", 46.0176, 7.7465, "Kirchstrasse, Zermatt", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_zermatt_restaurant", ZERMATT_ID, PoiCategory.RESTAURANT, "Walliserkanne Alpine Kitchen", 46.0216, 7.7484, "Bahnhofstrasse 30, Zermatt", cuisine = "swiss;fondue", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_zermatt_shop", ZERMATT_ID, PoiCategory.SHOP, "Bayard Mountaineering Shop", 46.0235, 7.7478, "Bahnhofplatz, Zermatt", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_zermatt_hotel", ZERMATT_ID, PoiCategory.HOTEL, "Grand Hotel Zermatterhof", 46.0205, 7.7477, "Bahnhofstrasse 55, Zermatt", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_zermatt_lodge", ZERMATT_ID, PoiCategory.LODGE, "Hörnli Alpine Hut", 45.9818, 7.6770, "Matterhorn East Ridge", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_zermatt_camp", ZERMATT_ID, PoiCategory.CAMP, "Camping Matterhorn Täsch", 46.0664, 7.7758, "Täsch Valley", fetchedAtEpochMs = nowMs),
        // Jaipur starter POIs
        LocalPoiEntity("seed_jaipur_monument", JAIPUR_ID, PoiCategory.MONUMENT, "Hawa Mahal", 26.9239, 75.8267, "Badi Choupad, Jaipur", openingHours = "09:00-17:00", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_jaipur_shop", JAIPUR_ID, PoiCategory.SHOP, "Johari Bazaar Artisans", 26.9212, 75.8256, "Johari Bazaar, Jaipur", fetchedAtEpochMs = nowMs),
        LocalPoiEntity("seed_jaipur_restaurant", JAIPUR_ID, PoiCategory.RESTAURANT, "Laxmi Mishtan Bhandar", 26.9203, 75.8260, "Old City, Jaipur", cuisine = "rajasthani;indian", fetchedAtEpochMs = nowMs)
    )

    fun initialStamp(nowMs: Long = System.currentTimeMillis()): PassportStampEntity {
        val unlockedAt = nowMs - 4 * DAY_MS
        return PassportStampEntity(
            id = "stamp-seed-kyoto",
            placeId = KYOTO_ID,
            placeName = "Kyoto",
            country = "Japan",
            specialtyLabel = "Matcha & Kaiseki",
            specialtyType = SpecialtyType.TEA_COFFEE,
            emblemResName = SpecialtyType.TEA_COFFEE.emblemResName,
            borderShape = StampBorderShape.SCALLOP,
            inkColorHex = "#6B4423",
            rotationDeg = -4.5f,
            arrivalDateText = DateFormatters.formatStampDate(unlockedAt),
            unlockedVia = UnlockSource.SEED,
            unlockedAtEpochMs = unlockedAt
        )
    }

    fun initialTimelineEntries(nowMs: Long = System.currentTimeMillis()): List<TimelineEntryEntity> = listOf(
        TimelineEntryEntity(
            id = "timeline-seed-kyoto-visit",
            placeId = KYOTO_ID,
            tripLabel = "Autumn in Japan",
            caption = "Arrived in Kyoto! Unlocked the Matcha & Kaiseki passport stamp near Kamo River after exploring Nishiki Market.",
            photoPathsJson = "[]",
            capturedAtEpochMs = nowMs - 4 * DAY_MS,
            latitude = 35.0116,
            longitude = 135.7681,
            isVisitEvent = true,
            stampId = "stamp-seed-kyoto",
            createdAtEpochMs = nowMs - 4 * DAY_MS
        ),
        TimelineEntryEntity(
            id = "timeline-seed-zermatt-plan",
            placeId = ZERMATT_ID,
            tripLabel = "Swiss Alps Expedition",
            caption = "Set Zermatt as Current Travel — ready to cache the 12 km Matterhorn valley map pack, alpine huts, and fondue spots offline.",
            photoPathsJson = "[]",
            capturedAtEpochMs = nowMs - DAY_MS,
            latitude = 46.0207,
            longitude = 7.7491,
            isVisitEvent = false,
            stampId = null,
            createdAtEpochMs = nowMs - DAY_MS
        )
    )
}
