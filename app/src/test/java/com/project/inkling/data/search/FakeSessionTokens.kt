package com.project.inkling.data.search

import com.project.inkling.data.proxy.SessionTokens

/** [first]를 주다가 거절되면 [renewed]를 준다. */
internal class FakeSessionTokens(
    private val first: String?,
    private val renewed: String?,
) : SessionTokens {
    val rejected = mutableListOf<String?>()

    override suspend fun token(): String? = if (rejected.isEmpty()) first else renewed

    override suspend fun renew(rejectedToken: String?): String? {
        rejected += rejectedToken
        return renewed
    }
}
