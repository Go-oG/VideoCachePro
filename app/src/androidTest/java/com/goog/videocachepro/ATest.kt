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
        val uri=Uri.parse("http://www.baidu.com/1/2/3/4/../6/../7.txt")
        Log.w("TTTT", "TTTTT $uri")
    }

}