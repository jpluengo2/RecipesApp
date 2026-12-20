# Bitácora del Proyecto — RecipesApp

> Registro cronológico de decisiones, auditorías, avances y pendientes del proyecto **RecipesApp**.  
> Pensado para actualizarse en cada sesión e importarse como fuente en el cuaderno **"PROJECT: Recetas de Cocina"** de Gemini Notebook / NotebookLM.

---

## Información General del Proyecto

- **Proyecto:** RecipesApp (`com.example.recipes`) — app Android offline de recetas en español como regalo para familiares y amigos.
- **Repositorio GitHub:** `https://github.com/jpluengo2/RecipesApp.git`
- **Entorno actual:** Android Studio (Rabbit3) en Windows (Gradle JVM detectada: JDK 25)
- **Dispositivo físico de pruebas:** Samsung Galaxy J7 2017 (`SM-J730F`, Android 9 / API 28, USB ADB `52003b19eeef740f`)
- **Preferencias de entorno del usuario:** Instalar programas completos siempre que sea posible en `F:\` (evitando instalaciones pesadas en `C:\Users\...`).
- **Documentos de traspaso analizados:**
  - `Resumen_Proyecto_Recetas_Antigravity.pdf` (Dossier Técnico v1)
  - `Resumen_Proyecto_Recetas_Antigravity-v2.pdf` (Dossier Técnico v2 con Anexo A de 100 categorías y Anexo B de código de referencia)
- **Stack técnico actualizado (Android Studio Rabbit3):**
  - Android Views (XML) + ViewBinding
  - AGP `9.4.0` (Kotlin integrado / built-in Kotlin) | Gradle Wrapper `9.6.0` | KSP `2.3.16` | Java `17`
  - `compileSdk = 36`, `minSdk = 26`, `targetSdk = 34`
  - Room `2.8.5` (`ksp`, BD v7 con migraciones no destructivas) + Coroutines `1.10.2` + Gson `2.15.0` + Glide `4.16.0`
  - Limpieza técnica completada: eliminados `Retrofit`, `Picasso`, `Constants.kt`, `Converters.kt` y `recetas_sin_categoria.json`

---

## Sesión 1 — 2026-12-18: Evaluación integral (Código + Dossier V1/V2 + GitHub + Build)

### 1. Verificación de Git vs. GitHub
- **Rama local (`main`):** commit `6d7bf97` — *"Category in List of Recipes"*
- **Rama remota (`origin/main`):** commit `6d7bf97` — *"Category in List of Recipes"*
- **Conclusión:** Local y GitHub están en el **mismo commit exacto** (`6d7bf97`). No se subirá nada a GitHub hasta validar los avances locales y recibir confirmación explícita.

### 2. Verificación de compilación en Android Studio Rabbit3
- **Resultado de `:app:assembleDebug`:** **Falló antes de compilar Kotlin** por incompatibilidad de entorno:
  > *Gradle 8.2 es incompatible con el Gradle JVM 25 seleccionado por Android Studio Rabbit3 (Gradle 8.2 soporta Java 8–19).*
- **Acción requerida:** Actualizar Gradle / AGP / Kotlin (recomendado) o seleccionar un JDK compatible (JDK 17) en la configuración de Gradle antes de compilar y probar en emulador/dispositivo.

### 3. Auditoría de datos y recursos gráficos (`res/raw/` y `res/drawable/`)
- `res/raw/recetas.json`: **2.731 recetas** traducidas y clasificadas.
- `res/raw/categorias.json`: **100 categorías maestras** (IDs 1–100 según Anexo A del Dossier V2).
- **Cobertura de imágenes `cat_*.jpg` en `res/drawable/`:**
  - **43 / 100** coinciden exactamente con el `imagePath` de `categorias.json`.
  - **57 / 100** faltan (actualmente muestran `placeholder_food.jpg`).
  - **32** archivos `cat_*.jpg` existen con nombres antiguos o sufijo `_borrar` (varios son directamente renombrables/reaprovechables, por ejemplo: `cat_alitas_pollo.jpg` → `cat_alitas.jpg`, `cat_tostada.jpg` → `cat_tostadas.jpg`, `cat_queso.jpg` → `cat_quesos.jpg`, `cat_salsa.jpg` → `cat_salsas.jpg`, `cat_guiso_carne.jpg` → `cat_estofado_res.jpg`, `cat_lentejas_borrar.jpg` → `cat_lentejas.jpg`, `cat_salchichas_borrar_borrar.jpg` → `cat_salchichas.jpg`, `cat_costillas.jpg`, etc.).
- Existe también `res/raw/recetas_sin_categoria.json` (archivo heredado sin uso).

### 4. Contraste: Plan del Dossier V2 vs. Estado Real del Código

| Área / Módulo | Estado actual | Detalle |
| :--- | :---: | :--- |
| **Capa Room (`Category`, `Recipe`, `AppDatabase` v2, DAOs)** | Completada (90%) | `Category`, `CategoryDao`, `Recipe` (con `@SerializedName` y nutrientes reales) y `AppDatabase` v2 con `fallbackToDestructiveMigration()` ya están implementados. Falta método en `RecipeDao` para reasignar/actualizar la categoría de una receta (y propagar renombrados de categoría). |
| **Seeding inicial (`MainActivity.kt`)** | Completado | Usa `lifecycleScope.launch(Dispatchers.IO)` con `countRecipes()`, carga `R.raw.categorias` (100) y `R.raw.recetas` (2.731) y navega a `RecipesActivity`. |
| **Utilidad de imágenes (`ImageUtils.kt`)** | Parcial | `getDrawableId` está duplicada en `RecipesAdapter` (sin `.lowercase()`) y `DetailActivity`. Falta centralizarla y decidir si la imagen de cada receta se resuelve desde su `Category` en BD para que editar la foto de una categoría se refleje globalmente. |
| **Etiqueta dorada (`bg_category_badge.xml`)** | Completado | Drawable creado en `res/drawable/bg_category_badge.xml`. |
| **Listado de recetas (`item_recipe.xml` + `RecipesAdapter`)** | Completado (variante) | En el último commit (`6d7bf97`) se eligió mostrar `tvImageCategory` sobre la parte inferior de la foto en vez del badge dorado bajo el título (comentado en XML). Pendiente confirmar preferencia visual. |
| **Detalle de receta (`DetailActivity` + `activity_detail.xml`)** | A medias | `tvDetailCategory` (fijo en `"Postres"`) y `btnEditCategory` existen en XML pero solapan con `btnBack` en el `FrameLayout` superior y no tienen lógica en `DetailActivity.kt`. Falta diálogo de reasignación desde `CategoryDao` y persistencia en `RecipeDao`. |
| **Gestión de categorías (`CategoriesActivity`)** | Pendiente (0%) | Solo existe el ítem `action_categories` en `recipes_menu.xml`. Falta enlazar `onOptionsItemSelected` en `RecipesActivity` y crear `CategoriesActivity` (listado con foto/nombre, buscador, edición de nombre/imagen y FAB para crear nuevas categorías). |
| **Imágenes de las 100 categorías (`cat_*.jpg`)** | Parcial (43%) | 43 coinciden, 57 faltan, 32 antiguas/reaprovechables o `*_borrar.jpg`. |
| **Pulido general y limpieza** | Pendiente | Corregir `filterRecipes()` (no muestra `emptyPlaceholder` al no haber resultados), eliminar `searchRecipes()` duplicado, unificar `strings.xml` al español, limpiar dependencias/clases sin uso (`Retrofit`, `Picasso`, `Constants`, `Converters`, `recetas_sin_categoria.json`). |

### 5. Hoja de Ruta Propuesta (Plan de Trabajo)
1. [x] **Desbloquear compilación en Rabbit3:** Actualizado a **Gradle 9.6.0**, **AGP 9.4.0** (Kotlin integrado / *built-in Kotlin*), **KSP 2.3.16**, **Room 2.8.5**, **Coroutines 1.10.2**, **Java 17** y `compileSdk = 36`. Sincronización Gradle y `:app:assembleDebug` completados con éxito sin errores.
   - Generada comparativa visual de diseños de tarjeta (`docs/previews/comparativa_tarjetas.png`) para decidir entre categoría sobre la foto vs. etiqueta dorada bajo el título.
2. [x] **Completar capa de datos y utilidades:** Creado `ImageUtils.kt` (resolución unificada de drawables + catálogo de imágenes `cat_*` disponibles) y ampliados `RecipeDao.kt` y `CategoryDao.kt` (reasignación individual, actualización en cascada al editar categoría, filtrado por categoría, conteo de recetas por categoría e inserción de nuevas categorías).
3. [x] **Diseño Opción B en lista y `DetailActivity`:**
   - Aplicada la **Opción B** (elegida por el usuario tras revisar `docs/previews/comparativa_tarjetas.png`) en `item_recipe.xml` y `RecipesAdapter.kt`: foto limpia sin banda oscura, etiqueta dorada `bg_category_badge` bajo el título, descripción de 2 líneas con expansión controlada por ID y `ImageUtils`.
   - Corregido `activity_detail.xml` (reubicados `tvDetailCategory` y `btnEditCategory` debajo del título sin solapar `btnBack`) e implementado diálogo buscable de cambio de categoría en `DetailActivity.kt` con guardado en Room y actualización inmediata de imagen y badge.
4. [x] **Implementar `CategoriesActivity`:** Conectado el botón `action_categories` en `RecipesActivity.kt` (junto con barra de filtro activo por categoría, refresco en `onResume` y corrección de búsqueda/estado vacío). Creadas `CategoriesActivity.kt` y `CategoriesAdapter.kt` con listado (foto, nombre y nº de recetas), `SearchView`, filtro de recetas al pulsar una categoría, edición de nombre/imagen con selector visual de miniaturas (y propagación a sus recetas) y FAB para crear nuevas categorías. Unificado `strings.xml` al español.
5. [x] **Reclasificación integral de recetas y taxonomía optimizada (Completado 2026-12-18):**
   - **Catálogo depurado a 65 categorías maestras** ([categorias.json](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/raw/categorias.json)): eliminadas categorías vacías ajenas al dataset (*Comida de Mascotas*, *Comida para Bebés*, stub de 1 receta) y duplicidades confusas. **0 categorías vacías** (todas tienen entre 5 y 231 recetas).
   - **Script reproducible creado:** `docs/scripts/reclassify_recipes.ps1` (coincidencia por palabra completa `\b`, jerarquía Tipo de Plato → Proteína/Verdura, apoyo en etiquetas Epicurious).
   - **Resultado sobre las 2.731 recetas:** **98,97% clasificadas en categorías específicas** (solo 28 recetas = 1,03% en *Otros Platos*) y **0 falsos positivos por subcadena** (chocolate fuera de Pulpo/Calamar, aceitunas fuera de Atún, ligeramente fuera de Fideos, caldos en Sopas y Caldos).
6. [~] **Cobertura fotográfica al 100% (Lote 1 completado — 80% real):**
   - Auditoría visual con hoja de contacto de todas las fotos antiguas: reaprovechadas y renombradas 5 fotos válidas (`cat_huevos`, `cat_noodles`, `cat_pollo_guisado`, `cat_estofado_res`, `cat_quesos`) y eliminados 36 drawables duplicados/obsoletos (`*_borrar.jpg`, etc.).
   - Generadas con IA (Nano Banana) e instaladas optimizadas a `512x512` JPEG **14 fotos editoriales nuevas** (`cat_coctel`, `cat_mocktail`, `cat_cafe_te`, `cat_muffins`, `cat_salsas`, `cat_crema_verduras`, `cat_tostadas`, `cat_setas`, `cat_tomate`, `cat_atun`, `cat_pescado_blanco`, `cat_sardinas`, `cat_pavo_asado`, `cat_pato`). Vista previa en `docs/previews/nuevas_fotos_lote1.png`.
   - **Cobertura actual:** **52 / 65 categorías (80%)** y **2.183 / 2.731 recetas (79,9%)** con foto real única (antes 45,7%).
   - **Pendiente (tras reinicio de cuota de generación de imágenes en ~5h):**
     - **13 fotos faltantes:** `cat_flan.jpg`, `cat_mermelada.jpg`, `cat_vinagreta.jpg`, `cat_salsa_picante.jpg`, `cat_encurtidos.jpg`, `cat_especias.jpg`, `cat_quiche.jpg`, `cat_quinoa_cuscus.jpg`, `cat_legumbres.jpg`, `cat_calabaza.jpg`, `cat_verduras_asadas.jpg`, `cat_langosta.jpg`, `cat_salchichas.jpg`.
     - **6 fotos existentes a mejorar/desduplicar:** `cat_bizcocho.jpg`, `cat_gambas.jpg`, `cat_calamar.jpg`, `cat_costillas.jpg`, `cat_cerdo_asado.jpg`, `cat_cordero.jpg`.
7. [x] **Limpieza técnica, Room v3 y verificación en vivo en emulador:**
   - Subido `AppDatabase` a **versión 3** para re-sembrado limpio de las 65 categorías y 2.731 recetas.
   - Eliminados restos sin uso: `Retrofit`, `Picasso` (añadido `Gson 2.15.0` explícito), `Constants.kt`, `Converters.kt`, `res/raw/recetas_sin_categoria.json`.
   - Compilado `:app:assembleDebug` sin errores, instalado y ejecutado en **emulator-5556** sin excepciones en Logcat. Capturas en vivo verificadas: `docs/previews/live_recipes_list.png`, `docs/previews/live_categories.png`, `docs/previews/live_detail.png`.
8. [~] **Pulido de interfaz, funcionalidades nuevas y cierre antes de subir a GitHub:**
   - [x] **Deduplicación de recetas (2026-12-18):** Eliminados **347 clones exactos** en `recetas.json` (pasando de 2.731 a **2.384 recetas únicas**, conservando siempre la versión con más datos nutricionales y descripción; 0 categorías vacías). Subido `AppDatabase` a **versión 4** para re-sembrado automático.
   - [x] **Etiquetas nutricionales y modo 100% offline:** Corregida la unidad de sodio/sal a **`mg Sal`** y traducido **`Grasas`** en `RecipesAdapter.kt` y `DetailActivity.kt`. Eliminado el permiso `INTERNET` innecesario de `AndroidManifest.xml`.
   - [x] **Rediseño responsivo en 3 bandas a ancho completo (`item_recipe.xml` + `bg_nutrients_box.xml` + `RecipesAdapter.kt`):** Validado en dispositivo físico real **Samsung Galaxy J7 (`320dp`, `font_scale = 1.3`)**:
     - Fila 1: recuadro nutricional azul sin fondo a ancho completo (justificado de borde a borde) + corazón favorito a la derecha (`kcal`, `P`, `G`, `mg` siempre visibles enteros incluso con zoom y fuente grande).
     - Fila 2: foto cuadrada compacta (`72×72dp`) + título (`13sp`) + etiqueta dorada de categoría (`10sp`, hasta 2 líneas, nunca cortada con `...`).
     - Fila 3: descripción de borde a borde (`11sp`, 2 líneas colapsada y ancho completo al expandir sin huecos blancos). Verificado en vivo en `docs/previews/live_j7_fullwidth.png`.
   - [x] **Nueva funcionalidad — Selector híbrido de imágenes para Categorías (2026-12-19):** Implementado en `ImageUtils.kt` (motor de estandarización automática con recorte cuadrado centrado a `512×512` JPEG calidad 86 guardado offline en `filesDir/category_images/` y resolución unificada `resolveImageModel` para Glide en `RecipesAdapter`, `DetailActivity` y `CategoriesAdapter`), `WikimediaImageSearcher.kt` (búsqueda gratuita sin API Key en Wikimedia Commons limitada a 10 resultados en cuadrícula 2×5, con sesgo culinario automático `plato`/`receta`/`comida`, filtro de ruido no gastronómico y división de nombres compuestos) y `CategoriesActivity.kt` (en crear y editar categoría: **Buscar online 10 fotos** + enlace a Google Imágenes visible también en pantallas pequeñas `320dp` + **Galería del móvil** sin permisos de almacenamiento + carrusel offline de fotos incluidas). Re-activado permiso `INTERNET` en `AndroidManifest.xml`. Verificado en vivo en `docs/previews/live_edit_cat_hybrid.png` y `docs/previews/live_online_search_10.png`.
   - [x] **Nueva funcionalidad — Receptor directo de fotos desde Google Imágenes / Chrome (`image/*` + `text/plain`) (2026-12-19):** Creada `ReceiveImageActivity.kt` (`ACTION_SEND` `image/*`, etiqueta **«Guardar foto en Recipes»**) para pulsación larga → *«Compartir imagen»* en Chrome/Google Imágenes/Galería, y ampliada `ReceiveVideoActivity.kt` + `WikimediaImageSearcher.downloadBitmapFromSharedWebUrl` para detectar enlaces de Google Imágenes (`images.app.goo.gl`, `share.google`, `imgres?imgurl=`, `og:image`, `.jpg/.png/.webp`) frente a vídeos de YouTube. Sin confirmaciones redundantes: estandariza automáticamente la foto a `512×512` JPEG en local y la inyecta al instante en el diálogo abierto de **Editar / Nueva categoría** de `CategoriesActivity.kt` (donde el usuario simplemente pulsa **GUARDAR** o **CANCELAR**). Verificado en vivo en `docs/previews/live_shared_photo_injected.png`.
   - [x] **Lote 2 de fotos (Sesión 2 — 2026-12-19):** Completadas las **13 fotos faltantes** + **6 malas/duplicadas** + **3 mejorables** + foto nueva para **Dieta Vegana** → **100% de cobertura fotográfica (66 / 66 categorías, 0% placeholders, 0 duplicadas)**.
   - [x] **Depuración de «Abrir en Google Imágenes» en Galaxy J7 (Sesión 2 — 2026-12-19):** Resuelto el problema de tarea atrapada dentro de Samsung Internet (`taskAffinity=""`, `excludeFromRecents="true"`, `noHistory="true"`, `FLAG_ACTIVITY_NEW_TASK`), soporte `clipData` y extracción reforzada (`og:image`, Schema.org JSON-LD `"image"`, `Referer`, desempaquetado `consent.google.com`). Verificado en vivo en Galaxy J7.
   - [x] **Nueva funcionalidad — Favoritos (2026-12-18):** Añadido campo `isFavorite` en `Recipe.kt`, migración no destructiva `MIGRATION_4_5` en `AppDatabase.kt` (v5), consultas combinables (favoritas + categoría + búsqueda) en `RecipeDao.kt`, botón corazón en cada tarjeta (`item_recipe.xml` / `RecipesAdapter.kt`) y filtro de favoritas en la barra superior de `RecipesActivity.kt` (con banner activo y estado vacío propio).
   - [x] **Nueva funcionalidad — Compartir receta (2026-12-18):** Añadidos botones de Favorito y Compartir en `DetailActivity.kt` / `activity_detail.xml` (alineados a la derecha de la etiqueta dorada). Compartir genera un mensaje formateado y listo para WhatsApp/correo con título, categoría, resumen nutricional, ingredientes con viñetas, preparación numerada y enlace de vídeo si existe mediante `Intent.ACTION_SEND`. Verificado en vivo en `docs/previews/live_recipes_favs.png` y `docs/previews/live_detail_fav_share.png`.
   - [x] **Nueva funcionalidad — Vídeos relacionados híbridos + receptor «Compartir desde YouTube» (2026-12-18):** Añadido campo opcional `videoUrl` en `Recipe.kt`, actualización en `RecipeDao.kt` y migración no destructiva `MIGRATION_5_6` en `AppDatabase.kt` (v6). Creada tercera sección **"Vídeos relacionados"** en `activity_detail.xml` / `DetailActivity.kt` con botón principal rojo (*"Buscar vídeo en YouTube"* con limpieza automática del título, o *"Ver vídeo guardado"* si el usuario guardó uno), botón explícito de edición (`ic_edit`) con diálogo que incluye **«Pegar del portapapeles»** y **«Borrar»** (para volver a la búsqueda automática), y enlace secundario *"Buscar otros vídeos en YouTube"*. Además, creada `ReceiveVideoActivity.kt` registrada como destino nativo `ACTION_SEND` (**«Guardar vídeo en Recipes»**): al compartir un vídeo desde YouTube, extrae automáticamente la URL y muestra una confirmación rápida sobre la última receta abierta (*«Guardar aquí»* / *«Elegir otra receta»* / *«Cancelar»*). Verificado en vivo en `docs/previews/live_detail_videos.png` y `docs/previews/live_share_confirm.png`.
   - [x] **Commit y `push` a GitHub (2026-12-19):** Actualizada rama principal `origin/main` con todo el trabajo consolidado de la Sesión 1 (excluyendo archivos de entorno `.idea/` y capturas temporales `docs/previews/` vía `.gitignore`).

---

## Resumen Ejecutivo de Cierre — Sesión 1 (2026-12-18 → 2026-12-19)

> **Listo para importar en Gemini Notebook («PROJECT: Recetas de Cocina»).**

### Logros consolidados y verificados (Emulador API 36.1 + Galaxy J7 real API 28)
1. **Modernización del entorno (Android Studio Rabbit3 / JDK 25):** Migrado el proyecto de Gradle 8.2 / AGP 8.2.2 / `kapt` a **Gradle 9.6.0**, **AGP 9.4.0** (Kotlin integrado), **KSP 2.3.16**, **Room 2.8.5** y `compileSdk = 36`. Limpiadas dependencias y clases obsoletas (`Retrofit`, `Picasso`, `Constants.kt`, `Converters.kt`, `recetas_sin_categoria.json`).
2. **Taxonomía maestra, reclasificación y deduplicación:** Reducidas las categorías de 100 a **65 categorías gastronómicas equilibradas** (0 vacías) mediante el script reproducible `docs/scripts/reclassify_recipes.ps1`, eliminados **347 clones exactos** (2.731 → **2.384 recetas únicas**) y lograda una clasificación específica del **98,97%** sin falsos positivos por subcadena.
3. **Cobertura fotográfica (Lote 1 — del 45,7% al 80% real):** Auditadas y depuradas 36 fotos duplicadas/obsoletas, reaprovechadas 5 fotos válidas y generadas **14 fotos editoriales nuevas** (`512×512` JPEG), cubriendo **52 / 65 categorías**.
4. **Diseño responsivo de tarjetas en 3 bandas a ancho completo:** Validado en el **Samsung Galaxy J7 (`320dp`, `font_scale = 1.3`)** para evitar recortes:
   - Banda 1: recuadro nutricional azul sin fondo a ancho completo (`kcal`, `P`, `G`, `mg`) + corazón favorito.
   - Banda 2: foto cuadrada (`72×72dp`) + título (`13sp`) + etiqueta dorada de categoría (`10sp`, hasta 2 líneas, nunca cortada).
   - Banda 3: descripción de borde a borde (`11sp`, 2 líneas colapsada, ancho completo al expandir).
5. **Gestión de Categorías (`CategoriesActivity`) y Selector Híbrido de Imágenes:**
   - Creación, edición (nombre + foto con propagación automática a sus recetas), buscador, contador de recetas y filtrado rápido desde el listado principal.
   - **Selector híbrido:** búsqueda gratuita online en **Wikimedia Commons / Wikipedia** (hasta 10 resultados en cuadrícula 2×5 con sesgo culinario y estandarización automática offline `512×512` JPEG en `filesDir/category_images/` — **verificado y funcionando perfecto en Galaxy J7**), selector de **Galería del móvil**, carrusel offline de fotos incluidas y acceso a Google Imágenes.
6. **Nuevas funcionalidades de usuario (Room v6 con migraciones no destructivas):**
   - **Favoritos:** botón corazón en lista y detalle + filtro combinable en barra superior.
   - **Compartir receta:** texto formateado en español listo para WhatsApp o correo.
   - **Vídeos relacionados híbridos:** tercera sección en `DetailActivity` con búsqueda automática limpia en YouTube, guardado de enlace personalizado (diálogo con *Pegar del portapapeles* y *Borrar*) y receptor nativo `ACTION_SEND` (**«Guardar vídeo en Recipes»**) con confirmación rápida al compartir desde YouTube.

### Pendientes para la Sesión 2
1. **Depurar «Abrir en Google Imágenes» en Galaxy J7 real:** Comprobar en vivo qué comparte exactamente Google Imágenes / Chrome en Android 9 (y cómo regresa a la app) para dejar el flujo de importación desde Google Imágenes tan sólido y fluido como el de Wikimedia/Wikipedia.
2. **Completar el tratamiento general de fotografías (Lote 2 → 100% cobertura):**
   - Generar las **13 fotos faltantes:** `cat_flan`, `cat_mermelada`, `cat_vinagreta`, `cat_salsa_picante`, `cat_encurtidos`, `cat_especias`, `cat_quiche`, `cat_quinoa_cuscus`, `cat_legumbres`, `cat_calabaza`, `cat_verduras_asadas`, `cat_langosta`, `cat_salchichas`.
   - Renovar/desduplicar las **6 fotos existentes a mejorar:** `cat_bizcocho`, `cat_gambas`, `cat_calamar`, `cat_costillas`, `cat_cerdo_asado`, `cat_cordero`.
   - Revisión visual final de todas las categorías en el Galaxy J7.

---

## Sesión 2 — 2026-12-19: Cobertura 100% Fotográfica, Pulido Galaxy J7, Google Imágenes, Vídeos y «Dieta Vegana»

> **Listo para importar en Gemini Notebook («PROJECT: Recetas de Cocina»).**  
> **Dispositivo verificado en directo durante toda la sesión (Device Mirroring en Rabbit3):** Samsung Galaxy J7 2017 (`SM-J730F`, `320dp`, `font_scale = 1.3`).

### Logros completados y verificados en vivo en Galaxy J7
1. **Pulido de interfaz para pantallas compactas (`320dp`, fuente grande):**
   - **Diálogo Editar/Nueva categoría (`dialog_category_edit.xml`):** Botones **«Buscar online»** y **«Galería»** ajustados con reparto proporcional (`1.55 : 1`), altura uniforme (`42dp`), `maxLines="1"` y `autoSizeTextType="uniform"` (`9sp–12sp`) para que nunca se partan palabras.
   - **Listado de Categorías (`item_category.xml`):** Rediseñado con foto `54dp`, título `13.5sp` con **`maxLines="2"`**, contador `11.5sp` y botón editar compacto `36dp`. Todos los nombres compuestos se muestran enteros sin `...` y caben casi 6 categorías simultáneas en pantalla.
   - **Tarjetas de Recetas con títulos + categorías largas (`item_recipe.xml` + `bg_category_badge.xml`):** Fila 2 agrupada en un `LinearLayout` horizontal (`gravity="center_vertical"`) para eliminar definitivamente el solapamiento entre etiquetas doradas de 2 líneas y la descripción (verificado en *«Acelgas Marchitas Con Chalotes Y Vinagre»* y *«Mermelada Mixta de Cítricos»*). Radio de etiqueta afinado a `10dp`, `breakStrategy="balanced"` y `9.5sp`.
2. **Depuración integral de «Abrir en Google Imágenes» y verificación de YouTube en Galaxy J7:**
   - **Aislamiento de tareas (`AndroidManifest.xml`, `ReceiveImageActivity.kt`, `ReceiveVideoActivity.kt`):** Añadidos `taskAffinity=""`, `excludeFromRecents="true"`, `noHistory="true"` y `FLAG_ACTIVITY_NEW_TASK` + soporte `clipData` para que al compartir una foto desde Samsung Internet / Google Imágenes (o un vídeo desde YouTube) regrese siempre a la **misma instancia y tarea viva** de `Recipes` sin duplicar pantallas ni perder texto escrito.
   - **Extracción web reforzada (`WikimediaImageSearcher.kt`):** Soporte para `consent.google.com` / `google.com/url`, múltiples candidatos (`og:image`, `twitter:image`, `itemprop="image"`, **Schema.org JSON-LD `"image"`**), filtrado de logos/favicons y cabeceras `Referer` + `Accept-Language: es-ES`.
   - **Botón y pista visual (`dialog_online_images.xml`):** Botón **«Abrir en Google Imágenes»** ancho completo con guía clara debajo (*«En Google: mantén pulsada la foto → Compartir imagen → Recipes»*).
   - **Verificación real de YouTube:** Probado de extremo a extremo desde `DetailActivity` → app nativa YouTube → *Compartir* → *Más* → **«Guardar en Recipes»** → diálogo de confirmación rápida → retorno limpio a `DetailActivity` con botón actualizado a **«Ver vídeo guardado»**.
3. **Insignia visual de receta con vídeo guardado:**
   - Creado vector compacto [ic_video_badge.xml](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/drawable/ic_video_badge.xml) (`26×19dp` estilo vídeo rojo con borde blanco fino) superpuesto en la esquina inferior derecha de la foto en `item_recipe.xml` y vinculado dinámicamente en `RecipesAdapter.kt` (`!recipe.videoUrl.isNullOrBlank()`), sin restar espacio a la barra nutricional.
4. **Revisión visual integral y Cobertura Fotográfica al 100% (`66 / 66` categorías):**
   - Auditoría visual con hojas de contacto de las 65 categorías iniciales: 43 conservadas + **22 renovadas/creadas** (`13` faltantes + `6` malas/duplicadas + `3` mejorables), combinando fotografía editorial `512×512` (13 fotos) y selección visual verificada en Wikimedia Commons (9 fotos):
     - **Faltantes completadas (13):** `cat_mermelada`, `cat_vinagreta`, `cat_salsa_picante`, `cat_quinoa_cuscus`, `cat_legumbres`, `cat_verduras_asadas`, `cat_langosta`, `cat_salchichas`, `cat_flan`, `cat_encurtidos`, `cat_especias`, `cat_quiche`, `cat_calabaza`.
     - **Malas/duplicadas sustituidas (6):** `cat_bizcocho`, `cat_costillas`, `cat_calamar` (pulpo a la gallega), `cat_cordero`, `cat_gambas` (gambas al ajillo), `cat_estofado_res`.
     - **Mejoradas (3):** `cat_quesos`, `cat_risotto`, `cat_cerdo_asado`.
   - **0 fotos faltantes, 0 duplicadas, 0 placeholders.**
5. **Nueva categoría nº 66: «Dieta Vegana» (25 recetas 100% verificadas):**
   - Auditoría doble (etiqueta oficial `Vegan` de Epicurious + filtro estricto de 0 ingredientes de origen animal): detectadas 406 recetas sin ingredientes animales (119 etiquetadas `Vegan`).
   - Seleccionadas y verificadas ingrediente a ingrediente **25 recetas variadas y completas** (seitán, legumbres, sopas, verduras gourmet, ensaladas, desayuno y postres veganos) sin vaciar ninguna categoría donante (mínimo restante: 9 recetas).
   - Añadida foto propia `512×512` [cat_vegano.jpg](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/drawable/cat_vegano.jpg) (Buddha Bowl vegano cenital), actualizados `categorias.json` (**66 categorías**) y `recetas.json` (**2.384 recetas**), y añadida migración no destructiva **Room v7 (`MIGRATION_6_7`)** en `AppDatabase.kt` para conservar favoritos, vídeos y fotos personalizadas en dispositivos ya instalados.
   - **Corrección de caché local de Glide:** Añadido `DiskCacheStrategy.NONE` en cargas de recursos locales (`RecipesAdapter`, `CategoriesAdapter`, `DetailActivity`, `CategoriesActivity`) manteniendo la caché en RAM a 60fps y evitando para siempre cruces de miniaturas cuando AAPT2 renumera IDs al añadir nuevos drawables.
6. **Icono oficial de la app («Plato Minimalista») y APK Release firmado para distribución (2026-12-19):**
   - Diseñado e instalado el **Adaptive Icon vectorial** oficial ([ic_launcher_background.xml](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/drawable/ic_launcher_background.xml) degradado dorado `#FFCA28 → #F57C00`, [ic_launcher_foreground.xml](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/drawable/ic_launcher_foreground.xml) plato blanco con tenedor, cuchara y hoja de albahaca en zona segura `66dp`, más capa [ic_launcher_monochrome.xml](file:///F:/Android_Proyectos/RecipesApp/app/src/main/res/drawable/ic_launcher_monochrome.xml) para iconos temáticos Samsung One UI / Android 13+) y los 10 mipmaps PNG (`mdpi`–`xxxhdpi`, eliminados los `.webp` verdes por defecto).
   - Configurada firma local de producción en `app/build.gradle.kts` mediante `keystore/recipes-release.jks` + `keystore.properties` (excluidos de Git en `.gitignore`).
   - Compilado `:app:assembleRelease`, verificado criptográficamente con `apksigner` (esquema v2, RSA 2048) y publicada copia final **`RecipesApp-v1.0.apk`** (`~11,8 MB`) en `F:\Android_Proyectos\RecipesApp\release\` y en Google Drive (`I:\Mi unidad\AiRecipes\RecipesApp-v1.0.apk`) lista para instalar en el Samsung Galaxy A14 y distribuir a familiares y amigos.
7. **Commit y `push` a GitHub (2026-12-19):** Sincronizada la rama `origin/main` con la versión `v1.0` (icono oficial, configuración segura de firma y 66 categorías al 100%).

---

## Sesión 3 — 2026-12-20: Pulido tras pruebas en Galaxy A14, PDF Editorial, Modo «Ver vídeo» Integrado y Entrega Final v1.0

> **Listo para importar en Gemini Notebook («PROJECT: Recetas de Cocina»).**  
> **Copia publicada también en Google Drive:** `I:\Mi unidad\Recipes\bitacora_recipes.md` junto a `I:\Mi unidad\Recipes\RecipesApp-v1.0.apk`.

### Logros finales de la entrega v1.0
1. **Cabecera de receta blindada en `DetailActivity` (`activity_detail.xml`):**
   - Corregido el desplazamiento que se producía con categorías largas (*Mermeladas, Compotas y Chutneys*, *Quiches, Empanadas y Tartas Saladas*): la etiqueta dorada ahora vive dentro de un contenedor de ancho flexible (`weight="1"`, `maxLines="2"`, `breakStrategy="balanced"`) y los 3 botones (**editar categoría**, **favorito** y **compartir**) conservan su ancho reservado a la derecha, garantizando visibilidad total en cualquier móvil.
2. **Compartir receta en PDF Editorial A4 + enlace de vídeo aparte:**
   - Creado el generador nativo 100% offline `RecipePdfGenerator.kt` (`android.graphics.pdf.PdfDocument`, sin librerías externas) que genera una ficha de revista A4 optimizada (~`200 KB`, foto real redondeada a 150 DPI, cabecera morada/dorada con valoración, etiqueta de categoría, descripción, 4 cajas nutricionales, ingredientes con viñetas, preparación numerada con paginación automática y caja roja con el enlace de vídeo si existe).
   - Registrado `FileProvider` en `AndroidManifest.xml` + `res/xml/file_paths.xml` y actualizado `DetailActivity.kt` (`application/pdf` + `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION`) adjuntando el PDF `Receta_<Nombre>.pdf` y un mensaje breve limpio debajo con título, categoría y el **enlace clicable de YouTube** (si tiene vídeo guardado).
3. **Nuevo modo «Ver vídeo» integrado dentro de la app (`VideoPlayerActivity`):**
   - Integrada la librería oficial embebida `com.pierfrancescosoffritti.androidyoutubeplayer:core:13.1.0` en `app/build.gradle.kts`.
   - Creada `VideoPlayerActivity.kt` + `activity_video_player.xml` + tema `Theme.Recipes.VideoPlayer`: al pulsar **«Ver vídeo guardado»** en `DetailActivity`, el vídeo se reproduce directamente dentro de **Recipes** en pantalla negra limpia a tamaño completo (tanto vídeos verticales *Shorts* como horizontales `16:9`), sin comentarios ni interfaz de YouTube, con pantalla completa horizontal sin reiniciar el vídeo al girar (`configChanges`), soporte universal de URLs (`watch?v=`, `youtu.be/`, `/shorts/`, `/live/`, `/embed/`), botón discreto `YouTube` y respaldo automático a YouTube si el autor bloqueó la inserción embebida.
4. **Modo «Pantalla encendida al cocinar» (`DetailActivity.kt`):**
   - Añadido `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` en `DetailActivity` para que el teléfono no bloquee la pantalla mientras se siguen los ingredientes y pasos en la cocina (al salir de la receta se restaura el comportamiento normal).
5. **Estrategia documentada para expansión futura del recetario (`v1.1` / `v2.0`):**
   - Con **2.384 recetas únicas** (más de 6,5 años cocinando un plato distinto cada día), se decide lanzar esta `v1.0` sencilla y limpia como regalo navideño y recoger feedback real de familiares y amigos.
   - Arquitectura preparada para futuras importaciones masivas (ej. recetario español tradicional o recetas familiares) mediante normalización con IDs con prefijo propio, reclasificación automática (`reclassify_recipes.ps1`), inserción incremental no destructiva en Room (`INSERT OR IGNORE`) y actualización directa sobre la misma firma `keystore/recipes-release.jks` sin perder favoritos, vídeos ni categorías personalizadas.
6. **Entrega final v1.0 publicada:**
   - Recompilado `:app:assembleRelease` final, verificado criptográficamente con `apksigner` (esquema v2, RSA 2048).
   - Copiados en Google Drive (`I:\Mi unidad\Recipes\`): **`RecipesApp-v1.0.apk`** y **`bitacora_recipes.md`**.
   - Sincronizado commit final `v1.0` en GitHub (`origin/main`).

### Estado Final — Entrega Navidad v1.0
- **APK Release firmado y verificado:** `I:\Mi unidad\Recipes\RecipesApp-v1.0.apk` (copia local en `F:\Android_Proyectos\RecipesApp\release\RecipesApp-v1.0.apk`).
- **Bitácora para Gemini Notebook:** `I:\Mi unidad\Recipes\bitacora_recipes.md` (y `docs/bitacora_recipes.md` en GitHub).
- **Catálogo:** **66 categorías** (0 vacías) | **2.384 recetas únicas** | **100% de cobertura fotográfica real (0% placeholders)**.
- **Base de datos:** Room `2.8.5`, esquema **v7** con migraciones no destructivas `4→5→6→7`.
- **Identidad visual:** Icono oficial **«Plato Minimalista»** (Adaptive Icon + monochrome + mipmaps `mdpi`–`xxxhdpi`).
- **Dispositivos validados:** Emulador API 36.1, Samsung Galaxy J7 (API 28) y pruebas en Samsung Galaxy A14.
