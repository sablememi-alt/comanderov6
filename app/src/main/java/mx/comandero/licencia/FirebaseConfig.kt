package mx.comandero.licencia

/**
 * ⚠️ PEGA AQUÍ LOS DATOS DE TU PROYECTO DE FIREBASE
 *
 * Consola de Firebase → ⚙️ Configuración del proyecto → General → «Tus apps» → app Android
 * (paquete mx.comandero.mrtienda). Los valores están en el archivo google-services.json:
 *   apiKey        = client[0].api_key[0].current_key
 *   applicationId = client[0].client_info.mobilesdk_app_id     (ej. 1:123456789:android:abc123…)
 *   projectId     = project_info.project_id
 *
 * No son secretos: la seguridad la dan las reglas de Firestore (firestore.rules).
 * Mientras estén vacíos, la app funciona SIN control de licencias (modo desarrollo).
 */
object FirebaseConfig {
    const val API_KEY = "AIzaSyALRQX24NjKspaVX5_wUtMZ1RLyVK26JDo"
    const val APPLICATION_ID = "1:804402579307:android:f82c9bb79fe2a10530ae2e"
    const val PROJECT_ID = "comanderomr"

    val configurado: Boolean get() = API_KEY.isNotBlank() && APPLICATION_ID.isNotBlank() && PROJECT_ID.isNotBlank()
}
