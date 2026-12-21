package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.player

import com.androidexpert35.audiophilemusicplayer.domain.model.common.LibraryResourceError
import com.tony.coreui.domain.resource.Resource
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistImagesFlowTest {

    @Test
    fun `given a multi-artist credit when photos resolve then the map fills one artist at a time`() = runTest {
        val photos = mapOf("Aria Lenz" to "https://img/aria", "Tomas Rehn" to "https://img/tomas")

        val emissions = artistImagesFor("Aria Lenz feat. Tomas Rehn") { artist ->
            Resource.Success(photos.getValue(artist))
        }.toList()

        assertEquals(
            listOf(
                emptyMap(),
                mapOf("Aria Lenz" to "https://img/aria"),
                photos,
            ),
            emissions,
        )
    }

    @Test
    fun `given failed or blank lookups when resolving then those artists are skipped`() = runTest {
        val emissions = artistImagesFor("Aria Lenz feat. Tomas Rehn") { artist ->
            if (artist == "Aria Lenz") Resource.Success(" ") else Resource.Error(LibraryResourceError.SCAN_FAILED)
        }.toList()

        assertEquals(listOf(emptyMap<String, String>()), emissions)
    }

    @Test
    fun `given a blank credit when resolving then only the empty map is emitted without lookups`() = runTest {
        var lookups = 0

        val emissions = artistImagesFor("  ") { lookups++; Resource.Success("x") }.toList()

        assertEquals(listOf(emptyMap<String, String>()), emissions)
        assertEquals(0, lookups)
    }
}
