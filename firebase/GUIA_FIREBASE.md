# Licencias con Firebase — guía de configuración (una sola vez)

Todo cabe en el plan gratuito de Firebase (Spark) para decenas de restaurantes.

## 1. Crear el proyecto
1. Entra a https://console.firebase.google.com con tu cuenta de Google → **Crear un proyecto**.
2. Nombre: `comandero-mr` (o el que quieras). Google Analytics no es necesario.

## 2. Base de datos (Firestore)
1. Menú **Compilación → Firestore Database → Crear base de datos**.
2. Elige **modo de producción** y una ubicación cercana (p. ej. `nam5 (us-central)`).

## 3. Inicio de sesión (Authentication)
1. **Compilación → Authentication → Comenzar**.
2. Pestaña **Método de acceso**: habilita **Anónimo** (lo usan las tabletas) y
   **Correo electrónico/contraseña** (lo usas tú en el panel).
3. Pestaña **Usuarios → Agregar usuario**: tu correo y una contraseña segura. Esa es tu cuenta de
   administrador.

## 4. Reglas de seguridad
1. **Firestore Database → Reglas**.
2. Borra lo que haya y pega el contenido de `firestore.rules`.
3. Cambia `TU_CORREO@gmail.com` por el correo del paso 3 y pulsa **Publicar**.

> Sin este paso, cualquiera podría modificar licencias. Con las reglas, las tabletas solo pueden
> leer su licencia y registrarse; no pueden cambiar fechas, desbloquearse ni crearse licencias.

## 5. Conectar la app Android
1. ⚙️ **Configuración del proyecto → General → Tus apps → Agregar app → Android**.
2. Nombre del paquete: `mx.comandero.mrtienda` → **Registrar app** → descarga `google-services.json`
   (los pasos de «agregar el SDK» que muestra Firebase se pueden omitir: el proyecto ya lo trae).
3. Abre `google-services.json` con el Bloc de notas y copia 3 valores al archivo
   `app/src/main/java/mx/comandero/licencia/FirebaseConfig.kt` (en GitHub: abre el archivo → lápiz ✏️):

   | En FirebaseConfig.kt | Dónde está en google-services.json |
   |---|---|
   | `API_KEY` | `"current_key": "AIza…"` |
   | `APPLICATION_ID` | `"mobilesdk_app_id": "1:…:android:…"` |
   | `PROJECT_ID` | `"project_id": "…"` |

4. Guarda (Commit) y espera a que GitHub compile el APK nuevo.

Mientras esos tres valores estén vacíos, la app funciona **sin** control de licencias.

## 6. Panel de administración
1. ⚙️ **Configuración del proyecto → Tus apps → Agregar app → Web (</>)**, cualquier nombre,
   **sin** Hosting. Copia el bloque `firebaseConfig = { … }`.
2. Abre `licencias.html` en Chrome (doble clic). La primera vez te pide pegar ese bloque.
3. Entra con tu correo y contraseña del paso 3.
4. Pestaña **Configuración**: días de prueba gratuita y el texto de contacto que verán los clientes
   (p. ej. «Para renovar llama al 669 123 4567»).

## Uso diario
* **+ Nueva licencia**: genera el código `CMR-XXXX-XXXX-XXXX` (se copia solo); dáselo al cliente.
  Define plan, vencimiento, cuántas tabletas, días de gracia y días permitidos sin internet.
* **+1 mes / +1 año**: renueva desde la fecha de vencimiento (o desde hoy si ya venció).
* **Suspender**: las tabletas de ese cliente se bloquean en segundos y muestran tu mensaje.
* **Tabletas**: ve qué tabletas usan la licencia y su última conexión; **Bloquear** una o
  **Desvincular** para liberar el lugar.
* **Pruebas gratuitas**: tabletas que usaron la prueba; «Reiniciar prueba» les da otra.

## Qué ve el cliente
* Con licencia vigente: todo normal. 7 días antes del vencimiento aparece un aviso superior.
* Vencida: aviso de «días de gracia»; al terminar la gracia se bloquea la captura de comandas y
  aparece la pantalla de licencia (Configuración sigue accesible con el PIN).
* Sin internet: sigue funcionando con el último estado hasta los «días sin internet» de su licencia.
* La fecha se toma del servidor de Firebase: atrasar el reloj de la tableta no sirve.
