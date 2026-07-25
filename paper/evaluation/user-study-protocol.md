# Protocolo de User Study con Usuarios de Lector de Pantalla (Fase 3)

> Gold standard para una revista HCI (TACCESS/IJHCS/TOCHI). Mide calidad EXPERIENCIAL,
> que la validación automática no cubre. Es el camino crítico (reclutamiento + ética).

## 1. Objetivo y preguntas de investigación

Evaluar si usuarios reales de lector de pantalla (TalkBack) tienen mejor experiencia con apps
generadas por Magec que con apps convencionales equivalentes.

- **RQ-U1 (eficacia):** ¿Completan los usuarios más tareas con éxito en las apps generadas que en las baseline?
- **RQ-U2 (eficiencia):** ¿Invierten menos tiempo / menos errores en las apps generadas?
- **RQ-U3 (satisfacción):** ¿Puntúan mejor la usabilidad percibida (SUS) y la experiencia subjetiva?
- **RQ-U4 (cualitativa):** ¿Qué barreras/fricciones reportan con TalkBack en cada tipo de app?

## 2. Diseño

- Experimental, **within-subjects contrabalanceado**: cada participante usa una app generada y una
  baseline equivalentes (p. ej. TaskFlow vs Todoist), orden contrabalanceado.
- Tareas representativas de CRUD + navegación (crear elemento, editarlo, buscarlo, consultar detalle,
  borrarlo, navegar entre secciones).
- Single-blind: el participante no sabe qué app es generada ni la hipótesis.
- Condiciones controladas: mismo dispositivo (Nubia/Android 15), TalkBack activo, misma red.

## 3. Participantes

- **N objetivo = 12–16** (suficiente para detectar efectos grandes en within-subjects; ajustar con
  power analysis a priori, p. ej. G*Power, α=.05, 1-β=.80, d esperado según piloto).
- Criterios de inclusión:
  - Usuarios habituales de TalkBack (uso ≥ semanal, ≥6 meses de experiencia).
  - Personas con discapacidad visual (ceguera total o baja visión) que dependan del lector de pantalla.
  - Adultos (≥18). Uso de smartphone Android.
- Criterios de exclusión: discapacidad adicional que impida la interacción táctil (salvo que use
  tecnología asistiva compatible).
- Reclutamiento: **ONCE**, asociaciones de personas con discapacidad visual, listas/foros de usuarios
  de TalkBack, redes sociales, contactos universitarios (servicios de atención a la diversidad).
- Accesibilidad del propio estudio: materiales en formato accesible, consentimiento legible por lector
  de pantalla, compensación adecuada, desplazamiento asistido si procede.

## 4. Materiales

- Dispositivo Android con TalkBack configurado; apps generada y baseline instaladas.
- Guion de tareas (idéntico para ambas apps, adaptado al dominio): p. ej.
  1. Crear una tarea/proyecto. 2. Editar un campo. 3. Buscar un elemento. 4. Abrir su detalle.
  5. Marcarlo como completado. 6. Eliminarlo. 7. Navegar a una sección concreta.
- Cuestionarios: **SUS** (usabilidad), **UEQ** (experiencia de usuario) o NASA-TLX (carga cognitiva),
  preguntas de satisfacción Likert, entrevista semiestructurada final.
- Grabación: pantalla + audio (think-aloud) + registro de eventos (éxito/errores/tiempos), con consentimiento.

## 5. Procedimiento

1. Consentimiento informado (formato accesible) + briefing.
2. Cuestionario demográfico y de experiencia con TalkBack.
3. Familiarización con el dispositivo y la app de práctica (5 min, app neutra).
4. Bloque 1 (app A, orden contrabalanceado): realizar las tareas con think-aloud; registro de
   éxito, tiempo, errores, ayudas solicitadas.
5. Cuestionario SUS/UEQ de la app A.
6. Bloque 2 (app B): idem.
7. Cuestionario SUS/UEQ de la app B + comparación preferencial.
8. Entrevista semiestructurada (15 min): barreras, preferencias, diferencias percibidas.
9. Debriefing y compensación.
- Duración estimada: 60–75 min por participante.

## 6. Medidas

- **Eficacia:** % de tareas completadas con éxito por app.
- **Eficiencia:** tiempo por tarea; nº de errores; nº de ayudas/gestos fallidos.
- **Satisfacción/experiencia:** puntuación SUS, UEQ, NASA-TLX; comparación preferencial.
- **Cualitativa:** temas de la entrevista y think-aloud (barreras, fricciones, puntos positivos).

## 7. Plan de análisis

- **RQ-U1/U2:** comparación generada vs baseline. Tests para medidas repetidas: t pareado / Wilcoxon
  (o modelo lineal mixto con participante como efecto aleatorio si hay más factores). Effect size + IC 95%.
- **RQ-U3:** SUS/UEQ con t pareado / Wilcoxon; comparar contra benchmarks SUS (68 = media).
- **RQ-U4:** análisis temático de entrevistas/think-aloud; codificación por dos investigadores
  (fiabilidad inter-codificador, κ de Cohen).
- Análisis de subgrupos (ceguera total vs baja visión, experiencia con TalkBack) si N lo permite.

## 8. Ética (crítico)

- Aprobación del Comité de Ética de la ULL **antes** de cualquier contacto con participantes.
- Consentimiento informado accesible y explícito; datos anonimizados; RGPD.
- Especial cuidado por tratarse de personas con discapacidad: participación voluntaria, sin coerción,
  derecho a retirada en cualquier momento, compensación justa, no dependencia.
- Grabaciones solo con consentimiento expreso; opción de participar sin ser grabado.
- Almacenamiento seguro y destrucción tras el periodo legal.

## 9. Entregables para el paper

- Sección "User Study": diseño, participantes (tabla demográfica), resultados de eficacia/eficiencia/
  satisfacción (generada vs baseline) con tests y effect sizes, hallazgos cualitativos.
- Tablas de resultados por tarea y por app; citas cualitativas representativas.

## 10. Plan B (si el reclutamiento no alcanza N)

- Reducir a estudio formativo más pequeño (N=6–8) y presentarlo como evidencia cualitativa/exploratoria.
- Fusionar con la Fase 2 (expertos que además son usuarios de TalkBack).
- Documentar explícitamente como limitación y trabajo futuro (manteniendo la contribución estructural).

## 11. Cronograma orientativo

| Semana | Hito |
|--------|------|
| 1 | Solicitud de ética + instrumentos accesibles + power analysis |
| 2–6 | Aprobación ética + reclutamiento (lento: ONCE/asociaciones) |
| 7–10 | Sesiones con participantes |
| 11–13 | Análisis (cuantitativo + temático + fiabilidad) |
| 14 | Redacción de la sección |
