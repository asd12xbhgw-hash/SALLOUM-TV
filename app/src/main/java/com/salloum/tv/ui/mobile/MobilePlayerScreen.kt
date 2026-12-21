package com.salloum.tv.ui.mobile

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.util.EventLogger
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.salloum.tv.data.Channel
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun FullScreenVideoScreen(
    channel: Channel,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val exoPlayer = remember(channel.streamUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory().apply {
            // Only send a custom UA when the playlist specifies one; a forced
            // browser UA gets 403 from servers like beIN's CDN (openresty).
            if (!channel.userAgent.isNullOrBlank()) {
                setUserAgent(channel.userAgent)
            }
            setAllowCrossProtocolRedirects(true)

            val headers = mutableMapOf<String, String>()
            if (!channel.referer.isNullOrBlank()) {
                headers["Referer"] = channel.referer
            }
            headers["Accept"] = "*/*"
            headers["Connection"] = "keep-alive"
            setDefaultRequestProperties(headers)
        }

        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                // Add Media3 Analytics EventLogger to diagnose decoding, rendering, network, and DRM errors in Logcat
                addAnalyticsListener(EventLogger())

                val mediaItemBuilder = MediaItem.Builder()
                    .setUri(Uri.parse(channel.streamUrl))

                // Explicitly set HLS MIME type when URL is .m3u8 or m3u
                if (channel.streamUrl.contains(".m3u8", ignoreCase = true) || channel.streamUrl.contains("m3u", ignoreCase = true)) {
                    mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                }

                setMediaItem(mediaItemBuilder.build())
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(channel.streamUrl) {
        onDispose {
            exoPlayer.release()
        }
    }

    // Auto-hide the top bar (name + share) after 5 seconds
    var showTopBar by remember(channel.streamUrl) { mutableStateOf(true) }
    LaunchedEffect(channel.streamUrl) {
        delay(5000)
        showTopBar = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video Player with proper sizing (RESIZE_MODE_FIT) covering screen
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Bar overlay with Back Button, Channel Name, and Share Button (auto-hides after 5s)
        AnimatedVisibility(
            visible = showTopBar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = channel.category,
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Share Button
            IconButton(
                onClick = {
                    val shareIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "شاهد قناة ${channel.name} بث مباشر عبر تطبيق SALLOUM TV!\nرابط البث: ${channel.streamUrl}"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة القناة عبر"))
                },
                modifier = Modifier
                    .size(42.dp)
                    .background(Color(0xFFE50914), shape = CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "مشاركة",
                    tint = Color.White
                )
            }
        }
        }
    }
}
