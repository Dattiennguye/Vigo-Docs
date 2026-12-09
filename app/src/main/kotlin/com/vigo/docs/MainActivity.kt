package com.vigo.docs

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.animation.PathInterpolator
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.animation.doOnEnd
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vigo.docs.core.common.DevicePerformance
import com.vigo.docs.core.designsystem.LocalReducedMotion
import com.vigo.docs.core.designsystem.VigoTheme
import com.vigo.docs.domain.model.MotionPreference
import com.vigo.docs.navigation.VigoNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { viewModel.settings.value == null }

        val lowEnd = DevicePerformance.isLowEnd(this)
        val systemAnimOff = DevicePerformance.systemAnimationsOff(this)

        // Hiệu ứng mở app: icon phóng nhẹ rồi mờ đi, nền splash tan dần vào giao diện.
        if (!lowEnd && !systemAnimOff) {
            splash.setOnExitAnimationListener { provider ->
                try {
                    val root = provider.view
                    val icon: View = provider.iconView
                    val ease = PathInterpolator(0.2f, 0f, 0f, 1f)
                    AnimatorSet().apply {
                        playTogether(
                            ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 1.25f),
                            ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 1.25f),
                            ObjectAnimator.ofFloat(icon, View.ALPHA, 1f, 0f),
                            ObjectAnimator.ofFloat(root, View.ALPHA, 1f, 0f),
                        )
                        duration = 380L
                        interpolator = ease
                        doOnEnd { provider.remove() }
                        start()
                    }
                } catch (e: Exception) {
                    provider.remove()
                }
            }
        }

        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val importing by viewModel.importing.collectAsStateWithLifecycle()
            val s = settings
            if (s != null) {
                val reduced = when (s.motion) {
                    MotionPreference.FULL -> false
                    MotionPreference.REDUCED -> true
                    MotionPreference.AUTO -> lowEnd || systemAnimOff
                }
                CompositionLocalProvider(LocalReducedMotion provides reduced) {
                    VigoTheme(themeMode = s.theme) {
                        VigoNavHost(
                            showOnboarding = !s.onboardingDone,
                            openRequests = viewModel.openRequests,
                            importing = importing,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        viewModel.importExternal(uris)
    }
}
