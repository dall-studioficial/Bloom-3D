package com.dallstudio.wallpapers3d.pro

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.dallstudio.wallpapers3d.BuildConfig
import com.dallstudio.wallpapers3d.R
import com.dallstudio.wallpapers3d.model.ProPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProManager private constructor(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isProUnlocked = MutableStateFlow(prefs.getBoolean(KEY_IS_PRO, false))
    val isProUnlocked: StateFlow<Boolean> = _isProUnlocked.asStateFlow()

    private val _proPrice = MutableStateFlow<String?>("$1.49")
    val proPrice: StateFlow<String?> = _proPrice.asStateFlow()

    private val _userMessage = MutableSharedFlow<String>()
    val userMessage: SharedFlow<String> = _userMessage.asSharedFlow()

    private var billingClient: BillingClient? = null
    private var cachedProductDetails: ProductDetails? = null

    init {
        initBillingClient()
    }

    private fun initBillingClient() {
        try {
            val pendingParams = com.android.billingclient.api.PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()

            billingClient = BillingClient.newBuilder(appContext)
                .setListener(this)
                .enablePendingPurchases(pendingParams)
                .build()

            startBillingConnection()
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing BillingClient", e)
        }
    }

    private fun startBillingConnection() {
        val client = billingClient ?: return
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "Billing setup finished successfully")
                    queryProductDetails()
                    queryExistingPurchases()
                } else {
                    Log.w(TAG, "Billing setup failed with code: ${result.responseCode}")
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "Billing service disconnected")
            }
        })
    }

    private fun queryProductDetails() {
        val client = billingClient ?: return
        if (!client.isReady) return

        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(ProPolicy.PRODUCT_ID_PRO)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        client.queryProductDetailsAsync(params) { result, productDetailsResult ->
            val productDetailsList = productDetailsResult.productDetailsList
            if (result.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val details = productDetailsList[0]
                cachedProductDetails = details
                val price = details.oneTimePurchaseOfferDetails?.formattedPrice
                if (!price.isNullOrEmpty()) {
                    _proPrice.value = price
                }
                Log.d(TAG, "Pro product details loaded: price = $price")
            } else {
                Log.w(TAG, "Product details query returned code: ${result.responseCode}")
            }
        }
    }

    fun queryExistingPurchases() {
        val client = billingClient
        if (client == null || !client.isReady) {
            startBillingConnection()
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                var foundPro = false
                for (purchase in purchases) {
                    if (purchase.products.contains(ProPolicy.PRODUCT_ID_PRO) &&
                        purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                    ) {
                        foundPro = true
                        handlePurchase(purchase)
                    }
                }
                if (foundPro != _isProUnlocked.value) {
                    setProState(foundPro)
                }
            }
        }
    }

    fun launchPurchaseFlow(activity: Activity) {
        val client = billingClient
        val details = cachedProductDetails

        if (client != null && client.isReady && details != null) {
            val productDetailsParamsList = listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(details)
                    .build()
            )

            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(productDetailsParamsList)
                .build()

            client.launchBillingFlow(activity, flowParams)
        } else {
            // Re-connect billing if needed
            startBillingConnection()

            if (BuildConfig.DEBUG) {
                // Developer local debug simulation
                setProState(true)
                scope.launch {
                    _userMessage.emit(appContext.getString(R.string.msg_pro_debug_unlocked))
                }
            } else {
                scope.launch {
                    _userMessage.emit(appContext.getString(R.string.msg_pro_connecting_retry))
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && !purchases.isNullOrEmpty()) {
            for (purchase in purchases) {
                if (purchase.products.contains(ProPolicy.PRODUCT_ID_PRO)) {
                    handlePurchase(purchase)
                }
            }
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            Log.d(TAG, "User canceled purchase flow")
        } else {
            Log.w(TAG, "Purchase failed with code: ${result.responseCode}, msg: ${result.debugMessage}")
            scope.launch {
                _userMessage.emit(appContext.getString(R.string.msg_pro_purchase_failed, result.debugMessage))
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            setProState(true)
            if (!purchase.isAcknowledged) {
                val client = billingClient ?: return
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                client.acknowledgePurchase(ackParams) { result ->
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        Log.d(TAG, "Purchase acknowledged successfully")
                    }
                }
            }
            scope.launch {
                _userMessage.emit(appContext.getString(R.string.msg_pro_purchase_success))
            }
        }
    }

    fun restorePurchases() {
        val client = billingClient
        if (client == null || !client.isReady) {
            startBillingConnection()
            if (BuildConfig.DEBUG) {
                setProState(true)
                scope.launch {
                    _userMessage.emit(appContext.getString(R.string.msg_pro_debug_restored))
                }
            } else {
                scope.launch {
                    _userMessage.emit(appContext.getString(R.string.msg_pro_connecting))
                }
            }
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                var restored = false
                for (purchase in purchases) {
                    if (purchase.products.contains(ProPolicy.PRODUCT_ID_PRO) &&
                        purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                    ) {
                        handlePurchase(purchase)
                        restored = true
                    }
                }
                scope.launch {
                    if (restored) {
                        _userMessage.emit(appContext.getString(R.string.msg_pro_restore_success))
                    } else {
                        _userMessage.emit(appContext.getString(R.string.msg_pro_restore_none))
                    }
                }
            } else {
                scope.launch {
                    _userMessage.emit(appContext.getString(R.string.msg_pro_restore_error, result.debugMessage))
                }
            }
        }
    }

    fun setProState(unlocked: Boolean) {
        _isProUnlocked.value = unlocked
        prefs.edit().putBoolean(KEY_IS_PRO, unlocked).apply()
        if (!unlocked) {
            try {
                val currentConfig = com.dallstudio.wallpapers3d.model.SceneRepository.getConfig(appContext)
                if (ProPolicy.hasProFeatures(currentConfig)) {
                    val sanitized = ProPolicy.sanitizeForFreeUser(currentConfig)
                    com.dallstudio.wallpapers3d.model.SceneRepository.saveConfig(appContext, sanitized)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sanitizing config on PRO revocation", e)
            }
        }
    }

    companion object {
        private const val TAG = "ProManager"
        private const val PREFS_NAME = "bloom_pro_prefs"
        private const val KEY_IS_PRO = "key_is_pro_unlocked"

        @Volatile
        private var instance: ProManager? = null

        fun getInstance(context: Context): ProManager {
            return instance ?: synchronized(this) {
                instance ?: ProManager(context).also { instance = it }
            }
        }
    }
}
