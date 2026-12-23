package top.moneoo.secondavita

import android.content.res.Configuration
import android.animation.ValueAnimator
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

object EdgeToEdge {

    fun apply(activity: AppCompatActivity) {
        val contentView = activity.findViewById<View>(android.R.id.content)
        if (contentView !is ViewGroup || contentView.childCount == 0) return
        val rootView = contentView.getChildAt(0)

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val safeInsets = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val basePadding = (v.getTag(R.id.tag_insets_applied) as? IntArray)
                ?: intArrayOf(v.paddingLeft, v.paddingTop, v.paddingRight, v.paddingBottom).also {
                    v.setTag(R.id.tag_insets_applied, it)
                }
            v.setPadding(
                basePadding[0] + safeInsets.left,
                basePadding[1] + safeInsets.top,
                basePadding[2] + safeInsets.right,
                basePadding[3] + safeInsets.bottom
            )
            insets
        }
        if (rootView.getTag(R.id.tag_enter_motion_applied) == null) {
            rootView.setTag(R.id.tag_enter_motion_applied, true)
            rootView.post {
                if (!ValueAnimator.areAnimatorsEnabled()) return@post
                rootView.alpha = 0f
                rootView.translationY = 12f * activity.resources.displayMetrics.density
                rootView.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(300)
                    .setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
                    .start()
            }
        }
        ViewCompat.requestApplyInsets(rootView)
    }

    fun applyStatusBarIcons(activity: AppCompatActivity) {
        val isNight = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        WindowInsetsControllerCompat(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = !isNight
            isAppearanceLightNavigationBars = !isNight
        }
    }
}
