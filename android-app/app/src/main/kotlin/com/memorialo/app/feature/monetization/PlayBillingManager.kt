package com.memorialo.app.feature.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BillingCatalog(
    val monthlyFormattedPrice: String? = null,
    val yearlyFormattedPrice: String? = null,
    val lifetimeFormattedPrice: String? = null,
)

class PlayBillingManager(
    context: Context,
    private val onVerifiedSubscription: suspend (basePlanId: String, purchaseToken: String) -> Unit,
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _proProductDetails = MutableStateFlow<ProductDetails?>(null)
    val proProductDetails: StateFlow<ProductDetails?> = _proProductDetails

    private val _lifetimeProductDetails = MutableStateFlow<ProductDetails?>(null)
    val lifetimeProductDetails: StateFlow<ProductDetails?> = _lifetimeProductDetails

    private val _catalog = MutableStateFlow(BillingCatalog())
    val catalog: StateFlow<BillingCatalog> = _catalog

    private var lastRequestedBasePlan: String = BASE_PLAN_YEARLY

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build(),
        )
        .build()

    fun connectAndQuery() {
        if (billingClient.isReady) {
            queryProducts()
            restorePurchases()
            return
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        queryProducts()
                        restorePurchases()
                    }
                }

                override fun onBillingServiceDisconnected() = Unit
            },
        )
    }

    private fun queryProducts() {
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID_PRO)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()
        billingClient.queryProductDetailsAsync(subsParams) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = detailsList.firstOrNull()
                _proProductDetails.value = details
                val offers = details?.subscriptionOfferDetails.orEmpty()
                val monthly = offers
                    .firstOrNull { it.basePlanId == BASE_PLAN_MONTHLY }
                    ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                val yearly = offers
                    .firstOrNull { it.basePlanId == BASE_PLAN_YEARLY }
                    ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
                _catalog.update {
                    it.copy(
                        monthlyFormattedPrice = monthly ?: it.monthlyFormattedPrice,
                        yearlyFormattedPrice = yearly ?: it.yearlyFormattedPrice,
                    )
                }
            }
        }

        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID_LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        billingClient.queryProductDetailsAsync(inAppParams) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = detailsList.firstOrNull()
                _lifetimeProductDetails.value = details
                val lifetimePrice = details?.oneTimePurchaseOfferDetails?.formattedPrice
                _catalog.update {
                    it.copy(lifetimeFormattedPrice = lifetimePrice ?: it.lifetimeFormattedPrice)
                }
            }
        }
    }

    fun launchPurchase(activity: Activity, basePlanId: String): Boolean {
        lastRequestedBasePlan = basePlanId
        if (basePlanId == BASE_PLAN_LIFETIME) {
            val details = _lifetimeProductDetails.value ?: return false
            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParams))
                .build()
            return billingClient.launchBillingFlow(activity, flowParams).responseCode ==
                BillingClient.BillingResponseCode.OK
        }

        val details = _proProductDetails.value ?: return false
        val offer = details.subscriptionOfferDetails?.firstOrNull { it.basePlanId == basePlanId }
            ?: details.subscriptionOfferDetails?.firstOrNull()
            ?: return false

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        return billingClient.launchBillingFlow(activity, flowParams).responseCode ==
            BillingClient.BillingResponseCode.OK
    }

    fun restorePurchases() {
        if (!billingClient.isReady) return
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handlePurchases(purchases)
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        purchases
            .filter {
                (it.products.contains(PRODUCT_ID_PRO) || it.products.contains(PRODUCT_ID_LIFETIME)) &&
                    it.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            .forEach { purchase ->
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) {}
                }
                val resolvedPlan = if (purchase.products.contains(PRODUCT_ID_LIFETIME)) {
                    BASE_PLAN_LIFETIME
                } else {
                    lastRequestedBasePlan
                }
                scope.launch {
                    onVerifiedSubscription(resolvedPlan, purchase.purchaseToken)
                }
            }
    }

    companion object {
        const val PRODUCT_ID_PRO = "memorialo_pro"
        const val PRODUCT_ID_LIFETIME = "memorialo_lifetime"
        const val BASE_PLAN_MONTHLY = "pro-monthly"      // $2.99 / mo
        const val BASE_PLAN_YEARLY = "pro-yearly-30off"  // $24.99 / yr (-30%)
        const val BASE_PLAN_LIFETIME = "pro-lifetime"    // $35.99 one-time
    }
}
