package com.project.inkling.data.cover

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.serviceLoaderEnabled
import okhttp3.Call

/**
 * 표지를 그릴 때 쓰는 이미지 로더. 같은 캐시 폴더를 둘이 쓰면 안 되므로 프로세스에 하나만 둔다.
 *
 * 받는 곳과 크기는 [coverHttpClient]가 제한한다.
 */
internal object CoverImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { imageLoader ->
                instance = imageLoader
            }
        }
    }

    // 찾아본 책의 표지도 검색 기록이라 모든 기록을 지울 때 함께 비운다.
    fun clearCaches(context: Context) {
        val imageLoader = get(context)
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
    }

    private fun create(context: Context): ImageLoader {
        // 통신은 처음 받을 때 만든다. 화면을 그리는 동안 만들지 않는다.
        val callFactory = Call.Factory { request -> coverHttpClient.newCall(request) }
        return ImageLoader.Builder(context)
            .serviceLoaderEnabled(false)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { callFactory })) }
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, MEMORY_CACHE_PERCENT).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("cover_images"))
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .build()
    }

    private const val MEMORY_CACHE_PERCENT = 0.1
    private const val DISK_CACHE_BYTES = 30L * 1024 * 1024
}
