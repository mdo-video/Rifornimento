package com.mdovideo.rifornimento

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.*
import org.json.JSONObject

/** Optional Firebase Developer API variant. No Gemini bearer key in the APK. */
object HealthGemini {
    private const val APP = "mdo-health"
    private const val MODEL = "gemini-3.5-flash-lite"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private fun config(context: Context): JSONObject? = try {
        context.assets.open("firebase-health.json").bufferedReader().use { JSONObject(it.readText()) }
    } catch (_: Exception) { null }
    @JvmStatic fun available(context: Context): Boolean = config(context) != null
    @Synchronized private fun app(context: Context): FirebaseApp {
        FirebaseApp.getApps(context).firstOrNull { it.name == APP }?.let { return it }
        val c = config(context) ?: error("No Firebase configuration")
        val opts = FirebaseOptions.Builder()
            .setApplicationId(c.getString("appId"))
            .setProjectId(c.getString("projectId"))
            .setApiKey(c.getString("firebaseClientKey"))
            .setGcmSenderId(c.getString("projectNumber"))
            .build()
        val instance = FirebaseApp.initializeApp(context.applicationContext, opts, APP)
        FirebaseAppCheck.getInstance(instance).installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        return instance
    }
    @JvmStatic fun ask(context: Context, report: String, callback: HealthAiCallback) {
        val ctx=context.applicationContext
        scope.launch {
            try {
                val result = withTimeout(45000L) {
                    val model = Firebase.ai(app = app(ctx), backend = GenerativeBackend.googleAI())
                        .generativeModel(MODEL, generationConfig = generationConfig {
                            temperature = 0.2f
                            maxOutputTokens = 700
                        })
                    model.generateContent(
                        "Rispondi in italiano. Interpreta esclusivamente le osservazioni OBD fornite, " +
                        "separa fatti da ipotesi e suggerisci controlli non invasivi. Non attestare la sicurezza del veicolo, " +
                        "non inventare DTC, non prescrivere interventi o modifiche della centralina. " +
                        "Ricorda che occorre una verifica professionale e che le spie e il manuale hanno priorità.\n\n" +
                        report.take(10000)
                    ).text
                }
                if(result.isNullOrBlank())callback.result(null,"Gemini non ha restituito un testo.")
                else callback.result(result,null)
            } catch (_: Exception) {
                callback.result(null,"Analisi non disponibile. Controlla rete, quota gratuita e configurazione Firebase/App Check. Nessun nuovo tentativo automatico.")
            }
        }
    }
}
