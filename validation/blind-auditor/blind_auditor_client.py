import socket
import logging
from typing import Optional

logger = logging.getLogger(__name__)

class BlindAuditorClient:
    def __init__(self, host: str = "localhost", port: int = 5005):
        self.host = host
        self.port = port
        self.socket: Optional[socket.socket] = None
        self.adb_forward_set = False

    def connect(self) -> bool:
        """Conecta al servicio BlindAuditor"""
        try:
            # Configurar port forward si no está hecho
            if not self.adb_forward_set:
                import subprocess
                subprocess.run(["adb", "forward", "--remove-all"], capture_output=True)
                subprocess.run(["adb", "forward", f"tcp:{self.port}", f"tcp:{self.port}"], check=True)
                self.adb_forward_set = True
                logger.info(f"Port forward configurado: tcp:{self.port}")

            self.socket = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            self.socket.settimeout(5.0)
            self.socket.connect((self.host, self.port))

            # Leer mensaje de bienvenida
            response = self.socket.recv(1024).decode('utf-8').strip()
            logger.info(f"Conectado: {response}")
            return "ready" in response.lower()

        except Exception as e:
            logger.error(f"Error conectando: {e}")
            return False

    def send_command(self, command: str) -> str:
        """Envía un comando y lee la respuesta hasta ---END---"""
        if not self.socket:
            raise RuntimeError("No conectado")

        try:
            self.socket.sendall(f"{command}\n".encode('utf-8'))
            
            # Leer hasta ---END---
            response = ""
            while True:
                chunk = self.socket.recv(8192).decode('utf-8')
                if not chunk:
                    break
                response += chunk
                if "---END---" in response:
                    break
            
            # Eliminar ---END--- de la respuesta
            response = response.replace("---END---", "").strip()
            logger.debug(f"Comando: {command} -> {response[:100]}...")
            return response
        except Exception as e:
            logger.error(f"Error en comando '{command}': {e}")
            raise

    def ping(self) -> bool:
        """Prueba conexión"""
        response = self.send_command("PING")
        return response == "OK PONG"

    def swipe_right(self) -> str:
        """Desliza hacia la derecha"""
        return self.send_command("SWIPE_RIGHT")

    def swipe_left(self) -> str:
        """Desliza hacia la izquierda"""
        return self.send_command("SWIPE_LEFT")

    def swipe_down(self) -> str:
        """Desliza hacia abajo"""
        return self.send_command("SWIPE_DOWN")

    def swipe_up(self) -> str:
        """Desliza hacia arriba"""
        return self.send_command("SWIPE_UP")

    def scroll_down(self) -> str:
        """Scroll hacia abajo (gesto de 2 dedos)"""
        return self.send_command("SCROLL_DOWN")

    def scroll_up(self) -> str:
        """Scroll hacia arriba (gesto de 2 dedos)"""
        return self.send_command("SCROLL_UP")

    def scroll_left(self) -> str:
        """Scroll hacia la izquierda (gesto de 2 dedos)"""
        return self.send_command("SCROLL_LEFT")

    def scroll_right(self) -> str:
        """Scroll hacia la derecha (gesto de 2 dedos)"""
        return self.send_command("SCROLL_RIGHT")

    def next_reading_control(self) -> str:
        """Mover al siguiente reading control (gesto compuesto: up then down)"""
        return self.send_command("NEXT_READING_CONTROL")

    def prev_reading_control(self) -> str:
        """Mover al reading control anterior (gesto compuesto: down then up)"""
        return self.send_command("PREV_READING_CONTROL")

    def explore_touch(self) -> str:
        """Arrastrar el dedo en zigzag para descubrir elementos (explore by touch)"""
        return self.send_command("EXPLORE_TOUCH")

    def long_press(self, x: int, y: int) -> str:
        """Mantener pulsado (long press) en coordenadas"""
        return self.send_command(f"LONG_PRESS|{x},{y}")

    def read_from_top(self) -> str:
        """Leer todo desde arriba (swipe right then down)"""
        return self.send_command("READ_FROM_TOP")

    def read_from_next(self) -> str:
        """Leer desde el siguiente elemento (2-finger triple tap)"""
        return self.send_command("READ_FROM_NEXT")

    def pause_speech(self) -> str:
        """Pausar/reanudar el TTS (2-finger tap)"""
        return self.send_command("PAUSE_SPEECH")

    def open_talkback_menu(self) -> str:
        """Abrir el menú de TalkBack (swipe down then right)"""
        return self.send_command("OPEN_TALKBACK_MENU")

    def type_text_fast(self, text: str) -> str:
        """Inyectar texto como teclado virtual (sin leer tecla por tecla)"""
        return self.send_command(f"TYPE_TEXT_FAST|{text}")

    def tap(self, x: int, y: int) -> str:
        """Toca en coordenadas específicas"""
        return self.send_command(f"TAP|{x},{y}")

    def double_tap(self, x: int, y: int) -> str:
        """Doble toque en coordenadas específicas"""
        return self.send_command(f"DOUBLE_TAP|{x},{y}")

    def get_events(self) -> list[str]:
        """Obtiene eventos de accesibilidad en buffer"""
        response = self.send_command("GET_EVENTS")
        if response.startswith("OK events:"):
            events = response.replace("OK events:", "").strip()
            return events.split("\n") if events else []
        return []

    def get_tree(self) -> str:
        """Obtiene árbol de accesibilidad"""
        return self.send_command("GET_TREE")

    def get_focused(self) -> str:
        """Obtiene elemento enfocado"""
        return self.send_command("GET_FOCUSED")

    def back(self) -> str:
        """Botón atrás"""
        return self.send_command("GLOBAL_BACK")

    def home(self) -> str:
        """Botón home"""
        return self.send_command("GLOBAL_HOME")

    def disconnect(self):
        """Cierra conexión"""
        if self.socket:
            self.socket.close()
            self.socket = None
        if self.adb_forward_set:
            import subprocess
            subprocess.run(["adb", "forward", "--remove-all"], capture_output=True)
            self.adb_forward_set = False
