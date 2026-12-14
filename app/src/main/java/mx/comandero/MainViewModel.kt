package mx.comandero

import android.app.Application
import android.net.Uri
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mx.comandero.data.Cuenta
import mx.comandero.data.Empleado
import mx.comandero.data.MrTiendaRepository
import mx.comandero.data.NuevaPartida
import mx.comandero.data.Partida
import mx.comandero.data.Producto
import mx.comandero.dbf.joinPath
import mx.comandero.data.Comanda
import mx.comandero.net.EquipoRed
import mx.comandero.net.Impresora
import mx.comandero.net.NetworkScanner
import mx.comandero.net.SmbFileStore

enum class Pantalla { CONFIG, LOGIN, MESAS, CUENTA, PERSONALIZAR, LICENCIA }

data class UiState(
    val pantalla: Pantalla = Pantalla.LOGIN,
    val cargando: Boolean = false,
    val mensaje: String? = null,
    val conectado: Boolean = false,
    val empleados: List<Empleado> = emptyList(),
    val usuario: Empleado? = null,
    val cuentas: List<Cuenta> = emptyList(),
    val cuenta: Cuenta? = null,
    val partidas: List<Partida> = emptyList(),
    val pendientes: List<NuevaPartida> = emptyList(),   // capturadas, aún no enviadas
    val productos: List<Producto> = emptyList(),
    val deptos: Map<String, String> = emptyMap(),
    val ultimaActualizacion: Long = 0,
)

