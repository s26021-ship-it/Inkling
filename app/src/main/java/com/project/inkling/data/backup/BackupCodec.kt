package com.project.inkling.data.backup

import java.nio.charset.CharacterCodingException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 만들기와 가져오기가 함께 쓰는 파일 크기의 상한이다. */
internal const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

internal sealed interface DecodedBackup {
    data class Valid(val file: BackupFile) : DecodedBackup

    data object NewerVersion : DecodedBackup

    data object TooLarge : DecodedBackup

    data object Invalid : DecodedBackup
}

internal object BackupCodec {
    const val FORMAT = "inkling-backup"
    const val VERSION = 1

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(file: BackupFile): ByteArray = json.encodeToString(file).encodeToByteArray()

    // 새 버전은 본문의 모양이 다를 수 있어 형식 이름과 버전만 먼저 읽는다.
    fun decode(bytes: ByteArray): DecodedBackup {
        return try {
            val content = bytes.decodeToString(throwOnInvalidSequence = true)
            val header = json.decodeFromString<BackupHeader>(content)
            when {
                header.format != FORMAT || header.version < 1 -> DecodedBackup.Invalid
                header.version > VERSION -> DecodedBackup.NewerVersion
                else -> check(json.decodeFromString<BackupFile>(content))
            }
        } catch (_: CharacterCodingException) {
            DecodedBackup.Invalid
        } catch (_: IllegalArgumentException) {
            // 예외 글에 파일 내용이 들어 있어 밖으로 넘기지 않는다.
            DecodedBackup.Invalid
        }
    }

    private fun check(file: BackupFile): DecodedBackup {
        if (file.hasTooManyRecords()) return DecodedBackup.TooLarge
        return file.checkedOrNull()?.let(DecodedBackup::Valid) ?: DecodedBackup.Invalid
    }

    @Serializable
    private data class BackupHeader(
        val format: String,
        val version: Int,
    )
}
