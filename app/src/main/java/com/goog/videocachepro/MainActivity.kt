package com.goog.videocachepro

import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.view.View
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.goog.libcache.ProxyCacheServer
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.utils.MB
import com.goog.libdash.DashRequestFactory
import com.goog.libm3u8.M3U8RequestFactory

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.normalBTN).setOnClickListener {
            //play("http://vjs.zencdn.net/v/oceans.mp4")
            play("http://demo-videos.qnsdk.com/only-video-1080p-60fps.m4s")
        }
        findViewById<View>(R.id.hlsBTN).setOnClickListener {
            play("http://devimages.apple.com/iphone/samples/bipbop/gear1/prog_index.m3u8")
        }

        findViewById<View>(R.id.dashBTN).setOnClickListener { play("https://living.video/MPD/test8.mpd") }

        findViewById<View>(R.id.perLoadBTN).setOnClickListener {
            val uri = Uri.parse("http://demo-videos.qnsdk.com/only-video-1080p-60fps.m4s")
            proxyCacheServer.preCacheSource(uri, 15 * MB)
        }

        findViewById<View>(R.id.stopBTN).setOnClickListener { stopPlay() }


        initPlayer()

        initProxy()
    }

    private lateinit var player: Player

    private fun initPlayer() {
        player = ExoPlayer.Builder(this).build()
        findViewById<PlayerView>(R.id.playerView).player = player
    }

    private lateinit var proxyCacheServer: ProxyCacheServer

    private fun initProxy() {
        ProxyCacheServer.init(applicationContext)
        proxyCacheServer = ProxyCacheServer.Builder()
            .addHandlerFactory(DashRequestFactory())
            .addHandlerFactory(M3U8RequestFactory())
            .build()
    }

    private fun stopPlay() {
        player.stop()
    }

    private fun play(url: String) {
        val proxyUrl = proxyCacheServer.getProxyUrl(Uri.parse(url))
        val source = MediaItem.Builder()
            .setUri(proxyUrl)
            .build()
        player.setMediaItem(source)
        player.prepare()
        player.playWhenReady = true
    }
}