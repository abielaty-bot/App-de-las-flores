# Auditoría de rediseño premium — fase 11

Base Android: c3d8e7be6e729fbb457681d5f31013ad019dc8df.
Fase 10: 39e7e3c322d1f928fb127c1448dde9f24b22ce6e, CI 48830567211, éxito (unitarias, SQL briefing, APK debug, assembleRelease).
Comparación base a fase 10: 7 commits, 14 archivos UI y 6 archivos de pruebas; ningún cambio en data/, domain/, report/, configuración de APK o migraciones.
No se han usado datos reales de trabajadores ni publicado una actualización.

## Matriz de revisión
| Subfase | Evidencia / estado |
|---|---|
| 11.1 Código | comparación acumulada y lectura de puntos de entrada; revisión estática |
| 11.2 Datos | Room v13, migraciones 1 a 13 y restauración transaccional sin cambios; SQL briefing probado; falta instalación sobre copia de datos |
| 11.3 Navegación | destinos y workspaces conservados; corregido retorno interno de reportes y uniformidad |
| 11.4 Uniformidad | filtros, cantidades, NA, borradores, historial y rectificación; retener revisión recién finalizada en Pendientes; pruebas de regresión |
| 11.5 Briefings | reglas de asistencia/comunicación y cancelación sin cambios; pruebas unitarias previas |
| 11.6 Personal, funciones y celulares | módulos accesibles, reglas y persistencia sin cambios; pruebas de dominio existentes |
| 11.7 Incidentes y operaciones | rutas conservadas; pruebas existentes; revisión visual pendiente |
| 11.8 Indicadores | ReportBuilder.counts y UniformDashboard.summarize reutilizados; sin datos no equivale a cero; prueba por período y trabajador |
| 11.9 Excel | escritores y fórmulas intactos; pruebas de generación existentes; selección del reporte recuperable al rotar en selector de archivo; falta abrir en Excel/Android |
| 11.10 Apariencia | claro, oscuro y automático conservados; pruebas de contraste y modo; falta verificar pantalla física |
| 11.11 Rendimiento | memoización de listado de uniformidad; no hay medición real de latencia, memoria o arranque |
| 11.12 Regresión | pruebas nuevas y CI ampliado con lintDebug y artefactos de validación; pendiente ejecución del nuevo commit |

## Prueba de aceptación antes de publicar
Usar dispositivo de prueba, APK preview o copia de seguridad JSON verificada, nunca borrar almacenamiento de producción. Registrar versión instalada y cantidad de registros antes/después. Comprobar actualización firmada sobre una copia de la versión beta compatible; no desinstalar la aplicación de trabajo.
- Abrir los 13 destinos desde menú y accesos directos; botón Atrás en subsecciones; rotación y tamaño de fuente.
- Crear inspección de prueba, cantidades, NA, finalizar, pendiente siguiente, rectificar y consultar historial; descanso/ausencia y jornada no realizada no son faltas.
- Briefing programado, realizado, cancelado, en mesa, comunicación, historial; confirmar que sin marcar no es falta.
- Personal, funciones, evidencia, celulares, incidentes, control operativo, notificaciones, respaldo y restauración en datos de prueba.
- Comparar totales de pantalla contra Excel general y ranking en períodos equivalentes; abrir archivos y verificar fórmulas/filtros y compartir.
- Probar tema claro/oscuro/automático, teléfono y tablet horizontal, escalado de fuente y accesibilidad.
- Medir tiempo de apertura, desplazamiento y exportación con volumen representativo; registrar resultados y errores.
- Confirmar que una instalación de actualización conserva datos, preferencias y firma. No publicar hasta superar los controles acordados.

## Límites
CI local JVM y lint no sustituyen instrumentación Android ni pruebas de dispositivo. No existe suite androidTest en la base auditada. Las advertencias de APIs obsoletas de Kotlin/Java y acciones CI se registraron; no se modifican dependencias por un aviso no bloqueante. Los exportadores especializados mantienen sus filtros y lógica; la restauración de sus solicitudes de exportación durante muerte del proceso requiere prueba adicional.

## Corrección posterior al primer lintDebug
CI 48833417917: pruebas unitarias, validación SQL, assembleDebug y assembleRelease correctos; lintDebug falló con 2 errores, 41 advertencias y 9 sugerencias. El primer error reportado es NewApi en values-night/themes.xml: windowLightNavigationBar requiere API 27. El mismo atributo estaba presente en values/themes.xml. Se separan ambos temas con calificadores v27 y se usa fondo oscuro en la barra de navegación de API 26, también en la configuración dinámica. No se modifica minSdk=26, ni se suprime Lint. La comprobación del nuevo commit sigue pendiente; fase 12 bloqueada hasta validar.
