package com.goog.videocachepro

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyCacheServer
import com.goog.libcache.utils.MB
import com.goog.libdash.DashRequestFactory
import com.goog.libhls.HLSRequestFactory
import com.goog.libokhttp.OkHttpNetClient
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.ext.okhttp.OkHttpDataSource
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory
import com.google.android.exoplayer2.source.MediaSource
import com.google.android.exoplayer2.source.dash.DashMediaSource
import com.google.android.exoplayer2.ui.PlayerView
import com.google.android.exoplayer2.upstream.DataSource
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource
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
            // playDash("https://dash.akamaized.net/dash264/TestCasesIOP33/adapatationSetSwitching/5/manifest.mpd")
            playDash("https://dash.akamaized.net/dash264/TestCasesHD/2b/qualcomm/1/MultiResMPEG2.mpd")
        }

        findViewById<View>(R.id.perLoadBTN).setOnClickListener {
            val uri = "http://demo-videos.qnsdk.com/only-video-1080p-60fps.m4s".toUri()
            proxyCacheServer.preCacheSource(uri, 15 * MB)
        }

        findViewById<View>(R.id.stopBTN).setOnClickListener { stopPlay() }

        initPlayer()
        initProxy()

    }

    private lateinit var player: Player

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
        findViewById<PlayerView>(R.id.playerView).player=player

    }

    private lateinit var proxyCacheServer: ProxyCacheServer

    private fun initProxy() {
        ProxyCacheServer.init(applicationContext)

        val builder = ProxyCacheServer.Builder()
            .addProtocolFactory(HLSRequestFactory())
            .addProtocolFactory(DashRequestFactory())
        builder.netClient = OkHttpNetClient()
        proxyCacheServer = builder.build()
    }

    private fun stopPlay() {
        player.stop()
    }

    private fun play(url: String) {
        val proxyUrl = proxyCacheServer.getProxyUrl(url.toUri())
        val source = MediaItem.Builder()
            .setUri(proxyUrl)
            .build()
        player.setMediaItem(source)
        player.prepare()
        player.playWhenReady = true
    }

    private fun playDash(url: String) {
        val proxyUrl = proxyCacheServer.getProxyUrl(url.toUri())
        val source = MediaItem.Builder()
            .setUri(proxyUrl)
            .setUri(url)
            .build()

        val dataSourceFactory: DataSource.Factory = DefaultHttpDataSource.Factory()
        val mediaSource: MediaSource =
            DashMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))

        val player = ExoPlayer.Builder(this).build()
        player.setMediaItem(source)
        player.prepare()
        player.playWhenReady = true
    }
}