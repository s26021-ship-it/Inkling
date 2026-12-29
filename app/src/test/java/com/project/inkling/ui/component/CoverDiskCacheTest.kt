package com.project.inkling.ui.component

import coil3.request.CachePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverDiskCacheTest {
    @Test
    fun onlyKakaoThumbnails_stayOffTheDiskCache() {
        assertEquals(
            CachePolicy.DISABLED,
            diskCachePolicyFor("https://search1.kakaocdn.net/thumb/?fname=a"),
        )
        assertEquals(CachePolicy.ENABLED, diskCachePolicyFor("https://www.nl.go.kr/a.jpg"))
        assertEquals(CachePolicy.ENABLED, diskCachePolicyFor(null))
    }
}
