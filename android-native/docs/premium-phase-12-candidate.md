# Candidatos 4.0039 — fase 12

La fase 11 pasó pruebas unitarias, compilación Debug/Release y lintDebug en CI 48843983313.
Este flujo compila Preview y Beta 4.0039 (40039) únicamente en la rama de desarrollo, con permisos contents: read. No crea tags, Releases ni modifica el canal de actualización.
La base Room v13, identificadores de paquete y configuración de firma existente se conservan.

La beta anterior de referencia es android-beta-v40037 (última publicada al preparar el candidato). El flujo verifica su SHA-256, firma válida, coincidencia del certificado SHA-256, nombres de paquete y versionCode. Los APK se suben como artefactos temporales tras esas comprobaciones; después se prueba una actualización en emulador con un único registro sintético y coexistencia de Preview y Beta. Descargar el informe y consultar el resultado completo antes de instalar.

No se ha probado todavía sobre datos reales ni una tablet física. Una prueba de persistencia de un registro no certifica todos los módulos o respaldos. No desinstalar la beta anterior; exportar y comprobar un respaldo JSON antes de cualquier actualización. Preview usa un paquete distinto y sus datos no son los de Beta. Los artefactos de un repositorio público no deben considerarse privados; no contienen claves de firma ni datos de trabajadores.
