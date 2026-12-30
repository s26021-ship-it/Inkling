package com.project.inkling.data.proxy

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager.PrepareIntegrityTokenRequest
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenProvider
import com.google.android.play.core.integrity.StandardIntegrityManager.StandardIntegrityTokenRequest
import java.security.SecureRandom
import java.util.Base64
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Play Integrity standard request. [ProxySession]이 한 번에 하나씩만 부른다.
 *
 * @param logProblem 오류 종류만 받는다.
 */
internal class PlayIntegrityProof(
    context: Context,
    private val cloudProjectNumber: Long,
    private val logProblem: (String) -> Unit = {},
) : SessionProof {
    private val manager by lazy { IntegrityManagerFactory.createStandard(context) }
    private var tokenProvider: StandardIntegrityTokenProvider? = null

    override suspend fun create(): Proof? {
        val provider = tokenProvider
            ?: manager.prepareIntegrityToken(
                PrepareIntegrityTokenRequest.builder()
                    .setCloudProjectNumber(cloudProjectNumber)
                    .build(),
            ).resultOrNull()?.also { tokenProvider = it }
            ?: return null
        val requestHash = newRequestHash()
        val token = provider.request(
            StandardIntegrityTokenRequest.builder().setRequestHash(requestHash).build(),
        ).resultOrNull()
        if (token == null) {
            // 준비해 둔 것이 낡았을 수 있어 다음에는 다시 준비한다.
            tokenProvider = null
            return null
        }
        return Proof.Integrity(token.token(), requestHash)
    }

    private fun newRequestHash(): String {
        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private suspend fun <T> Task<T>.resultOrNull(): T? = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (!task.isSuccessful) logProblem(task.exception?.javaClass?.simpleName.orEmpty())
            continuation.resume(if (task.isSuccessful) task.result else null)
        }
    }
}
