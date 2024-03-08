package com.goog.videocachepro

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSourceFactory
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.PlayerView
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyCacheServer
import com.goog.libcache.utils.MB
import com.goog.libdash.DashRequestFactory
import com.goog.libhls.HLSRequestFactory
import com.goog.libokhttp.OkHttpNetClient
import okhttp3.OkHttpClient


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

        findViewById<View>(R.id.dashBTN).setOnClickListener {
           //playDash("https://living.video/MPD/test8.mpd")
            playDash("http://dash.akamaized.net/dash264/TestCases/1a/qualcomm/1/MultiRate.mpd")
        }

        findViewById<View>(R.id.perLoadBTN).setOnClickListener {
            val uri = Uri.parse("http://demo-videos.qnsdk.com/only-video-1080p-60fps.m4s")
            proxyCacheServer.preCacheSource(uri, 15 * MB)
        }

        findViewById<View>(R.id.stopBTN).setOnClickListener { stopPlay() }

        initPlayer()
        initProxy()

        MimeTypes.APPLICATION_M3U8
    }

    private lateinit var player: Player

    @OptIn(UnstableApi::class)
    private fun initPlayer() {
        val client = OkHttpClient.Builder()
            .addNetworkInterceptor(NetIntercept())
            .build()

        val factory = OkHttpDataSource.Factory(client)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                super.onMediaItemTransition(mediaItem, reason)
                PLogger.i("onMediaItemTransition() ${mediaItem?.localConfiguration?.uri}.")
            }
        })

        findViewById<PlayerView>(R.id.playerView).player = player
    }

    private lateinit var proxyCacheServer: ProxyCacheServer

    private fun initProxy() {
        ProxyCacheServer.init(applicationContext)

        val builder = ProxyCacheServer.Builder()
            .addHandlerFactory(HLSRequestFactory())
            .addHandlerFactory(DashRequestFactory())
        builder.netClient = OkHttpNetClient()
        proxyCacheServer = builder.build()
    }

    private fun stopPlay() {
        player.stop()
    }

    private fun play(url: String) {
        val proxyUrl = proxyCacheServer.getProxyUrl(Uri.parse(url))
        val source = MediaItem.Builder()
           // .setUri(proxyUrl)
            .setUri(url)
            .build()
        player.setMediaItem(source)
        player.prepare()
        player.playWhenReady = true
    }

    @OptIn(UnstableApi::class) private fun playDash(url: String) {
//        val proxyUrl = proxyCacheServer.getProxyUrl(Uri.parse(url))
//        val source = MediaItem.Builder()
//            // .setUri(proxyUrl)
//            .setUri(url)
//            .build()


        val dataSourceFactory: DataSource.Factory = DefaultHttpDataSource.Factory()
        val mediaSource: MediaSource =
            DashMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))
        val player = ExoPlayer.Builder(this).build()
        player.setMediaSource(mediaSource)
        player.prepare()
        player.playWhenReady = true
    }
}