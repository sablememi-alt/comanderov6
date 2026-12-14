package mx.comandero.licencia

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/** Datos para mostrar en la pantalla de licencia. */
data class InfoLicencia(
    val codigo: String = "",
    val cliente: String = "",
    val plan: String = "",
    val venceMs: Long = 0,
    val idDispositivo: String = "",
    val contacto: String = "",
    val diasPrueba: Int = 15,
    val pruebaDisponible: Boolean = true,
    val enLinea: Boolean = false,
)

/**
 * Control de licencias en tiempo real con Firebase (Auth anónima + Firestore).
 * Si el administrador suspende, renueva o bloquea desde el panel, la tableta se entera en segundos.
 * Sin internet sigue funcionando con el último estado conocido hasta «diasSinConexion».
 */
class LicenciaManager(private val ctx: Context, private val scope: CoroutineScope) {

    private val _estado = MutableStateFlow<EstadoLicencia>(EstadoLicencia.Verificando)
    val estado: StateFlow<EstadoLicencia> = _estado.asStateFlow()
    private val _info = MutableStateFlow(InfoLicencia())
    val info: StateFlow<InfoLicencia> = _info.asStateFlow()

    private val prefs = ctx.getSharedPreferences("licencia", Context.MODE_PRIVATE)
    private var cache = leerCache()
    private var diasPrueba = prefs.getInt("diasPrueba", 15)
    private var pruebaInicioMs = prefs.getLong("pruebaInicioMs", 0)

    // Hora confiable: hora del servidor + tiempo transcurrido desde que se midió (no cambia con el reloj)
    private var horaServidorMs = 0L
    private var elapsedAlMedir = 0L

    private var db: FirebaseFirestore? = null
    private var auth: FirebaseAuth? = null
    private var regLic: ListenerRegistration? = null
    private var regDisp: ListenerRegistration? = null
    private var regPrueba: ListenerRegistration? = null
    private var regConfig: ListenerRegistration? = null

