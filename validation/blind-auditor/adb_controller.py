"""
Controlador ADB para interactuar con el emulador Android.
"""
import logging
import subprocess
import time
from typing import Optional

logger = logging.getLogger(__name__)


class ADBController:
    """Controla el dispositivo Android vía ADB."""

    def __init__(self, device_serial: Optional[str] = None):
        self.device_serial = device_serial
        if device_serial is None:
            self.device_serial = self._auto_detect_device()

    def _auto_detect_device(self) -> str:
        """Auto-detecta el dispositivo ADB conectado."""
        try:
            result = subprocess.run(
                ['adb', 'devices'],
                capture_output=True,
                text=True,
                timeout=5
            )
            lines = result.stdout.strip().split('\n')
            for line in lines[1:]:  # Skip header
                if line.strip() and 'device' in line:
                    serial = line.split()[0]
                    logger.info(f"Dispositivo detectado: {serial}")
                    return serial
        except Exception as e:
            logger.warning(f"No se pudo auto-detectar dispositivo: {e}")

        # Fallback a localhost:5555 (emulador)
        logger.info("Usando dispositivo por defecto: localhost:5555")
        return "localhost:5555"

    def _run_adb(self, *args, timeout: int = 10) -> subprocess.CompletedProcess:
        """Ejecuta un comando ADB."""
        cmd = ['adb', '-s', self.device_serial] + list(args)
        logger.debug(f"Ejecutando: {' '.join(cmd)}")
        try:
            return subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                timeout=timeout
            )
        except subprocess.TimeoutExpired:
            logger.warning(f"Timeout en comando ADB: {' '.join(cmd)}")
            return subprocess.CompletedProcess(
                cmd, returncode=1, stdout="", stderr="timeout"
            )

    def launch_browser(self, package: str, url: str, force_stop: bool = False):
        """Inicia el navegador con una URL (sin forzar parada por defecto)."""
        if force_stop:
            self._run_adb('shell', 'am', 'force-stop', package)
            time.sleep(1)

        # Usar el paquete explícito para evitar que Android abra otro navegador por defecto
        result = self._run_adb(
            'shell', 'am', 'start',
            '-a', 'android.intent.action.VIEW',
            '-d', url,
            package,
        )

        if result.returncode != 0:
            logger.error(f"Error al lanzar navegador: {result.stderr}")
        else:
            logger.info(f"Navegador iniciado: {package} -> {url}")

    def launch_app(self, package: str, activity: str, force_stop: bool = True):
        """Lanza una app nativa por su componente package/activity."""
        if force_stop:
            self.force_stop_app(package)
            time.sleep(1)
        component = f"{package}/{activity}"
        result = self._run_adb('shell', 'am', 'start', '-n', component)
        if result.returncode != 0:
            logger.error(f"Error al lanzar app {component}: {result.stderr}")
        else:
            logger.info(f"App nativa lanzada: {component}")

    def force_stop_app(self, package: str):
        """Fuerza el cierre de una app."""
        self._run_adb('shell', 'am', 'force-stop', package)

    def current_focus(self) -> str:
        """Devuelve la actividad/ventana actualmente en foco."""
        result = self._run_adb('shell', 'dumpsys', 'window')
        for line in result.stdout.splitlines():
            if 'mCurrentFocus' in line or 'mFocusedApp' in line:
                return line.strip()
        return ""

    def is_app_installed(self, package: str) -> bool:
        """Comprueba si un paquete está instalado."""
        result = self._run_adb('shell', 'pm', 'list', 'packages', package)
        return f"package:{package}" in result.stdout

    def _get_activity_name(self, package: str) -> str:
        """Retorna el nombre de la actividad principal del paquete."""
        activity_map = {
            'com.android.chrome': 'com.google.android.apps.chrome.Main',
            'com.android.chrome': 'com.google.android.apps.chrome.Main',
            'org.mozilla.fenix': 'org.mozilla.fenix.HomeActivity',
            'com.brave.browser': 'com.brave.browser.MainActivity'
        }
        return activity_map.get(package, 'MainActivity')

    def tap_screen(self, x: int, y: int):
        """Toca un punto específico de la pantalla."""
        self._run_adb('shell', 'input', 'tap', str(x), str(y))

    def swipe_screen(self, x1: int, y1: int, x2: int, y2: int, duration_ms: int = 300):
        """Realiza un gesto de deslizamiento."""
        self._run_adb(
            'shell', 'input', 'swipe',
            str(x1), str(y1), str(x2), str(y2), str(duration_ms)
        )

    def press_back(self):
        """Presiona el botón de retroceso."""
        self._run_adb('shell', 'input', 'keyevent', '4')

    def press_home(self):
        """Presiona el botón de inicio."""
        self._run_adb('shell', 'input', 'keyevent', '3')

    def type_text(self, text: str):
        """Escribe texto (solo funciona en campos de texto enfocados)."""
        # Escapar caracteres especiales
        escaped = text.replace(' ', r'\ ').replace("'", r"\'")
        self._run_adb('shell', 'input', 'text', escaped, timeout=30)

    def get_screen_size(self) -> tuple[int, int]:
        """Obtiene el tamaño de la pantalla."""
        result = self._run_adb('shell', 'wm', 'size')
        if result.returncode == 0:
            # Parsear: "Physical size: 1080x2400"
            output = result.stdout.strip()
            if ':' in output:
                size_str = output.split(':')[1].strip()
                width, height = map(int, size_str.split('x'))
                return width, height
        return 1080, 2400  # Default

    def is_screen_on(self) -> bool:
        """Verifica si la pantalla está encendida."""
        result = self._run_adb('shell', 'dumpsys', 'power')
        return 'Display Power: state=ON' in result.stdout

    def wake_screen(self):
        """Enciende la pantalla si está apagada."""
        if not self.is_screen_on():
            self._run_adb('shell', 'input', 'keyevent', '26')  # KEYCODE_POWER
            time.sleep(1)
            logger.info("Pantalla encendida")
