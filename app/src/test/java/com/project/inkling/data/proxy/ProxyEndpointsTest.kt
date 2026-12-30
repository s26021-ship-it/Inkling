package com.project.inkling.data.proxy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyEndpointsTest {
    @Test
    fun everyAddress_isBuiltFromTheBase() {
        listOf("https://proxy.example/base", "https://proxy.example/base/?a=1#b").forEach { base ->
            val endpoints = checkNotNull(ProxyEndpoints.of(base))

            assertEquals(
                listOf("session", "library", "cover", "terms", "privacy")
                    .map { "https://proxy.example/base/$it" },
                with(endpoints) { listOf(session, library, cover, terms, privacy) }
                    .map { it.toString() },
            )
        }
    }

    @Test
    fun blankOrBrokenAddress_givesNothing() {
        listOf("", "  ", "proxy.example", "ftp://proxy.example").forEach {
            assertNull(it, ProxyEndpoints.of(it))
        }
    }
}
