package com.expensetracker.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.expensetracker.data.local.entity.NotificationLogEntity
import com.expensetracker.data.local.entity.TransactionEntity
import com.expensetracker.data.repository.NotificationLogRepository
import com.expensetracker.data.repository.TransactionRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ExpenseNotificationListener : NotificationListenerService() {

    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var categoryInferenceEngine: CategoryInferenceEngine
    @Inject lateinit var notificationLogRepository: NotificationLogRepository

    private lateinit var serviceScope: CoroutineScope

    /** Parsers keyed by the package name they handle. */
    private val parsers: Map<String, BankNotificationParser> = mapOf(
        PACKAGE_BBVA      to BbvaNotificationParser(),
        PACKAGE_HEY_BANCO to HeyBancoNotificationParser()
    )

    override fun onCreate() {
        super.onCreate()
        serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString() ?: ""
        val body  = extras.getCharSequence("android.text")?.toString()  ?: ""
        val pkg   = sbn.packageName ?: ""
        val ts    = sbn.postTime

        serviceScope.launch {
            val parser = parsers[pkg]

            if (parser == null) {
                // Log non-bank notifications only if they look financial (avoid spam from every app)
                if (BANK_PACKAGES.contains(pkg).not()) {
                    // Skip entirely — we only care about known bank packages + unknowns for debugging
                    // But we DO log any package that contains "banco", "bank", "bbva", "hey" so
                    // the user can discover the correct package name.
                    val lowerPkg = pkg.lowercase()
                    if (BANK_KEYWORDS.none { lowerPkg.contains(it) }) return@launch
                }
                notificationLogRepository.log(
                    NotificationLogEntity(
                        timestamp   = ts,
                        packageName = pkg,
                        title       = title,
                        body        = body,
                        status      = "IGNORED",
                        detail      = "Paquete no registrado como banco"
                    )
                )
                return@launch
            }

            // Known bank package → attempt parse
            val parsed = try {
                parser.parse(title, body)
            } catch (e: Exception) {
                notificationLogRepository.log(
                    NotificationLogEntity(
                        timestamp   = ts,
                        packageName = pkg,
                        title       = title,
                        body        = body,
                        status      = "ERROR",
                        detail      = e.message ?: e.javaClass.simpleName
                    )
                )
                return@launch
            }

            if (parsed == null) {
                notificationLogRepository.log(
                    NotificationLogEntity(
                        timestamp   = ts,
                        packageName = pkg,
                        title       = title,
                        body        = body,
                        status      = "NO_MATCH",
                        detail      = "El texto no coincidió con el patrón del banco"
                    )
                )
                return@launch
            }

            // Successfully parsed → save transaction
            try {
                val categoryId = categoryInferenceEngine.infer(parsed.merchant)
                val entity = TransactionEntity(
                    amount              = parsed.amount,
                    merchant            = parsed.merchant,
                    bankSource          = parsed.bankSource,
                    categoryId          = categoryId,
                    timestamp           = ts,
                    rawNotificationText = parsed.rawText
                )
                transactionRepository.insert(entity)
                notificationLogRepository.log(
                    NotificationLogEntity(
                        timestamp   = ts,
                        packageName = pkg,
                        title       = title,
                        body        = body,
                        status      = "SAVED",
                        detail      = "${parsed.merchant} — $${parsed.amount}"
                    )
                )
            } catch (e: Exception) {
                notificationLogRepository.log(
                    NotificationLogEntity(
                        timestamp   = ts,
                        packageName = pkg,
                        title       = title,
                        body        = body,
                        status      = "ERROR",
                        detail      = "Al guardar: ${e.message ?: e.javaClass.simpleName}"
                    )
                )
            }
        }
    }

    companion object {
        const val PACKAGE_BBVA      = "com.bancomer.mbanking"
        const val PACKAGE_HEY_BANCO = "com.banregio.hey"

        private val BANK_PACKAGES = setOf(PACKAGE_BBVA, PACKAGE_HEY_BANCO)

        /** Keywords to detect potential bank apps not yet in the allow-list. */
        private val BANK_KEYWORDS = listOf("banco", "bank", "bbva", "hey", "banregio", "banamex",
            "santander", "hsbc", "scotiabank", "inbursa", "citibanamex")
    }
}
