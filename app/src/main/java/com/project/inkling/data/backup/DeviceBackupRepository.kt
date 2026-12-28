package com.project.inkling.data.backup

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

internal class DeviceBackupRepository(
    private val context: Context,
    private val backupRecords: BackupRecords,
    private val applicationScope: CoroutineScope,
) : BackupRepository {
    private val documents = context.contentResolver

    override suspend fun countBooks(): Int? =
        attempt("count", onFailure = null) { backupRecords.countBooks() }

    override suspend fun createBackup(documentUri: String): BackupCreateResult {
        return applicationScope
            .async(Dispatchers.IO) {
                val uri = documentUri.toUri()
                if (isAllowed(uri)) writeBackup(uri) else BackupCreateResult.FAILED
            }
            .await()
    }

    override suspend fun readBackup(documentUri: String): BackupReadResult =
        withContext(Dispatchers.IO) {
            val uri = documentUri.toUri()
            if (!isAllowed(uri)) return@withContext BackupReadResult.Failed
            attempt("read", onFailure = BackupReadResult.Failed) {
                // 제공자가 알려 준 크기는 틀릴 수 있어 읽으면서 센다.
                val bytes = documents.openInputStream(uri)
                    ?.use { input -> input.readNBytes(MAX_BACKUP_BYTES + 1) }
                when {
                    bytes == null -> BackupReadResult.Failed
                    bytes.size > MAX_BACKUP_BYTES -> BackupReadResult.TooLarge
                    else -> when (val decoded = BackupCodec.decode(bytes)) {
                        is DecodedBackup.Valid -> BackupReadResult.Ready(decoded.file)
                        DecodedBackup.NewerVersion -> BackupReadResult.NewerVersion
                        DecodedBackup.TooLarge -> BackupReadResult.TooLarge
                        DecodedBackup.Invalid -> BackupReadResult.Invalid
                    }
                }
            }
        }

    override suspend fun importBackup(file: BackupFile): ImportedCounts? =
        withContext(Dispatchers.IO) {
            attempt("import", onFailure = null) { backupRecords.merge(file) }
        }

    // 사용자가 이전 백업을 골랐을 수 있어, 쓸 내용이 다 준비된 뒤에만 파일을 연다.
    private suspend fun writeBackup(uri: Uri): BackupCreateResult {
        return when (val prepared = attempt("prepare", Prepared.Failed) { prepare() }) {
            is Prepared.NotReady -> {
                deleteIfEmpty(uri)
                prepared.reason
            }

            is Prepared.Ready -> {
                if (write(uri, prepared.bytes)) {
                    BackupCreateResult.CREATED
                } else {
                    BackupCreateResult.FAILED
                }
            }
        }
    }

    private suspend fun write(uri: Uri, bytes: ByteArray): Boolean {
        var isOpened = false
        val isWritten = attempt("write", onFailure = false) {
            // "w"는 제공자에 따라 앞 내용을 지우지 않아, 더 긴 이전 파일의 끝이 남을 수 있다.
            documents.openOutputStream(uri, "wt")?.use { output ->
                isOpened = true
                output.write(bytes)
                true
            } ?: false
        }
        when {
            isWritten -> Unit
            // 열면서 앞 내용은 이미 지워졌으므로 쓰다 만 파일을 남기지 않는다.
            isOpened -> delete(uri)
            else -> deleteIfEmpty(uri)
        }
        return isWritten
    }

    private suspend fun prepare(): Prepared {
        val file = backupRecords.read()
        if (file.books.isEmpty()) return Prepared.NotReady(BackupCreateResult.NO_RECORDS)
        // 넘칠 것이 분명하면 글 전체를 메모리에 한 번 더 만들지 않는다.
        if (file.hasTooManyRecords() || file.textBytes() > MAX_BACKUP_BYTES) {
            return Prepared.TooLarge
        }
        // 가져올 수 없는 파일을 만들지 않도록 같은 검사를 한다. 다시 해도 같으므로 다시 해 보라고 하지 않는다.
        val checkedFile = file.checkedOrNull() ?: return Prepared.TooLarge
        val bytes = BackupCodec.encode(checkedFile)
        return if (bytes.size > MAX_BACKUP_BYTES) Prepared.TooLarge else Prepared.Ready(bytes)
    }

    private suspend fun isAllowed(uri: Uri): Boolean = attempt("check address", onFailure = false) {
        isForeignDocument(uri.scheme, uri.authority, context.packageName) { authority ->
            context.packageManager
                .resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))
                ?.packageName
        }
    }

    private suspend fun deleteIfEmpty(uri: Uri) {
        val isEmpty = attempt("check empty", onFailure = false) {
            documents.openInputStream(uri)?.use { input -> input.read() == END_OF_FILE } ?: false
        }
        if (isEmpty) delete(uri)
    }

    // 지우기를 지원하지 않는 제공자도 있다.
    private suspend fun delete(uri: Uri) {
        attempt("delete", onFailure = false) { DocumentsContract.deleteDocument(documents, uri) }
    }

    // 문서 제공자는 다른 앱이라 IOException 말고도 여러 RuntimeException을 던진다.
    private suspend fun <T> attempt(step: String, onFailure: T, action: suspend () -> T): T {
        return try {
            action()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logBackupProblem(step, exception)
            onFailure
        }
    }

    private sealed interface Prepared {
        class Ready(val bytes: ByteArray) : Prepared

        class NotReady(val reason: BackupCreateResult) : Prepared

        companion object {
            val Failed = NotReady(BackupCreateResult.FAILED)
            val TooLarge = NotReady(BackupCreateResult.TOO_LARGE)
        }
    }

    private companion object {
        const val END_OF_FILE = -1
    }
}
