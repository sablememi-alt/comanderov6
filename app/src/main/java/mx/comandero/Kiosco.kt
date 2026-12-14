package mx.comandero

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Receptor de administrador del dispositivo (necesario para el kiosco total). */
class KioscoAdmin : DeviceAdminReceiver()

/**
 * Modo kiosco: la tableta solo puede usar esta app hasta escribir la contraseña de salida.
 *
 *  - Nivel 1 (cualquier tableta): «fijar app» (lock task). Android pide confirmar la primera vez.
 *  - Nivel 2 (kiosco total): si la app es «propietaria del dispositivo» (se activa una vez con
 *    `adb shell dpm set-device-owner mx.comandero.mrtienda/mx.comandero.KioscoAdmin`), entra
 *    sin preguntar, sin barra de estado, sin botón de inicio ni de recientes, y la app queda
 *    como pantalla de inicio. Solo se sale con la contraseña.
 */
object Kiosco {
    private const val ALIAS_INICIO = "mx.comandero.KioscoInicio"

    private fun dpm(ctx: Context) = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    fun admin(ctx: Context) = ComponentName(ctx, KioscoAdmin::class.java)

    fun esPropietario(ctx: Context): Boolean = runCatching { dpm(ctx).isDeviceOwnerApp(ctx.packageName) }.getOrDefault(false)

    fun estaBloqueada(ctx: Context): Boolean {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun activar(a: Activity) {
        if (esPropietario(a)) runCatching {
            val d = dpm(a); val adm = admin(a)
            d.setLockTaskPackages(adm, arrayOf(a.packageName))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                d.setLockTaskFeatures(adm, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            val inicio = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME); addCategory(Intent.CATEGORY_DEFAULT)
            }
            d.addPersistentPreferredActivity(adm, inicio, ComponentName(a, MainActivity::class.java))
        }
        comoPantallaDeInicio(a, true)
        ocultarBarras(a, true)
        if (!estaBloqueada(a)) runCatching { a.startLockTask() }
    }

    fun desactivar(a: Activity) {
        runCatching { a.stopLockTask() }
        if (esPropietario(a)) runCatching {
            dpm(a).clearPackagePersistentPreferredActivities(admin(a), a.packageName)
        }
        comoPantallaDeInicio(a, false)
        ocultarBarras(a, false)
    }

    /** Quita el modo «propietario del dispositivo» (para poder desinstalar la app). */
    fun liberarDispositivo(a: Activity) {
        desactivar(a)
        if (esPropietario(a)) runCatching {
            @Suppress("DEPRECATION")
            dpm(a).clearDeviceOwnerApp(a.packageName)
        }
    }

    /** La app aparece como «pantalla de inicio»: el botón de inicio regresa a ella. */
    private fun comoPantallaDeInicio(ctx: Context, si: Boolean) = runCatching {
        ctx.packageManager.setComponentEnabledSetting(
            ComponentName(ctx, ALIAS_INICIO),
            if (si) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    fun ocultarBarras(a: Activity, ocultar: Boolean) {
        val c = WindowCompat.getInsetsController(a.window, a.window.decorView)
        if (ocultar) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else c.show(WindowInsetsCompat.Type.systemBars())
    }
}
