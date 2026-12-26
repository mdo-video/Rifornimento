package com.mdovideo.rifornimento

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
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
    private const val PREFS = "health_firebase_config"
    private const val KEY = "client"
    private fun config(context: Context): JSONObject? {
        val imported = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (imported != null) return try { JSONObject(imported) } catch (_: Exception) { null }
        return try { context.assets.open("firebase-health.json").bufferedReader().use { JSONObject(it.readText()) } }
        catch (_: Exception) { null }
    }
    @JvmStatic fun available(context: Context): Boolean = config(context) != null
    @JvmStatic fun importConfig(context: Context, uri: Uri): String? {
        try {
            val bytes = ByteArrayOutputStream()
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(4096)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(bytes.size() + n <= 131072)
                    bytes.write(buffer, 0, n)
                }
            } ?: error("No file")
            val root = JSONObject(bytes.toString("UTF-8"))
            require(!root.has("private_key"))
            val project = root.getJSONObject("project_info")
            val clients = root.getJSONArray("client")
            val client = (0 until clients.length()).map { clients.getJSONObject(it) }.firstOrNull {
                it.getJSONObject("client_info").optJSONObject("android_client_info")?.optString("package_name") == context.packageName
            } ?: return "Il file non contiene l'app Android com.mdovideo.rifornimento."
            val normalized = JSONObject()
                .put("appId", client.getJSONObject("client_info").getString("mobilesdk_app_id"))
                .put("projectId", project.getString("project_id"))
                .put("projectNumber", project.getString("project_number"))
                .put("firebaseClientKey", client.getJSONArray("api_key").getJSONObject(0).getString("current_key"))
            require(listOf("appId","projectId","projectNumber","firebaseClientKey").all { normalized.getString(it).isNotBlank() })
            require(normalized.getString("appId").startsWith("1:"+normalized.getString("projectNumber")+":android:"))
            if (!context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY,normalized.toString()).commit())
                return "Impossibile salvare la configurazione."
            return null
        } catch (_: Exception) { return "File non valido. Seleziona google-services.json scaricato da Firebase." }
    }
    @JvmStatic fun clearConfig(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }
    @Synchronized private fun app(context: Context): FirebaseApp {
        val c = config(context) ?: error("No Firebase configuration")
        val opts = FirebaseOptions.Builder()
            .setApplicationId(c.getString("appId"))
            .setProjectId(c.getString("projectId"))
            .setApiKey(c.getString("firebaseClientKey"))
            .setGcmSenderId(c.getString("projectNumber"))
            .build()
        FirebaseApp.getApps(context).firstOrNull { it.name == APP }?.let {
            if (it.options == opts) return it
            it.delete()
        }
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
