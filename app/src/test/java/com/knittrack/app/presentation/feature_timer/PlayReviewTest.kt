package com.knittrack.app.presentation.feature_timer

import android.app.Activity
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** Окно оценки видят только установившие из Google Play. */
@RunWith(RobolectricTestRunner::class)
class PlayReviewTest {

    private val activity = Robolectric.buildActivity(Activity::class.java).create().get()
    private val info = mockk<ReviewInfo>()
    private val reviews = mockk<ReviewManager> {
        every { requestReviewFlow() } returns Tasks.forResult(info)
        every { launchReviewFlow(any(), any()) } returns Tasks.forResult(null)
    }

    private fun requestFrom(store: String?) {
        shadowOf(activity.packageManager).setInstallSourceInfo(activity.packageName, store, store)
        requestPlayReview(activity, reviews)
        ShadowLooper.idleMainLooper()
    }

    /** Установили из Google Play — окно открывается. */
    @Test
    fun playUserSeesReview() {
        requestFrom("com.android.vending")

        verify(exactly = 1) { reviews.launchReviewFlow(activity, info) }
    }

    /** В RuStore и при ручной установке к Google не обращаемся. */
    @Test
    fun otherStoresAreNotAsked() {
        listOf("ru.vk.store", null).forEach(::requestFrom)

        verify(exactly = 0) { reviews.requestReviewFlow() }
    }

    /** Сервисов Google нет — ничего не происходит. */
    @Test
    fun missingPlayServicesAreIgnored() {
        every { reviews.requestReviewFlow() } returns Tasks.forException(IllegalStateException("no Play"))

        requestFrom("com.android.vending")

        verify(exactly = 0) { reviews.launchReviewFlow(any(), any()) }
    }
}