    @SuppressLint("HardwareIds")
    val idDispositivo: String = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID)
        ?.takeIf { it.isNotBlank() }
        ?: prefs.getString("idLocal", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("idLocal", it).apply() }

    val activo: Boolean get() = FirebaseConfig.configurado

    fun iniciar() {
        if (!FirebaseConfig.configurado) {
            // Modo desarrollo: sin Firebase configurado no se bloquea nada
            _estado.value = EstadoLicencia.Activa(9999, "PERMANENTE", "Modo desarrollo")
            return
        }
        val app = FirebaseApp.getApps(ctx).firstOrNull() ?: FirebaseApp.initializeApp(
            ctx,
            FirebaseOptions.Builder()
                .setApiKey(FirebaseConfig.API_KEY)
                .setApplicationId(FirebaseConfig.APPLICATION_ID)
                .setProjectId(FirebaseConfig.PROJECT_ID)
                .build(),
        )
        db = FirebaseFirestore.getInstance(app)
        auth = FirebaseAuth.getInstance(app)
        _info.update { it.copy(idDispositivo = idDispositivo, codigo = cache.codigo) }
        reevaluar()
        scope.launch { conectar() }
        // El tiempo pasa aunque no lleguen cambios: se reevalúa cada minuto y se guarda la hora vista
        scope.launch { while (true) { delay(60_000); reevaluar() } }
        // Sincroniza la hora con el servidor y registra «última conexión» cada 3 horas
        scope.launch { while (true) { delay(3 * 3_600_000L); runCatching { sincronizar() } } }
    }

    fun reintentar() { if (activo) scope.launch { conectar() } }

    // ------------------------------------------------------------------ conexión
    private suspend fun asegurarSesion(): String {
        val a = auth ?: error("Firebase no inicializado")
        return a.currentUser?.uid ?: a.signInAnonymously().await().user?.uid ?: error("No se pudo iniciar sesión en Firebase")
    }

    private suspend fun conectar() {
        try {
            asegurarSesion()
            sincronizar()
            escucharConfig()
            escucharPrueba()
            if (cache.codigo.isNotBlank()) escucharLicencia(cache.codigo)
            _info.update { it.copy(enLinea = true) }
        } catch (e: Exception) {
            _info.update { it.copy(enLinea = false) }
            reevaluar()   // sin internet: se usa el último estado conocido
        }
    }

    /** Pide la hora al servidor (escribiendo un serverTimestamp) y actualiza «última conexión». */
    private suspend fun sincronizar() {
        val d = db ?: return
        val uid = asegurarSesion()
        val ref = d.collection("horas").document(uid)
        ref.set(mapOf("t" to FieldValue.serverTimestamp(), "dispositivo" to idDispositivo)).await()
        val t = ref.get(Source.SERVER).await().getTimestamp("t")?.toDate()?.time ?: return
        horaServidorMs = t
        elapsedAlMedir = SystemClock.elapsedRealtime()
        cache = cache.copy(ultimaHoraServidorMs = t)
        guardarCache()
        if (cache.codigo.isNotBlank()) runCatching {
            d.collection("licencias").document(cache.codigo).collection("dispositivos").document(idDispositivo)
                .set(mapOf("ultimaConexion" to FieldValue.serverTimestamp(), "version" to version()), SetOptions.merge()).await()
        }
        reevaluar()
    }

    private fun horaConfiable(): Long {
        if (horaServidorMs > 0) return horaServidorMs + (SystemClock.elapsedRealtime() - elapsedAlMedir)
        // Sin hora del servidor en este encendido: nunca antes de la última hora vista (evita atrasar el reloj)
        return maxOf(System.currentTimeMillis(), cache.ultimaHoraServidorMs, prefs.getLong("ultimaHoraVista", 0))
    }

    private fun escucharConfig() {
        val d = db ?: return
        regConfig?.remove()
        regConfig = d.collection("config").document("general").addSnapshotListener { s, _ ->
            if (s == null || !s.exists()) return@addSnapshotListener
            diasPrueba = (s.getLong("diasPrueba") ?: 15L).toInt()
            prefs.edit().putInt("diasPrueba", diasPrueba).apply()
            _info.update { it.copy(contacto = s.getString("contacto") ?: "", diasPrueba = diasPrueba) }
            recalcularPrueba()
        }
    }

    private fun escucharPrueba() {
        val d = db ?: return
        regPrueba?.remove()
        regPrueba = d.collection("pruebas").document(idDispositivo).addSnapshotListener { s, _ ->
            if (s == null) return@addSnapshotListener
            if (s.exists()) {
                pruebaInicioMs = s.getTimestamp("inicio")?.toDate()?.time ?: pruebaInicioMs
                prefs.edit().putLong("pruebaInicioMs", pruebaInicioMs).apply()
                _info.update { it.copy(pruebaDisponible = false) }
            } else if (!s.metadata.isFromCache) _info.update { it.copy(pruebaDisponible = true) }
            recalcularPrueba()
        }
    }

    private fun recalcularPrueba() {
        cache = cache.copy(pruebaVenceMs = if (pruebaInicioMs > 0) pruebaInicioMs + diasPrueba * ReglasLicencia.DIA else 0)
        guardarCache(); reevaluar()
    }

    private fun escucharLicencia(codigo: String) {
        val d = db ?: return
        regLic?.remove(); regDisp?.remove()
        val ref = d.collection("licencias").document(codigo)
        regLic = ref.addSnapshotListener { s, e ->
            if (e != null) { errorFirestore(e); return@addSnapshotListener }
            if (s == null) return@addSnapshotListener
            if (!s.exists()) {
                // Borrada por el administrador
                if (!s.metadata.isFromCache) { cache = cache.copy(licencia = null, codigo = ""); guardarCache() }
            } else {
                val lic = leerLicencia(codigo, s)
                cache = cache.copy(licencia = lic)
                if (!s.metadata.isFromCache) cache = cache.copy(ultimaHoraServidorMs = maxOf(cache.ultimaHoraServidorMs, horaConfiable()))
                guardarCache()
                _info.update { it.copy(cliente = lic.cliente, plan = lic.plan, venceMs = lic.venceMs, codigo = codigo) }
            }
            reevaluar()
        }
        regDisp = ref.collection("dispositivos").document(idDispositivo).addSnapshotListener { s, e ->
            if (e != null) { errorFirestore(e); return@addSnapshotListener }
            if (s == null) return@addSnapshotListener
            if (!s.exists()) {
                // El administrador desvinculó esta tableta: hay que volver a activar
                if (!s.metadata.isFromCache && cache.codigo.isNotBlank()) {
                    regLic?.remove(); regDisp?.remove()
                    cache = cache.copy(codigo = "", licencia = null, bloqueado = false); guardarCache()
                    _info.update { it.copy(codigo = "", cliente = "", plan = "", venceMs = 0) }
                }
            } else {
                cache = cache.copy(bloqueado = s.getBoolean("bloqueado") ?: false); guardarCache()
            }
            reevaluar()
        }
    }

    private fun errorFirestore(e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
            _estado.value = EstadoLicencia.Error("Firebase rechazó la consulta. Revisa que las reglas de Firestore estén publicadas.")
    }

    private fun leerLicencia(codigo: String, s: DocumentSnapshot) = Licencia(
        codigo = codigo,
        cliente = s.getString("cliente") ?: "",
        plan = s.getString("plan") ?: "MENSUAL",
        venceMs = s.getTimestamp("vence")?.toDate()?.time ?: 0L,
        activa = s.getBoolean("activa") ?: true,
        maxDispositivos = (s.getLong("maxDispositivos") ?: 1L).toInt(),
        diasGracia = (s.getLong("diasGracia") ?: 3L).toInt(),
        diasSinConexion = (s.getLong("diasSinConexion") ?: 7L).toInt(),
        mensaje = s.getString("mensaje") ?: "",
    )

    // ------------------------------------------------------------------ acciones del usuario
    /** Activa la tableta con un código. Devuelve null si todo salió bien, o el motivo del rechazo. */
    suspend fun activar(texto: String): String? {
        val d = db ?: return "El control de licencias no está configurado"
        val codigo = ReglasLicencia.normalizarCodigo(texto)
        return try {
            val uid = asegurarSesion()
            val ref = d.collection("licencias").document(codigo)
            val s = ref.get(Source.SERVER).await()
            if (!s.exists()) return "El código $codigo no existe"
            val lic = leerLicencia(codigo, s)
            if (!lic.activa) return "Licencia suspendida. ${lic.mensaje}"
            val disps = ref.collection("dispositivos").get(Source.SERVER).await().documents
            val mio = disps.firstOrNull { it.id == idDispositivo }
            if (mio?.getBoolean("bloqueado") == true) return "Esta tableta está bloqueada para esa licencia"
            val ocupados = disps.count { it.id != idDispositivo && it.getBoolean("bloqueado") != true }
            if (mio == null && ocupados >= lic.maxDispositivos)
                return "La licencia ya está usada en ${lic.maxDispositivos} ${if (lic.maxDispositivos == 1) "tableta" else "tabletas"}"
            val datos = mutableMapOf<String, Any>(
                "uid" to uid, "modelo" to "${Build.MANUFACTURER} ${Build.MODEL}", "version" to version(),
                "ultimaConexion" to FieldValue.serverTimestamp(),
            )
            if (mio == null) { datos["bloqueado"] = false; datos["primeraConexion"] = FieldValue.serverTimestamp() }
            ref.collection("dispositivos").document(idDispositivo).set(datos, SetOptions.merge()).await()
            cache = cache.copy(codigo = codigo, licencia = lic, bloqueado = false); guardarCache()
            _info.update { it.copy(codigo = codigo, cliente = lic.cliente, plan = lic.plan, venceMs = lic.venceMs, enLinea = true) }
            sincronizar()
            escucharLicencia(codigo)
            reevaluar()
            null
        } catch (e: Exception) {
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                "Firebase rechazó la activación: revisa las reglas de Firestore"
            else "No se pudo conectar con el servidor de licencias. Revisa el internet de la tableta."
        }
    }

    /** Inicia la prueba gratuita (una sola vez por tableta, aunque reinstalen la app). */
    suspend fun iniciarPrueba(): String? {
        val d = db ?: return "El control de licencias no está configurado"
        return try {
            val uid = asegurarSesion()
            val ref = d.collection("pruebas").document(idDispositivo)
            val s = ref.get(Source.SERVER).await()
            if (s.exists()) return "Esta tableta ya usó su periodo de prueba"
            ref.set(mapOf("inicio" to FieldValue.serverTimestamp(), "uid" to uid, "modelo" to "${Build.MANUFACTURER} ${Build.MODEL}")).await()
            sincronizar()
            escucharPrueba()
            null
        } catch (e: Exception) {
            "No se pudo iniciar la prueba. Revisa el internet de la tableta."
        }
    }

    // ------------------------------------------------------------------ estado
    private fun reevaluar() {
        if (!FirebaseConfig.configurado) return
        val ahora = horaConfiable()
        if (ahora > prefs.getLong("ultimaHoraVista", 0)) prefs.edit().putLong("ultimaHoraVista", ahora).apply()
        val actual = _estado.value
        // Un error de reglas se conserva hasta que llegue un dato válido
        if (actual is EstadoLicencia.Error && cache.licencia == null && cache.pruebaVenceMs == 0L) return
        _estado.value = ReglasLicencia.evaluar(cache, ahora)
    }

    private fun version(): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    }.getOrDefault("")

    private fun leerCache(): Cache {
        val codigo = prefs.getString("codigo", "") ?: ""
        val tieneLic = prefs.getBoolean("tieneLic", false)
        return Cache(
            codigo = codigo,
            licencia = if (tieneLic) Licencia(
                codigo = codigo, cliente = prefs.getString("cliente", "") ?: "", plan = prefs.getString("plan", "MENSUAL") ?: "MENSUAL",
                venceMs = prefs.getLong("venceMs", 0), activa = prefs.getBoolean("activa", true),
                maxDispositivos = prefs.getInt("maxDispositivos", 1), diasGracia = prefs.getInt("diasGracia", 3),
                diasSinConexion = prefs.getInt("diasSinConexion", 7), mensaje = prefs.getString("mensaje", "") ?: "",
            ) else null,
            pruebaVenceMs = prefs.getLong("pruebaVenceMs", 0),
            bloqueado = prefs.getBoolean("bloqueado", false),
            ultimaHoraServidorMs = prefs.getLong("ultimaHoraServidorMs", 0),
        )
    }

    private fun guardarCache() {
        val l = cache.licencia
        prefs.edit()
            .putString("codigo", cache.codigo).putBoolean("tieneLic", l != null)
            .putString("cliente", l?.cliente ?: "").putString("plan", l?.plan ?: "").putLong("venceMs", l?.venceMs ?: 0)
            .putBoolean("activa", l?.activa ?: true).putInt("maxDispositivos", l?.maxDispositivos ?: 1)
            .putInt("diasGracia", l?.diasGracia ?: 3).putInt("diasSinConexion", l?.diasSinConexion ?: 7)
            .putString("mensaje", l?.mensaje ?: "")
            .putLong("pruebaVenceMs", cache.pruebaVenceMs).putBoolean("bloqueado", cache.bloqueado)
            .putLong("ultimaHoraServidorMs", cache.ultimaHoraServidorMs)
            .apply()
    }
}
