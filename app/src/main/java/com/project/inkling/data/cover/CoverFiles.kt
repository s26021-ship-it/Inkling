package com.project.inkling.data.cover

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/** 기기에 저장한 표지 파일. 한 작업자만 쓰고 지운다. */
internal interface CoverFiles {
    fun exists(fileName: String): Boolean

    // 새 이름으로 저장하고 그 이름을 돌려준다. 저장하지 못하면 null이다.
    fun save(image: ByteArray): String?

    fun list(): List<String>

    fun delete(fileName: String)
}

internal class DirectoryCoverFiles(private val directory: File) : CoverFiles {
    override fun exists(fileName: String): Boolean =
        coverFileIn(directory, fileName)?.isFile == true

    override fun save(image: ByteArray): String? {
        val fileName = "${UUID.randomUUID()}$COVER_EXTENSION"
        val partFile = File(directory, "$fileName$PART_EXTENSION")
        return try {
            directory.mkdirs()
            FileOutputStream(partFile).use { output ->
                output.write(image)
                output.fd.sync()
            }
            fileName.takeIf { partFile.renameTo(File(directory, fileName)) }
        } catch (_: IOException) {
            null
        } finally {
            // 이름을 바꿨으면 이미 없다.
            partFile.delete()
        }
    }

    override fun list(): List<String> = directory.list().orEmpty().toList()

    override fun delete(fileName: String) {
        // 폴더에서 읽은 이름만 지우고, 경로가 섞인 이름은 다루지 않는다.
        if (fileName in list()) File(directory, fileName).delete()
    }
}

// 자동 백업에 넣지 않는 폴더다. 복원한 뒤에는 coverUrl로 다시 받는다.
internal fun coverDirectory(context: Context): File = File(context.noBackupFilesDir, "covers")

// DB나 백업에서 온 이름이 다른 파일을 가리키지 않게 앱이 만든 형식일 때만 경로로 바꾼다.
internal fun coverFileIn(directory: File, fileName: String): File? =
    if (COVER_FILE_NAME.matches(fileName)) File(directory, fileName) else null

private const val COVER_EXTENSION = ".jpg"
private const val PART_EXTENSION = ".part"
private val COVER_FILE_NAME = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.jpg")
