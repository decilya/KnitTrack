package com.knittrack.app.platform.payments
import com.knittrack.app.core.common.Result
/** Платежи и подписка. */
interface PaymentService {
    /** Готов ли платёжный клиент. */
    fun isReady(): Boolean
    /** Покупает подписку [productId]. */
    suspend fun purchaseSubscription(productId: String): Result<Unit>
    /** Активна ли подписка. */
    fun checkSubscriptionStatus(): Boolean
}