data class AsistenteRed(
    val escaneando: Boolean = false,
    val progreso: Int = 0,
    val equipos: List<EquipoRed> = emptyList(),
    val compartidos: List<String> = emptyList(),
    val carpetas: List<String> = emptyList(),           // carpetas con PRODUCTO.DBF + PAREA.DBF
    val explorador: List<Pair<String, Boolean>> = emptyList(), // (nombre, esCarpeta) de la carpeta actual
    val rutaExplorador: String = "",
    val resultadoPrueba: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private val _config = MutableStateFlow(AppConfig.cargar(app))
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    private val _red = MutableStateFlow(AsistenteRed())
    val red: StateFlow<AsistenteRed> = _red.asStateFlow()

    // ------------------------------------------------------------------ personalización
    private val _pers = MutableStateFlow(Personalizacion.cargar(app))
    val personalizacion: StateFlow<Personalizacion> = _pers.asStateFlow()
    private val _logoCliente = MutableStateFlow<ImageBitmap?>(null)
    val logoCliente: StateFlow<ImageBitmap?> = _logoCliente.asStateFlow()
    private val _logoApp = MutableStateFlow<ImageBitmap?>(null)
    val logoApp: StateFlow<ImageBitmap?> = _logoApp.asStateFlow()
    private var logoTicketCache: Pair<Int, ByteArray?>? = null

    /** Kiosco según lo GUARDADO (no se aplica mientras se edita la personalización). */
    private val _kiosco = MutableStateFlow(_pers.value.kiosco)
    val kioscoActivo: StateFlow<Boolean> = _kiosco.asStateFlow()
    /** true tras salir con contraseña, hasta que la app se cierre o se deje. */
    var kioscoSuspendido = false

    private var store: SmbFileStore? = null
    private var repo: MrTiendaRepository? = null
    private var sondeo: Job? = null
    private var stampCuentas = 0L
    private var stampPartidas = 0L
    private val imagenes = LruCache<String, ImageBitmap>(60)

    // ------------------------------------------------------------------ licencia
    val licencia = mx.comandero.licencia.LicenciaManager(app, viewModelScope)
    private var pantallaAntesLicencia = Pantalla.LOGIN

    init {
        licencia.iniciar()
        recargarLogos()
        if (_config.value.completa) conectar() else _ui.update { it.copy(pantalla = Pantalla.CONFIG) }
    }

    // ------------------------------------------------------------------ utilidades
    private fun msg(t: String?) = _ui.update { it.copy(mensaje = t) }
    fun limpiarMensaje() = msg(null)

    private fun tarea(bloque: suspend () -> Unit) = viewModelScope.launch {
        _ui.update { it.copy(cargando = true) }
        try { bloque() } catch (e: Throwable) { msg(SmbFileStore.mensaje(e)) }
        finally { _ui.update { it.copy(cargando = false) } }
    }

    private suspend fun <T> io(b: (MrTiendaRepository) -> T): T = withContext(Dispatchers.IO) {
        b(repo ?: error("Sin conexión. Revisa la configuración."))
    }

    // ------------------------------------------------------------------ conexión
    fun conectar() = tarea {
        val c = _config.value
        withContext(Dispatchers.IO) {
            store?.close()
            val s = SmbFileStore(c.credenciales(), c.compartido.trim())
            store = s
            repo = MrTiendaRepository(s, c.repoSettings()) {
                getApplication<Application>().assets.open("folio_template.dbf").use { it.readBytes() }
            }
        }
        val faltan = io { it.faltantes() }
        if (faltan.isNotEmpty()) error("Faltan archivos: ${faltan.joinToString()}")
        val emps = io { it.empleados() }.filter { it.puedeComandar }
        _ui.update { it.copy(conectado = true, empleados = emps, pantalla = if (it.usuario == null) Pantalla.LOGIN else it.pantalla) }
        // El catálogo se carga en segundo plano
        viewModelScope.launch {
            runCatching {
                val p = io { it.productos() }
                val d = io { it.nombresDeptos() }
                _ui.update { it.copy(productos = p, deptos = d) }
            }.onFailure { msg("Catálogo: ${SmbFileStore.mensaje(it)}") }
        }
    }

    // ------------------------------------------------------------------ sesión
    fun login(emp: Empleado, password: String) = tarea {
        when (val r = io { it.login(emp.codigo, password) }) {
            is MrTiendaRepository.LoginResult.Ok -> {
                _ui.update { it.copy(usuario = r.empleado, pantalla = Pantalla.MESAS) }
                cargarCuentas(); iniciarSondeo()
            }
            is MrTiendaRepository.LoginResult.Error -> msg(r.mensaje)
        }
    }

    fun cerrarSesion() {
        sondeo?.cancel()
        _ui.update { it.copy(usuario = null, cuenta = null, pendientes = emptyList(), pantalla = Pantalla.LOGIN) }
    }

    // ------------------------------------------------------------------ "tiempo real"
    /** Revisa cada N segundos si PENDIENT o el folio abierto cambiaron en la PC y recarga. */
    private fun iniciarSondeo() {
        sondeo?.cancel()
        sondeo = viewModelScope.launch {
            while (isActive) {
                delay(_config.value.refrescoSeg.coerceIn(2, 60) * 1000L)
                runCatching {
                    val st = io { it.cuentasStamp() }
                    if (st != stampCuentas) cargarCuentas()
                    val c = _ui.value.cuenta
                    if (_ui.value.pantalla == Pantalla.CUENTA && c != null) {
                        val sp = io { it.partidasStamp(c) }
                        if (sp != stampPartidas) cargarPartidas(c)
                    }
                    // Catálogo: si cambian precios en la PC se recargan solos
                    val p = io { it.productos() }
                    if (p !== _ui.value.productos) _ui.update { it.copy(productos = p) }
                }
            }
        }
    }

    private suspend fun cargarCuentas() {
        stampCuentas = io { it.cuentasStamp() }
        val cs = io { it.cuentas() }
        _ui.update { s ->
            // Si la cuenta abierta fue cobrada en la PC, se avisa y se vuelve a mesas
            val abierta = s.cuenta?.let { a -> cs.firstOrNull { it.archivo == a.archivo } }
            if (s.cuenta != null && abierta == null && s.pantalla == Pantalla.CUENTA)
                s.copy(cuentas = cs, cuenta = null, pantalla = Pantalla.MESAS, mensaje = "La cuenta ${s.cuenta.mesa} fue cerrada en caja",
                    ultimaActualizacion = System.currentTimeMillis())
            else s.copy(cuentas = cs, cuenta = abierta ?: s.cuenta, ultimaActualizacion = System.currentTimeMillis())
        }
    }

    fun refrescar() = tarea { cargarCuentas(); _ui.value.cuenta?.let { cargarPartidas(it) } }

    private suspend fun cargarPartidas(c: Cuenta) {
        stampPartidas = io { it.partidasStamp(c) }
        val ps = io { it.partidas(c) }
        _ui.update { it.copy(partidas = ps) }
    }

    // ------------------------------------------------------------------ cuentas / mesas
    fun abrirCuenta(c: Cuenta) = tarea {
        _ui.update { it.copy(cuenta = c, pendientes = emptyList(), partidas = emptyList(), pantalla = Pantalla.CUENTA) }
        cargarPartidas(c)
    }

    fun nuevaCuenta(mesa: String, comensales: Int, obs: String) = tarea {
        val u = _ui.value.usuario ?: return@tarea
        if (!licenciaPermite()) return@tarea
        val ya = _ui.value.cuentas.firstOrNull { it.mesa.equals(mesa.trim(), true) }
        if (ya != null) { msg("La mesa ${ya.mesa} ya tiene cuenta abierta"); abrirCuenta(ya); return@tarea }
        val c = io { it.abrirCuenta(mesa.trim(), comensales, u, obs) }
        cargarCuentas()
        _ui.update { it.copy(cuenta = c, partidas = emptyList(), pendientes = emptyList(), pantalla = Pantalla.CUENTA) }
    }

    fun editarCuenta(mesa: String, comensales: Int, obs: String) = tarea {
        val c = _ui.value.cuenta ?: return@tarea
        val n = io { it.actualizarCuenta(c, mesa, comensales, obs) }
        _ui.update { it.copy(cuenta = n) }
        cargarCuentas()
    }

    fun volverAMesas() {
        if (_ui.value.pendientes.isNotEmpty()) { msg("Tienes productos sin enviar. Envíalos o descártalos."); return }
        _ui.update { it.copy(cuenta = null, pantalla = Pantalla.MESAS) }
        refrescar()
    }

    fun descartarPendientes() = _ui.update { it.copy(pendientes = emptyList()) }

    // ------------------------------------------------------------------ captura
    fun agregar(p: Producto, cantidad: Double = 1.0, comentario: String = "") = _ui.update { s ->
        val idx = s.pendientes.indexOfFirst { it.producto.codigo == p.codigo && it.comentario == comentario }
        val lista = if (idx >= 0 && comentario.isBlank()) s.pendientes.toMutableList().also {
            it[idx] = it[idx].copy(cantidad = it[idx].cantidad + cantidad)
        } else s.pendientes + NuevaPartida(p, cantidad, comentario)
        s.copy(pendientes = lista)
    }

    fun cambiarPendiente(i: Int, cantidad: Double, comentario: String) = _ui.update { s ->
        val l = s.pendientes.toMutableList()
        if (cantidad <= 0) l.removeAt(i) else l[i] = l[i].copy(cantidad = cantidad, comentario = comentario)
        s.copy(pendientes = l)
    }

    fun buscarCodigo(codigo: String) = tarea {
        val p = io { it.buscarCodigo(codigo) }
        if (p == null) msg("Código $codigo no encontrado") else agregar(p)
    }

    /** "Enviar": escribe las partidas en el folio de la cuenta y actualiza PENDIENT. */
    fun enviar() = tarea {
        val s = _ui.value
        val c = s.cuenta ?: return@tarea
        val u = s.usuario ?: return@tarea
        if (s.pendientes.isEmpty()) return@tarea
        if (!licenciaPermite()) return@tarea
        val enviados = s.pendientes
        val (n, indices) = io { it.enviarPartidas(c, enviados, u) }
        _ui.update { it.copy(cuenta = n, pendientes = emptyList(), mensaje = "Comanda enviada (${enviados.size} productos)") }
        if (_pers.value.sonidoAlEnviar) runCatching {
            val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 180)
            viewModelScope.launch { delay(400); tg.release() }
        }
        cargarPartidas(n); cargarCuentas()

        // Impresión automática: si falla, la comanda YA quedó guardada; solo se avisa.
        val cfg = _config.value
        if (cfg.imprimirAuto && cfg.puedeImprimir) {
            val r = imprimirComanda(n, u.nombre, Comanda.desdePendientes(enviados), null)
            if (r == null) {
                if (cfg.marcarImpreso) runCatching { io { it.marcarImpresas(n, indices) } }
                cargarPartidas(n)
                msg("Comanda enviada e impresa")
            } else msg("Comanda guardada, pero NO se imprimió: $r")
        }
    }

    /** Reimprime toda la cuenta (o la comanda completa) en la impresora configurada. */
    fun reimprimir() = tarea {
        val s = _ui.value
        val c = s.cuenta ?: return@tarea
        if (s.partidas.isEmpty()) { msg("La cuenta no tiene productos"); return@tarea }
        val r = imprimirComanda(c, s.usuario?.nombre ?: "", Comanda.desdePartidas(s.partidas), "REIMPRESION")
        msg(r?.let { "No se imprimió: $it" } ?: "Comanda reimpresa")
    }

    fun probarImpresora() = tarea {
        val cfg = _config.value
        val demo = Cuenta(0, "", "00000000", "PRUEBA", "", null, "", 2, 1, 0.0, "", "", "", "Ticket de prueba", false)
        // Desde Configuración se usa lo capturado en pantalla, aunque aún no se guarde
        val tmp = if (!cfg.imprimirPorCarpeta && Impresora.esRed(cfg.impresora)) null else SmbFileStore(cfg.credenciales(), cfg.compartido.trim())
        try {
            val r = imprimirComanda(demo, "Comandero MR",
                listOf(Comanda.Linea(2.0, "Producto de prueba", "sin cebolla, término medio", 85.0),
                    Comanda.Linea(1.0, "ÑANDÚ AL CARBÓN (acentos)", "", 120.0)),
                "PRUEBA", smb = tmp)
            msg(r?.let { "Error: $it" } ?: if (cfg.imprimirPorCarpeta) "Ticket dejado en ${cfg.carpetaComandasEfectiva()} (debe estar abierto ImprimirComandas en la PC)"
                else "Se envió el ticket de prueba a ${cfg.impresora}")
        } finally {
            withContext(Dispatchers.IO) { runCatching { tmp?.close() } }
        }
    }

    /** Devuelve null si se imprimió, o el mensaje de error. */
    private suspend fun imprimirComanda(
        c: Cuenta, mesero: String, lineas: List<Comanda.Linea>, titulo: String?, smb: SmbFileStore? = store,
    ): String? {
        val cfg = _config.value
        if (!cfg.puedeImprimir) return "no hay impresora configurada"
        val pers = _pers.value
        val logo = if (pers.ticketLogo && pers.tieneLogoCliente) withContext(Dispatchers.IO) { logoTicket(cfg.columnas) } else null
        var op = pers.opcionesTicket(cfg.cortarPapel, logo)
        if (titulo != null) op = op.copy(titulo = titulo)
        val datos = Comanda.generar(c, mesero, lineas, cfg.columnas, op)
        return withContext(Dispatchers.IO) {
            runCatching { Impresora.imprimir(cfg.impresora, datos, smb, cfg.copias, if (cfg.imprimirPorCarpeta) cfg.carpetaComandasEfectiva() else null) }
                .exceptionOrNull()?.let { SmbFileStore.mensaje(it) }
        }
    }

    fun cancelarPartida(p: Partida) = tarea {
        val c = _ui.value.cuenta ?: return@tarea
        val u = _ui.value.usuario ?: return@tarea
        val n = io { it.cancelarPartida(c, p, u) }
        _ui.update { it.copy(cuenta = n) }
        cargarPartidas(n); cargarCuentas()
    }

    // ------------------------------------------------------------------ imágenes
    suspend fun imagen(nombre: String): ImageBitmap? {
        val dir = _config.value.carpetaImagenes
        if (nombre.isBlank() || dir.isBlank()) return null
        imagenes.get(nombre)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = store!!.readAll(joinPath(dir, nombre))
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            }.getOrNull()?.also { imagenes.put(nombre, it) }
        }
    }

    // ------------------------------------------------------------------ configuración
    private fun logoTicket(columnas: Int): ByteArray? {
        logoTicketCache?.let { if (it.first == columnas) return it.second }
        val l = runCatching { Personalizacion.logoEscPos(getApplication(), columnas) }.getOrNull()
        logoTicketCache = columnas to l
        return l
    }

    private fun recargarLogos() = viewModelScope.launch {
        val app = getApplication<Application>()
        val (c, a) = withContext(Dispatchers.IO) {
            Personalizacion.cargarImagen(app, Personalizacion.LOGO_CLIENTE)?.asImageBitmap() to
                Personalizacion.cargarImagen(app, Personalizacion.LOGO_APP)?.asImageBitmap()
        }
        _logoCliente.value = if (_pers.value.tieneLogoCliente) c else null
        _logoApp.value = if (_pers.value.tieneLogoApp) a else null
        logoTicketCache = null
    }

    fun verLicencia() {
        if (_ui.value.pantalla != Pantalla.LICENCIA) pantallaAntesLicencia = _ui.value.pantalla
        _ui.update { it.copy(pantalla = Pantalla.LICENCIA) }
    }

    fun cerrarLicencia() { _ui.update { it.copy(pantalla = pantallaAntesLicencia) } }

    fun activarLicencia(codigo: String) = tarea {
        val r = licencia.activar(codigo)
        msg(r ?: "¡Licencia activada!")
        if (r == null) cerrarLicencia()
    }

    fun iniciarPrueba() = tarea {
        val r = licencia.iniciarPrueba()
        msg(r ?: "¡Prueba iniciada! Disfruta la aplicación.")
        if (r == null) cerrarLicencia()
    }

    private fun licenciaPermite(): Boolean {
        val e = licencia.estado.value
        if (!e.permiteOperar) { msg("${e.titulo}. ${e.detalle}"); verLicencia() }
        return e.permiteOperar
    }

    /** PIN para salir del kiosco: el propio, o el de configuración si no se definió. */
    fun pinSalidaValido(pin: String): Boolean {
        val p = _pers.value.pinSalida.ifBlank { _config.value.pinConfig }
        val ok = pin == p
        if (!ok) msg("Contraseña incorrecta")
        return ok
    }

    fun irAPersonalizar(pin: String): Boolean {
        if (pin != _config.value.pinConfig) { msg("PIN incorrecto"); return false }
        _ui.update { it.copy(pantalla = Pantalla.PERSONALIZAR) }
        return true
    }

    /** Cambios en vivo (la app se ve al instante como quedará). */
    fun actualizarPersonalizacion(p: Personalizacion) { _pers.value = p }

    fun guardarPersonalizacion() {
        _pers.value.guardar(getApplication())
        kioscoSuspendido = false
        _kiosco.value = _pers.value.kiosco
        _ui.update { it.copy(pantalla = Pantalla.LOGIN) }
        msg("Personalización guardada")
    }

    fun cancelarPersonalizacion() {
        _pers.value = Personalizacion.cargar(getApplication())
        recargarLogos()
        _ui.update { it.copy(pantalla = Pantalla.LOGIN) }
    }

    /** [cliente]=true: logo del negocio (también para el ticket); false: logo de la app. */
    fun elegirLogo(uri: Uri, cliente: Boolean) = tarea {
        val nombre = if (cliente) Personalizacion.LOGO_CLIENTE else Personalizacion.LOGO_APP
        val ok = withContext(Dispatchers.IO) { Personalizacion.guardarImagen(getApplication(), uri, nombre) }
        if (!ok) { msg("No se pudo leer la imagen"); return@tarea }
        _pers.update { if (cliente) it.copy(tieneLogoCliente = true) else it.copy(tieneLogoApp = true) }
        // El archivo ya quedó guardado: se conserva aunque se cancele el resto de cambios
        _pers.value.guardar(getApplication())
        recargarLogos()
    }

    fun quitarLogo(cliente: Boolean) {
        Personalizacion.borrarImagen(getApplication(), if (cliente) Personalizacion.LOGO_CLIENTE else Personalizacion.LOGO_APP)
        _pers.update { if (cliente) it.copy(tieneLogoCliente = false, ticketLogo = false) else it.copy(tieneLogoApp = false) }
        _pers.value.guardar(getApplication())
        recargarLogos()
    }

    /** Ticket de ejemplo para la vista previa del panel de personalización. */
    fun vistaPreviaTicket(): List<Comanda.Renglon> {
        val demo = Cuenta(0, "", "00001234", "12", "", null, "", 4, 3, 0.0, "", "", "", "", false)
        val lineas = listOf(
            Comanda.Linea(2.0, "TACOS DE ARRACHERA", "sin cebolla", 95.0),
            Comanda.Linea(1.0, "HAMBURGUESA DOBLE CON TOCINO", "término medio", 189.0),
            Comanda.Linea(3.0, "AGUA DE JAMAICA", "", 35.0),
        )
        val p = _pers.value
        return Comanda.vistaPrevia(demo, _ui.value.usuario?.nombre ?: "MESERO", lineas, _config.value.columnas,
            p.opcionesTicket(true, null), p.ticketLogo && p.tieneLogoCliente)
    }

    fun irAConfig(pin: String): Boolean {
        if (pin != _config.value.pinConfig) { msg("PIN incorrecto"); return false }
        sondeo?.cancel()
        _ui.update { it.copy(pantalla = Pantalla.CONFIG) }
        return true
    }

    fun actualizarConfig(c: AppConfig) { _config.value = c }

    fun guardarConfig() {
        val c = _config.value
        c.guardar(getApplication())
        _ui.update { it.copy(usuario = null, pantalla = Pantalla.LOGIN) }
        conectar()
    }

    fun salirConfig() {
        if (_config.value.completa) { _config.value = AppConfig.cargar(getApplication()); _ui.update { it.copy(pantalla = Pantalla.LOGIN) } }
    }

    fun escanearRed() = viewModelScope.launch {
        _red.update { it.copy(escaneando = true, progreso = 0, equipos = emptyList()) }
        val eq = runCatching { NetworkScanner.escanear { p -> _red.update { it.copy(progreso = p) } } }.getOrDefault(emptyList())
        _red.update { it.copy(escaneando = false, equipos = eq) }
        if (eq.isEmpty()) msg("No se encontraron equipos con carpetas compartidas. ¿La tableta está en el mismo Wi-Fi?")
    }

    fun listarCompartidos() = tarea {
        val c = _config.value
        val l = withContext(Dispatchers.IO) { SmbFileStore.listarCompartidos(c.credenciales()) }
        _red.update { it.copy(compartidos = l) }
        if (l.isEmpty()) msg("El equipo no tiene carpetas compartidas visibles")
    }

    /** Recorre la carpeta compartida buscando PRODUCTO.DBF y PAREA.DBF y propone las rutas. */
    fun buscarArchivos() = tarea {
        val c = _config.value
        val encontradas = withContext(Dispatchers.IO) {
            SmbFileStore(c.credenciales(), c.compartido.trim()).use { it.buscarCarpetasMrTienda() }
        }
        _red.update { it.copy(carpetas = encontradas) }
        if (encontradas.isEmpty()) msg("No se encontró PRODUCTO.DBF + PAREA.DBF en \\\\${c.host}\\${c.compartido}")
        else if (encontradas.size == 1) elegirCarpetaDatos(encontradas.first())
    }

    fun elegirCarpetaDatos(dir: String) = tarea {
        val c = _config.value
        // COMUNES suele estar dentro de la carpeta de datos
        val comunes = withContext(Dispatchers.IO) {
            SmbFileStore(c.credenciales(), c.compartido.trim()).use { s ->
                s.list(dir).firstOrNull { it.isDir && it.name.equals("COMUNES", true) }?.let { joinPath(dir, it.name) }
            }
        }
        _config.update { it.copy(carpetaDatos = dir, carpetaComunes = comunes ?: it.carpetaComunes) }
        if (comunes == null) msg("No encontré la subcarpeta COMUNES; selecciónala manualmente")
    }

    fun explorar(ruta: String) = tarea {
        val c = _config.value
        val items = withContext(Dispatchers.IO) {
            SmbFileStore(c.credenciales(), c.compartido.trim()).use { s -> s.list(ruta) }
        }.sortedWith(compareBy({ !it.isDir }, { it.name.uppercase() })).map { it.name to it.isDir }
        _red.update { it.copy(explorador = items, rutaExplorador = ruta) }
    }

    fun probarConexion() = tarea {
        val c = _config.value
        val r = withContext(Dispatchers.IO) {
            SmbFileStore(c.credenciales(), c.compartido.trim()).use { s ->
                val repo = MrTiendaRepository(s, c.repoSettings())
                val f = repo.faltantes()
                if (f.isNotEmpty()) "Faltan: ${f.joinToString()}"
                else "OK: ${repo.empleados().size} usuarios, ${repo.productos().size} productos, ${repo.cuentas().size} cuentas abiertas"
            }
        }
        _red.update { it.copy(resultadoPrueba = r) }
    }

    override fun onCleared() { sondeo?.cancel(); runCatching { store?.close() } }
}
