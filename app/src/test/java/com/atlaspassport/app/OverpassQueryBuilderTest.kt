package com.atlaspassport.app

import com.atlaspassport.app.data.remote.parser.OverpassQueryBuilder
import com.atlaspassport.app.domain.model.BoundingBox
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassQueryBuilderTest {

    @Test
    fun buildBoundingBoxQuery_containsAllSixCategoriesAndCoordinates() {
        val bbox = BoundingBox(south = 34.90, west = 135.65, north = 35.12, east = 135.89)
        val query = OverpassQueryBuilder.buildBoundingBoxQuery(bbox)

        assertTrue(query.contains("34.90000,135.65000,35.12000,135.89000"))
        assertTrue(query.contains("[\"shop\"]"))
        assertTrue(query.contains("[\"craft\"]"))
        assertTrue(query.contains("[\"office\"]"))
        assertTrue(query.contains("restaurant|cafe|fast_food"))
        assertTrue(query.contains("hotel|resort|motel"))
        assertTrue(query.contains("chalet|guest_house|hostel|alpine_hut|farm_stay"))
        assertTrue(query.contains("[\"building\"=\"farmhouse\"]"))
        assertTrue(query.contains("camp_site|caravan_site"))
        assertTrue(query.contains("monument|memorial|castle|ruins|archaeological_site"))
        assertTrue(query.contains("[\"tourism\"=\"attraction\"]"))
        assertTrue(query.contains("out center"))
    }

    @Test
    fun buildNameSearchQuery_escapesRegexAndUsesCaseInsensitiveMatch() {
        val bbox = BoundingBox(south = 16.5, west = 74.0, north = 16.9, east = 74.5)
        val query = OverpassQueryBuilder.buildNameSearchQuery("Patil (Farmhouse)", bbox)

        assertTrue(query.contains("16.50000,74.00000,16.90000,74.50000"))
        assertTrue(query.contains("""nwr["name"~"Patil \(Farmhouse\)",i]"""))
        assertTrue(query.contains("out center"))
    }
}
