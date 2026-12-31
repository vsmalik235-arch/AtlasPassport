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
        assertTrue(query.contains("restaurant|cafe|fast_food"))
        assertTrue(query.contains("[\"tourism\"=\"hotel\"]"))
        assertTrue(query.contains("chalet|guest_house|hostel|alpine_hut"))
        assertTrue(query.contains("camp_site|caravan_site"))
        assertTrue(query.contains("monument|memorial|castle|ruins|archaeological_site"))
        assertTrue(query.contains("[\"tourism\"=\"attraction\"]"))
        assertTrue(query.contains("out center"))
    }
}
