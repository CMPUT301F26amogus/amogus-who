package com.example.code.model

import Model
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests the fixed list of campsite tags [14.h]
 */
class CampsiteTagsTest {

    @Test
    fun getAllTagsGivesEveryTagInOrder() {
        assertEquals(
            listOf(
                "toilet", "shower", "fishing", "gas", "electric",
                "campfires", "hiking", "trails", "wildlife", "wifi",
            ),
            Model().getAllTags(),
        )
    }

    @Test
    fun tagsHaveNoDuplicates() {
        assertEquals(Campsite.ALL_TAGS.size, Campsite.ALL_TAGS.distinct().size)
    }

    @Test
    fun tagsAreAlreadyClean() {
        // so a tag picked from the list is saved exactly as it is shown
        assertEquals(Campsite.ALL_TAGS, Campsite.cleanTags(Campsite.ALL_TAGS))
    }
}
