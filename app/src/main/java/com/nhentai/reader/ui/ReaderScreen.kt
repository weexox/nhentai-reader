package com.nhentai.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nhentai.reader.api.Api
import com.nhentai.reader.api.GalleryDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(galleryId: Int, onBack: () -> Unit) {
    var detail by remember { mutableStateOf<GalleryDetail?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(galleryId, reloadKey) {
        loading = true
        error = null
        try {
            detail = Api.gallery(galleryId)
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            error = e.message ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val d = detail
        when {
            loading && d == null -> CircularProgressIndicator(
                Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
            d == null -> Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    error ?: "加载失败",
                    color = Color(0xFFB9B9C3),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { reloadKey++ }) { Text("重试") }
            }
            else -> {
                val pagerState = rememberPagerState(pageCount = { d.pages.size })
                var zoomed by remember { mutableStateOf(false) }
                var sliderPos by remember { mutableStateOf<Float?>(null) }
                // 每次手动刷新都换一个图片请求代次，让当前页及相邻页重新取图。
                var imageReloadKey by remember { mutableIntStateOf(0) }
                val scope = rememberCoroutineScope()
                LaunchedEffect(pagerState.currentPage) { zoomed = false }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = !zoomed,
                    beyondViewportPageCount = 1
                ) { page ->
                    val info = d.pages[page]
                    ZoomablePage(
                        url = Api.imageUrl(info.path, galleryId + page),
                        refreshKey = imageReloadKey,
                        resetKey = page to imageReloadKey,
                        onZoomChanged = { z ->
                            if (page == pagerState.currentPage) zoomed = z
                        }
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${pagerState.currentPage + 1} / ${d.pages.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            zoomed = false
                            imageReloadKey++
                        }
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "刷新页面",
                            tint = Color.White
                        )
                    }
                }
                if (d.pages.size > 1) {
                    val shownPage = sliderPos ?: pagerState.currentPage.toFloat()
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${shownPage.roundToInt() + 1} / ${d.pages.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Slider(
                                value = shownPage,
                                onValueChange = { sliderPos = it },
                                onValueChangeFinished = {
                                    val target = (sliderPos ?: pagerState.currentPage.toFloat())
                                        .roundToInt().coerceIn(0, d.pages.size - 1)
                                    sliderPos = null
                                    scope.launch { pagerState.scrollToPage(target) }
                                },
                                valueRange = 0f..(d.pages.size - 1).toFloat(),
                                modifier = Modifier.weight(1f).padding(start = 12.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class PageImageState { LOADING, SUCCESS, ERROR }

@Composable
private fun ZoomablePage(
    url: String,
    refreshKey: Int,
    resetKey: Any?,
    onZoomChanged: (Boolean) -> Unit,
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var imageState by remember(url, refreshKey) { mutableStateOf(PageImageState.LOADING) }
    val context = LocalContext.current
    // 保留正常的磁盘缓存，但每一代使用独立的内存键；刷新时旧请求失效，
    // 失败或卡住的页面会重新发起请求，已经缓存成功的相邻页仍可快速显示。
    val imageRequest = remember(context, url, refreshKey) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey("nh-reader:$url:reload:$refreshKey")
            .build()
    }

    LaunchedEffect(resetKey) {
        scale = 1f
        offset = Offset.Zero
        onZoomChanged(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                        onZoomChanged(scale > 1f)
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        if (scale > 1f || pressedCount > 1) {
                            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (newScale <= 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                val maxX = boxSize.width * (newScale - 1f) / 2f
                                val maxY = boxSize.height * (newScale - 1f) / 2f
                                scale = newScale
                                offset = Offset(
                                    (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                    (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                )
                            }
                            onZoomChanged(scale > 1f)
                            event.changes.forEach { if (it.pressed) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            onLoading = { imageState = PageImageState.LOADING },
            onSuccess = { imageState = PageImageState.SUCCESS },
            onError = { imageState = PageImageState.ERROR },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
        when (imageState) {
            PageImageState.LOADING -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(32.dp),
                color = Color.White.copy(alpha = 0.8f),
                strokeWidth = 3.dp
            )
            PageImageState.ERROR -> Column(
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "这一页加载失败",
                    color = Color(0xFFB9B9C3),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "点右上角刷新按钮重试",
                    color = Color(0xFF8E8E98),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
            PageImageState.SUCCESS -> Unit
        }
    }
}
