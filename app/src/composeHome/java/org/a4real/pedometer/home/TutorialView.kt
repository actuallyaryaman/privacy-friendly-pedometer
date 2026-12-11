package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.TutorialHost

class TutorialView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), TutorialHost {

    private var binding by mutableStateOf<TutorialHost.Binding?>(null)
    private var requestedPage by mutableStateOf<Int?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            TutorialContent(
                binding = current,
                requestedPage = requestedPage,
                onRequestedPageConsumed = { requestedPage = null },
            )
        }
    }

    override fun bindTutorial(binding: TutorialHost.Binding) {
        this.binding = binding
    }

    override fun showPage(page: Int) {
        requestedPage = page
    }
}

private data class TutorialPalette(
    val accent: Color,
    val surface: Color,
)

@Composable
private fun tutorialPalette(): TutorialPalette {
    return TutorialPalette(
        accent = colorResource(R.color.shell_toolbar_moss),
        surface = colorResource(R.color.shell_toolbar_background),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TutorialContent(
    binding: TutorialHost.Binding,
    requestedPage: Int?,
    onRequestedPageConsumed: () -> Unit,
) {
    val palette = tutorialPalette()
    val pageCount = binding.slideLayoutRes.size
    val pagerState = rememberPagerState { pageCount }
    val coroutineScope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val isLastPage = pageCount > 0 && currentPage == pageCount - 1
    LaunchedEffect(currentPage) {
        if (isLastPage) {
            binding.actions.onSensorsSlideShown()
        }
    }
    LaunchedEffect(requestedPage) {
        val target = requestedPage
        if (target != null && target in 0 until pageCount) {
            pagerState.scrollToPage(target)
            onRequestedPageConsumed()
        }
    }
    val nextLabel = stringResource(if (isLastPage) R.string.okay else R.string.next)
    val skipLabel = stringResource(if (isLastPage) R.string.action_settings else R.string.skip)
    val pageDescription = stringResource(R.string.tutorial_page_indicator, currentPage + 1, pageCount)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.accent),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            TutorialSlidePage(page = page, binding = binding, palette = palette)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.surface.copy(alpha = 0.5f)),
        )
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 8.dp)
                .semantics(mergeDescendants = true) { contentDescription = pageDescription },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { index ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == currentPage) palette.surface
                            else palette.surface.copy(alpha = 0.45f),
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TutorialButton(
                label = skipLabel,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (isLastPage) binding.actions.onPreferencesClicked()
                    else binding.actions.onHomeClicked()
                },
            )
            TutorialButton(
                label = nextLabel,
                palette = palette,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (isLastPage) {
                        binding.actions.onHomeClicked()
                    } else {
                        coroutineScope.launch { pagerState.animateScrollToPage(currentPage + 1) }
                    }
                },
            )
        }
    }
}

@Composable
private fun TutorialButton(
    label: String,
    palette: TutorialPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                color = palette.surface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
private fun TutorialSlidePage(
    page: Int,
    binding: TutorialHost.Binding,
    palette: TutorialPalette,
) {
    val scrollState = rememberScrollState()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .verticalScroll(scrollState)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (page) {
                0 -> {
                    TutorialSlideTitle(textRes = R.string.welcome, palette = palette)
                    TutorialSlideImage()
                    TutorialSlideDesc(textRes = R.string.welcome_text, topMargin = 10.dp, palette = palette)
                }
                1 -> {
                    TutorialSlideImage()
                    TutorialSlideTitle(textRes = R.string.slide_2_title, palette = palette)
                    TutorialSlideDesc(textRes = R.string.slide_2_desc, topMargin = 10.dp, palette = palette)
                    TutorialSlideDesc(textRes = R.string.slide_2_desc_two, topMargin = 20.dp, palette = palette)
                    TutorialSlideDesc(textRes = R.string.slide_2_desc_three, topMargin = 20.dp, palette = palette)
                }
                2 -> {
                    TutorialSlideTitle(textRes = R.string.slide_3_title, palette = palette)
                    TutorialSlideImage()
                    TutorialSlideDesc(textRes = R.string.slide_3_desc, topMargin = 20.dp, palette = palette)
                }
                3 -> {
                    TutorialSlideTitle(textRes = R.string.slide_4_title, palette = palette)
                    TutorialSlideImage()
                    TutorialSlideDesc(textRes = R.string.slide_4_desc, topMargin = 20.dp, palette = palette)
                }
                else -> {
                    TutorialSlideTitle(textRes = R.string.slide_5_title, palette = palette)
                    TutorialSlideImage()
                    TutorialSlideDesc(textRes = R.string.slide_5_desc, topMargin = 20.dp, palette = palette)
                    BasicText(
                        text = binding.sensorText.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 30.dp),
                        style = TextStyle(
                            color = palette.surface,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                    TutorialSlideDesc(textRes = R.string.slide_5_desc2, topMargin = 10.dp, palette = palette)
                    TutorialSlideDesc(textRes = R.string.slide_5_desc_two, topMargin = 20.dp, palette = palette)
                }
            }
        }
    }
}

@Composable
private fun TutorialSlideTitle(textRes: Int, palette: TutorialPalette) {
    BasicText(
        text = stringResource(textRes),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        style = TextStyle(
            color = palette.surface,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        ),
    )
}

@Composable
private fun TutorialSlideImage() {
    Image(
        painter = painterResource(R.mipmap.splash_icon),
        contentDescription = null,
        modifier = Modifier.size(120.dp),
    )
}

@Composable
private fun TutorialSlideDesc(textRes: Int, topMargin: androidx.compose.ui.unit.Dp, palette: TutorialPalette) {
    Spacer(modifier = Modifier.height(topMargin))
    BasicText(
        text = stringResource(textRes),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp),
        style = TextStyle(
            color = palette.surface,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        ),
    )
}
