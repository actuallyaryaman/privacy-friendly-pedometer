package org.a4real.pedometer.home

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.a4real.pedometer.R
import org.a4real.pedometer.ui.AboutHost

class AboutView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr), AboutHost {

    private var binding by mutableStateOf<AboutHost.Binding?>(null)

    @Composable
    override fun Content() {
        binding?.let { current ->
            AboutContent(binding = current)
        }
    }

    override fun bindAbout(binding: AboutHost.Binding) {
        this.binding = binding
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutContent(binding: AboutHost.Binding) {
    val palette = homePalette()
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.privacyfriendlyappslogo),
            contentDescription = null,
        )
        Spacer(modifier = Modifier.height(15.dp))
        BasicText(
            text = stringResource(R.string.app_name_long),
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            ),
        )
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = stringResource(R.string.version_number),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            BasicText(
                text = binding.versionName.orEmpty(),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        BasicText(
            text = stringResource(R.string.about_author),
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            ),
        )
        Spacer(modifier = Modifier.height(5.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BasicText(
                text = stringResource(R.string.about_author_names),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            BasicText(
                text = stringResource(R.string.about_author_contributors),
                style = TextStyle(color = palette.ink, fontSize = 16.sp),
            )
        }
        Spacer(modifier = Modifier.height(30.dp))
        BasicText(
            text = stringResource(R.string.about_affiliation),
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        )
        Image(
            painter = painterResource(R.drawable.secuso_logo_black),
            contentDescription = null,
        )
        BasicText(
            text = stringResource(R.string.privacy_friendly),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            ),
        )
        AboutLinkText(
            textRes = R.string.about_third_party_libs,
            bold = false,
            palette = palette,
        )
        Spacer(modifier = Modifier.height(15.dp))
        BasicText(
            text = stringResource(R.string.more_info),
            modifier = Modifier.fillMaxWidth(),
            style = TextStyle(
                color = palette.ink,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            ),
        )
        AboutLinkText(
            textRes = R.string.url,
            bold = true,
            palette = palette,
        )
        AboutLinkText(
            textRes = R.string.github,
            bold = true,
            palette = palette,
        )
    }
}

@Composable
private fun AboutLinkText(
    @StringRes textRes: Int,
    bold: Boolean,
    palette: HomePalette,
) {
    val inkArgb = palette.ink.toArgb()
    AndroidView(
        factory = { context ->
            TextView(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                gravity = Gravity.CENTER_HORIZONTAL
                val verticalPadding = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    10f,
                    resources.displayMetrics,
                ).toInt()
                setPadding(0, verticalPadding, 0, verticalPadding)
                setTextColor(inkArgb)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                if (bold) {
                    setTypeface(null, Typeface.BOLD)
                }
                setText(context.getText(textRes))
                movementMethod = android.text.method.LinkMovementMethod.getInstance()
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}
