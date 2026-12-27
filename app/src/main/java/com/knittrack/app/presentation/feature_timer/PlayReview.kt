package com.knittrack.app.presentation.feature_timer

import android.app.Activity
import android.content.Context
import android.os.Build
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import timber.log.Timber

/**
 * Просит Google Play показать окно оценки. Показывать ли его, решает Play.
 *
 * Приложение из другого магазина или без сервисов Google ничего не показывает.
 */
internal fun requestPlayReview(
    activity: Activity,
    reviews: ReviewManager = ReviewManagerFactory.create(activity)
) {
    if (activity.installer() != PLAY_STORE) return
    reviews.requestReviewFlow().addOnCompleteListener { request ->
        if (request.isSuccessful) {
            reviews.launchReviewFlow(activity, request.result)
        } else {
            Timber.i(request.exception, "Окно оценки недоступно")
        }
    }
}

/** Магазин, из которого установлено приложение; null — установлено вручную. */
private fun Context.installer(): String? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        packageManager.getInstallSourceInfo(packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION") // Замена есть только с Android 11.
        packageManager.getInstallerPackageName(packageName)
    }

private const val PLAY_STORE = "com.android.vending"
