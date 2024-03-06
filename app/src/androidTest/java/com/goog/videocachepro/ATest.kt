package com.goog.videocachepro

import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ATest {

    @Test
    fun testUri(){
        val uri=Uri.parse("rtsp://admin:12345@192.168.1.210:554/Streaming/Channels/101")
        Log.w("TT",uri.scheme?:"")
        Log.w("TT",uri.authority?:"")
        Log.w("TT",uri.path?:"")
    }

}