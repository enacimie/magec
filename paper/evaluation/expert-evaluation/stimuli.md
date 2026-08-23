# Estímulos y contrabalanceo

## Selección para el piloto (sesión ~60–90 min)

Para mantener la sesión manejable con 2 expertos, el piloto se centra en los
**emparejamientos con mejor coincidencia de dominio** (generada ↔ baseline):

| Par | Dominio | Generada (Magec) | Baseline | Justificación del emparejamiento |
|-----|---------|------------------|----------|----------------------------------|
| 1 | Gestión de tareas/proyectos | **TaskFlow** | **Todoist** | Mismo dominio; ambas con listas, detalle y formularios |
| 2 | Finanzas personales | **Expenses** | **Money Manager Free** | Mismo dominio (registro de gastos, dashboard) |

> Apps generadas sin par limpio en la muestra baseline: **Inventory** y
> **Booking** (no hay apps de inventario/reservas en el baseline). Se declaran
> como limitación del emparejamiento; opcionalmente se añaden si hay tiempo.

Cada app se evalúa en una **pantalla representativa por tipo** (lista, detalle,
formulario, dashboard si existe), en modo claro (y oscuro si el tiempo lo
permite).

## Preparación de los estímulos

- **Generadas:** compilar con `magec build` e instalar el APK; o usar capturas.
- **Baseline:** instalar desde Play/F-Droid y capturar las mismas pantallas.
- **Ciego al origen:** etiquetar cada app solo como **App A, B, C, D**. La tabla
  de correspondencia (A/B = generadas o baseline) la guarda SOLO la moderación
  hasta el debriefing.
- Dispositivo con **TalkBack** configurado; misma densidad de pantalla para
  todas las apps.

## Contrabalanceo (control del efecto de orden)

Con 2 expertos se aplica un contrabalanceo simple:

| Experto | Orden de bloques | Orden interno |
|---------|------------------|---------------|
| E1 | Generadas → Baseline | TaskFlow, Expenses, Todoist, Money Manager |
| E2 | Baseline → Generadas | Money Manager, Todoist, Expenses, TaskFlow |

Así cada posición y cada origen aparece en distintos órdenes entre expertos.

## Correspondencia (SOLO moderación — no mostrar al experto)

| Etiqueta | App real | Origen |
|----------|----------|--------|
| App A | TaskFlow | Generada |
| App B | Expenses | Generada |
| App C | Todoist | Baseline |
| App D | Money Manager Free | Baseline |

*(Para E2 se invierte el orden de presentación; las etiquetas se reasignan para
que el experto no pueda inferir el origen por posición.)*
