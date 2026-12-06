package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.memory.MemoryCache
import com.example.data.local.LumaDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.LibraryRepository
import com.example.util.LumaCrashGuard

class LumaApplication : Application(), ImageLoaderFactory {

    lateinit var database: LumaDatabase
        private set

    lateinit var libraryRepository: LibraryRepository
        private set

    lateinit var preferencesRepository: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = LumaDatabase.getInstance(this)
        libraryRepository = LibraryRepository(this, database.lumaDao())
        preferencesRepository = PreferencesRepository(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    // Keep thumbnail RAM modest so 4K/HDR Media3 buffers never face OOM pressure
                    .maxSizePercent(0.18)
                    .build()
            }
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            LumaCrashGuard.safelyRun("trimImageCache") {
                Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        LumaCrashGuard.safelyRun("lowMemImageCache") {
            Coil.imageLoader(this).memoryCache?.clear()
        }
    }
}
