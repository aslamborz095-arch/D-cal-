package com.aslambek.decale

import android.app.Activity
import android.widget.Toast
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

/** Premium : abonnements mensuel / annuel + achat unique à vie (Google Play Billing 8). */
class BillingHelper(private val act: Activity, private val onPremium: (Boolean) -> Unit) : PurchasesUpdatedListener {

    private val subs = listOf(BuildConfig.SKU_MONTHLY, BuildConfig.SKU_ANNUAL)
    private val inapp = listOf(BuildConfig.SKU_LIFETIME)
    private val all = subs + inapp
    private val products = HashMap<String, ProductDetails>()
    private var ready = false

    private val client: BillingClient = BillingClient.newBuilder(act)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    fun start() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    ready = true
                    loadProducts()
                    refresh(showResult = false)
                }
            }
            override fun onBillingServiceDisconnected() { ready = false }
        })
    }

    private fun query(ids: List<String>, type: String) {
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            ids.map { QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(type).build() }
        ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                details.productDetailsList.forEach { products[it.productId] = it }
            }
        }
    }

    private fun loadProducts() {
        query(subs, BillingClient.ProductType.SUBS)
        query(inapp, BillingClient.ProductType.INAPP)
    }

    /** Relit les achats actifs (réinstallation, abonnement expiré, changement de téléphone). */
    fun refresh(showResult: Boolean) {
        if (!ready) {
            if (showResult) toast(act.getString(R.string.billing_unavailable))
            start(); return
        }
        var pending = 2
        var found = false
        val done = { f: Boolean ->
            synchronized(this) {
                found = found || f
                pending--
                if (pending == 0) {
                    if (Prefs.isPremium(act) != found) { Prefs.setPremium(act, found); onPremium(found) }
                    if (showResult && !found) act.runOnUiThread { toast("Aucun achat Premium trouvé sur ce compte.") }
                }
            }
        }
        for (type in listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP)) {
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { r, list ->
                done(r.responseCode == BillingClient.BillingResponseCode.OK && handle(list))
            }
        }
    }

    /** Prix affichés par Google Play (devise et format du pays de l'utilisateur). */
    fun prices(): String {
        val o = org.json.JSONObject()
        for ((id, d) in products) {
            val p = if (d.productType == BillingClient.ProductType.SUBS)
                d.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
            else d.oneTimePurchaseOfferDetails?.formattedPrice
            if (p != null) o.put(id, p)
        }
        return o.toString()
    }

    fun buy(sku: String) {
        val d = products[sku]
        if (!ready || d == null) {
            toast(act.getString(R.string.billing_unavailable))
            if (ready) loadProducts() else start()
            return
        }
        val b = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
        if (d.productType == BillingClient.ProductType.SUBS) {
            val offer = d.subscriptionOfferDetails?.maxByOrNull { it.pricingPhases.pricingPhaseList.size } ?: run { toast(act.getString(R.string.billing_unavailable)); return }
            b.setOfferToken(offer.offerToken)
        }
        client.launchBillingFlow(act, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(b.build())).build())
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null && handle(purchases)) {
            if (!Prefs.isPremium(act)) act.runOnUiThread { toast(act.getString(R.string.premium_ok)) }
            Prefs.setPremium(act, true)
            onPremium(true)
        }
    }

    private fun handle(purchases: List<Purchase>): Boolean {
        var found = false
        for (p in purchases) {
            if (p.products.any { it in all } && p.purchaseState == Purchase.PurchaseState.PURCHASED) {
                found = true
                if (!p.isAcknowledged) {
                    client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { }
                }
            }
        }
        return found
    }

    private fun toast(msg: String) = Toast.makeText(act, msg, Toast.LENGTH_LONG).show()

    fun end() = client.endConnection()
}
