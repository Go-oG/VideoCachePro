package com.goog.libcache.components

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

class FileProvider : FileProvider() {

    companion object {

        fun fileToUri2(context: Context, file: File): Uri? {
            if (!file.exists() || file.isDirectory) {
                return null
            }

            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val authority: String = context.packageName + ".cacheProvider"
                getUriForFile(context, authority, file)
            } else {
                Uri.fromFile(file)
            }
        }

    }


}