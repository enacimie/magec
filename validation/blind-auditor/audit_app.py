#!/usr/bin/env python3
"""
Auditoría de accesibilidad de una app Android NATIVA con TalkBack real (Magec).

Sustituye a main.py (que era para chatbots web). Lanza la app objetivo, construye
un objetivo CRUD a partir del perfil y ejecuta una AuditSession conducida por un
agente LLM (opencode por defecto) que simula un usuario ciego.

Ejemplos:
  # Auditar la app generada TaskFlow (todas las tareas CRUD)
  python3 audit_app.py --app taskflow --device-serial <SERIAL>

  # Auditar solo la tarea de creación
  python3 audit_app.py --app taskflow --task create

  # Usar el backend de API en vez de opencode
  BLIND_AUDITOR_LLM_BACKEND=api python3 audit_app.py --app taskflow
"""
import argparse
import asyncio
import logging
import sys
from pathlib import Path

from adb_controller import ADBController
from app_tasks import get_profile, list_profiles
from audit_session import AuditSession
from config import AuditConfig, LLMConfig, OpencodeConfig


def setup_logging(verbose: bool = False):
    level = logging.DEBUG if verbose else logging.INFO
    logging.basicConfig(
        level=level,
        format='%(asctime)s [%(levelname)s] %(name)s: %(message)s',
        datefmt='%H:%M:%S',
    )


def build_goal(profile, task: str | None) -> str:
    """Construye el objetivo: una tarea concreta o el objetivo CRUD combinado."""
    if task:
        for kind, desc in profile.all_tasks():
            if kind == task:
                return (
                    f"You are auditing the native Android app '{profile.name}'. "
                    f"Complete this task using only TalkBack gestures, then set "
                    f"task_completed=true:\n\n{desc}"
                )
        raise ValueError(
            f"Unknown task '{task}' for profile '{profile.name}'. "
            f"Available: {[k for k, _ in profile.all_tasks()]}"
        )
    return profile.combined_goal()


async def main():
    parser = argparse.ArgumentParser(
        description="Auditoría de accesibilidad de apps Android nativas con TalkBack real"
    )
    parser.add_argument(
        '--app', type=str, required=True,
        help=f"App a auditar. Opciones: {', '.join(list_profiles())}"
    )
    parser.add_argument(
        '--task', type=str, default=None,
        choices=['create', 'read', 'update', 'delete', 'navigate'],
        help="Auditar solo una tarea CRUD (por defecto: todas encadenadas)"
    )
    parser.add_argument(
        '--device-serial', type=str, default=None,
        help="Serial del dispositivo ADB (por defecto: autodetectar)"
    )
    parser.add_argument(
        '--output-dir', type=str, default='./audit_results',
        help="Directorio de resultados (default: ./audit_results)"
    )
    parser.add_argument('--max-steps', type=int, default=60,
                        help="Máximo de pasos del agente (default: 60)")
    parser.add_argument('--timeout', type=int, default=420,
                        help="Timeout de sesión en segundos (default: 420)")
    parser.add_argument('--model', type=str, default=None,
                        help="Modelo para el backend elegido (opencode: provider/model)")
    parser.add_argument('--no-launch', action='store_true',
                        help="No lanzar la app (asumir que ya está abierta)")
    parser.add_argument('--verbose', '-v', action='store_true', help="Logging detallado")
    args = parser.parse_args()

    setup_logging(args.verbose)
    logger = logging.getLogger(__name__)

    try:
        profile = get_profile(args.app)
    except ValueError as e:
        logger.error(str(e))
        sys.exit(1)

    logger.info("Auditoría iniciada: %s (%s)", profile.name, profile.package)

    controller = ADBController(device_serial=args.device_serial)
    logger.info("Dispositivo: %s", controller.device_serial)

    if not args.no_launch:
        if not controller.is_app_installed(profile.package):
            logger.error(
                "La app '%s' no está instalada en el dispositivo. "
                "Instálala primero (p. ej. `adb install <apk>`).", profile.package
            )
            sys.exit(1)
        controller.launch_app(profile.package, profile.activity)
        logger.info("Esperando 4s a que la app arranque...")
        await asyncio.sleep(4.0)
    else:
        logger.info("--no-launch: asumiendo que la app ya está abierta")

    output_dir = Path(args.output_dir) / profile.name
    output_dir.mkdir(parents=True, exist_ok=True)

    audit_config = AuditConfig(max_steps=args.max_steps, session_timeout=args.timeout)
    opencode_config = OpencodeConfig(model=args.model or "") if args.model else None
    llm_config = LLMConfig(model=args.model) if args.model else None

    session = AuditSession(
        goal=build_goal(profile, args.task),
        app_label=profile.name + (f"-{args.task}" if args.task else ""),
        audit_config=audit_config,
        opencode_config=opencode_config,
        llm_config=llm_config,
        output_dir=output_dir,
        device_serial=controller.device_serial,
    )

    try:
        metrics = await session.run()
        logger.info("=" * 60)
        logger.info("AUDITORÍA COMPLETADA")
        logger.info("=" * 60)
        logger.info("Pasos ejecutados: %d", metrics.steps_taken)
        logger.info("Tiempo total: %.1fs", metrics.elapsed_seconds)
        logger.info("Objetivo completado: %s", metrics.task_completed)
        logger.info("Violaciones WCAG: %d", len(metrics.wcag_bugs))
        for i, bug in enumerate(metrics.wcag_bugs, 1):
            logger.info("  [%d] %s", i, bug)
        logger.info("Resultados en: %s", output_dir)
    except KeyboardInterrupt:
        logger.info("Auditoría interrumpida por el usuario")
        sys.exit(1)
    except Exception as e:
        logger.error("Error durante la auditoría: %s", e, exc_info=True)
        sys.exit(1)


if __name__ == '__main__':
    asyncio.run(main())
