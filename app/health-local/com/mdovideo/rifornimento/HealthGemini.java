package com.mdovideo.rifornimento;
import android.content.Context;
/** No cloud SDK or credentials in the default offline build. */
final class HealthGemini {
 static boolean available(Context context){return false;}
 static void ask(Context context,String report,HealthAiCallback callback){callback.result(null,"Gemini non configurato");}
}
