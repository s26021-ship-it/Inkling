package com.project.inkling.data.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAddressTest {
    @Test
    fun onlyContentAddressesOfOtherApps_areAllowed() {
        assertTrue(isForeign("content", "com.android.externalstorage.documents"))
        assertTrue(isForeign("content", "com.unknown.provider"))
        assertTrue(isForeign("content", "10@com.android.externalstorage.documents"))

        assertFalse(isForeign("content", "com.project.inkling.sharecards"))
        assertFalse(isForeign("content", "0@com.project.inkling.sharecards"))
        assertFalse(isForeign("content", "0@1@com.project.inkling.sharecards"))
        assertFalse(isForeign("content", null))
        assertFalse(isForeign("content", ""))
        assertFalse(isForeign("file", ""))
        assertFalse(isForeign("android.resource", "com.other"))
        assertFalse(isForeign(null, null))
    }

    private fun isForeign(scheme: String?, authority: String?) =
        isForeignDocument(scheme, authority, ownPackage = "com.project.inkling") { found ->
            when (found) {
                "com.project.inkling.sharecards" -> "com.project.inkling"
                "com.android.externalstorage.documents" -> "com.android.externalstorage"
                else -> null
            }
        }
}
