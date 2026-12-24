package com.github.korurg.unit.feature.search.mapper

import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.mapper.toJackettSearchFailure
import com.github.korurg.feature.search.mapper.toTmdbSearchFailure
import com.github.korurg.shared.error.JackettAllUnavailableException
import com.github.korurg.shared.error.JackettNotConfiguredException
import com.github.korurg.shared.error.TmdbUnreachableException
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFailureMapperTest {

    @Test
    fun `jackett failures keep their search reason`() {
        assertEquals(
            SearchFailure.NOT_CONFIGURED,
            JackettNotConfiguredException().toJackettSearchFailure(),
        )
        assertEquals(
            SearchFailure.UNAVAILABLE,
            JackettAllUnavailableException().toJackettSearchFailure(),
        )
        assertEquals(
            SearchFailure.FAILED,
            IllegalStateException("unexpected").toJackettSearchFailure(),
        )
    }

    @Test
    fun `tmdb failures keep their search reason`() {
        assertEquals(
            SearchFailure.UNREACHABLE,
            TmdbUnreachableException().toTmdbSearchFailure(),
        )
        assertEquals(
            SearchFailure.FAILED,
            IllegalStateException("unexpected").toTmdbSearchFailure(),
        )
    }
}
