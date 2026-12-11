# Портування на інші версії Minecraft і завантажувачі

Стан на 07.12.2026. Підтримуються 26.1.x, 26.2, 26.3, 1.21.1 і 1.20.1 (Fabric) і 26.1.x, 26.2, 26.3, 1.21.1 (NeoForge; 26.x поки
з коротким набором тестів, розділ «NeoForge 26.x»); 1.21.1, 1.20.1 і NeoForge 1.21.1 збираються з тих самих спільних джерел, що й 26.x (розділи «1.21.1», «1.20.1» і «NeoForge» нижче).

## Структура

```
core/              чиста логіка: без Minecraft, без завантажувача (компілюється з --release 17; Gson, SLF4J, ASM)
  src/main/java      пакети net.shattergui.* (ті самі імена, що й раніше), інтерфейси платформи — net.shattergui.platform
  src/main/resources assets/shatter_gui: мови, ефекти, шаблони, приклади, themes.json, іконка
  src/contract/java  контракт PlatformScreen: компілюється лише з core, у jar не потрапляє
  src/test/java      юніт-тести (усі 85 колишніх)
platform-26-shared/ спільний код усіх 26.x: усе, що залежить від гри, але не від епохи; game tests (src/gametest). Не модуль
platform-26.1-era/, platform-26.2-era/, platform-26.3-era/ адаптери епохи, спільні для Fabric і NeoForge; у 26.2 і 26.3 ще source-renames.txt. Не модулі
platform-26/       Minecraft 26.1.x + Fabric (один jar для 26.1, 26.1.1, 26.1.2; компілюється проти 26.1.2)
platform-26.2/     Minecraft 26.2 + Fabric
platform-26.3/     Minecraft 26.3 + Fabric
platform-gt-shared/ каркас ігрових тестів без Fabric gametest API, спільний для 1.21.1, 1.20.1 і NeoForge. Не модуль
platform-gl-shared/ адаптери епохи OpenGL-рендеру 1.21.1 і 1.20.1 (імена API 1.21.1) і їхня частина тестового шару. Не модуль
platform-1.21.1/   Minecraft 1.21.1 + Fabric: лише build.gradle і gradle.properties (усе з 26-shared + gl-shared)
platform-1.20.1/   Minecraft 1.20.1 + Fabric: перейменування 1.21.1 → 1.20.1 і свої адаптери (вершини, кадр, фон)
platform-neoforge-shared/ шар NeoForge: адаптери імен Fabric Loader/API, точка входу, neoforge.mods.toml, тестовий мод. Не модуль
platform-1.21.1-neoforge/ Minecraft 1.21.1 + NeoForge (ModDevGradle): build.gradle, gradle.properties, accesstransformer.cfg
platform-neoforge-26-shared/ шар NeoForge для 26.x: точка входу, ScreenEventsMixin, тестовий шар на API 26.x. Не модуль
platform-26-neoforge/, platform-26.2-neoforge/, platform-26.3-neoforge/ NeoForge 26.x: build.gradle, gradle.properties (у 26.3 і тестовий ввід SDL)
```

Core не має власного jar: кожен platform-модуль компілює `core/src/main/java` ще раз разом зі своїм кодом (своя Java,
свої бібліотеки гри) і пакує у свій jar. Окрема збірка `:core` гарантує, що core компілюється без Minecraft узагалі
(на класшляху лише Gson 2.10 і SLF4J 2.0.1 — ті, що в 1.20.1, найстаріші серед підтримуваних версій), а задача `checkNoMinecraft`
падає, якщо в core з'явиться `net.minecraft`, `com.mojang`, `net.fabricmc`, `org.spongepowered`, `org.lwjgl`,
`net.irisshaders` навіть у повному імені чи коментарі.

Як core знаходить платформу: `Platform.get()` (ліниво, `ServiceLoader`, файл
`META-INF/services/net.shattergui.platform.Platform` у platform-модулі). Тому неважливо, хто перший торкнеться core
(точка входу, mixin, Mod Menu).

Екрани. Ігрові тести (і Mod Menu, і ваніль) працюють з екранами мода як з `Screen` гри (`instanceof`,
`mouseClicked(MouseButtonEvent)`), тож `UiScreen`, `ShatterConfigScreen`, `FxEditorScreen` мусили лишитись справжніми
екранами гри з тими самими іменами. Рішення — «expect/actual»: core-класи наслідують `net.shattergui.platform.PlatformScreen`,
якого в core немає. Кожна платформа дає свій клас з цим іменем поверх свого `Screen`
(`platform-26/.../PlatformScreen.java`, `platform-gl-shared/.../PlatformScreen.java`), що перекладає кадр і введення гри
на мову core (`renderUi(GuiDrawing…)`, `uiMouseClicked(x, y, button)`, `uiKeyPressed(KeyInput)` …).
Що саме core може використовувати з цього класу, задає копія-контракт у `core/src/contract/java`: core компілюється
лише проти неї.

## Збірка

```
./gradlew dist                       # jar-и для випуску: 26.1.x, 26.2, 26.3 начисто в dist/ і dist/SHA256SUMS.txt (лише звідти)
./gradlew build                      # core (+ юніт-тести, checkNoMinecraft) і 26.1.x
./gradlew build -Pmc=1.21.1          # core і заготовка 1.21.1
./gradlew build -Pmc=26.2             # 26.2
./gradlew build -Pmc=26.3             # 26.3
./gradlew build -Pmc=all             # усі по черзі (на слабкій машині — краще по одній)
./gradlew :platform-26:runClientGameTest [-PspatialGui=1.10.1] [-Pshaders -PshaderPack=…] [-PtestOnly=…]
./gradlew :platform-26.3:runClientGameTest -Pmc=26.3 [-PgraphicsBackend=vulkan]
./gradlew runVersionMatrix --no-daemon [-PshaderPack=…]    # скорочений набір на всіх версіях, docs/TEST_MATRIX.md
```

`settings.gradle` підключає лише вибрані platform-модулі (`-Pmc`, типово 26.1; `26.1.1` і `26.1.2` — той самий модуль), тож Loom ніколи не налаштовує дві
версії Minecraft за один запуск. Ім'я jar: `shatter-gui-<mod_version>+mc<minecraft_version>-<mod_loader>.jar`, версія
мода всередині (`fabric.mod.json`, «Про мод») лишається `mod_version`. Версії гри, завантажувача, Fabric API і Java —
у `platform-*/gradle.properties`; спільні (мод, Loom) — у кореневому `gradle.properties`.

## Вибір інструмента

| | Stonecutter (± Stonecraft) | Architectury | Простий multi-module (вибрано) |
|---|---|---|---|
| Що це | Gradle-плагін: один `src/`, на кожну версію — підпроєкт, код перемикається коментарями `//? if >=1.21.5 {` (Stonecraft — надбудова з готовим налаштуванням Loom/NeoForge і публікацією) | Свій форк Loom + `common`/`fabric`/`neoforge` модулі (і, за бажанням, Architectury API) для кількох завантажувачів однієї версії | Gradle-підпроєкти: `core` без гри, `platform-<версія>[-<завантажувач>]` з грою; Fabric Loom 1.15 з двома id плагіна |
| Відмінності версій | Розкидані умовними блоками по спільних файлах (саме те, чого ця задача уникає) | Не розв'язує: одна версія гри на збірку, мультиверсія — гілками або разом зі Stonecutter | Ізольовані в `platform-*`, спільне — в `core`, межа — інтерфейси |
| 26.1.2 ↔ 1.21.1 | Різниця тут — не рядки, а цілі підсистеми: `GuiGraphicsExtractor` + `GuiRenderState` проти негайного `GuiGraphics`, `GpuDevice`/`CommandEncoder` проти OpenGL-`RenderTarget`, `SubmitNodeCollector`, `KeyEvent`-записи проти чисел. Умовні блоки в `ShardRenderer`, `ScreenCapture`, `OnTopPass` зробили б їх нечитабельними | Не допомагає (питання версій, а не завантажувачів) | Кожна версія має власні `render/`, `capture/`, `mixin/` |
| Ремап | Сам по собі ні; Loom усередині | Свій Loom; підтримка 26.x без обфускації не перевірялась | Loom 1.15.5 має і `net.fabricmc.fabric-loom` (26.x без обфускації), і `net.fabricmc.fabric-loom-remap` (1.21.1 з мапінгами Mojang) — перевірено в `META-INF/gradle-plugins` jar-а Loom |
| Нові залежності | Плагін (останній 0.9.8 на maven.kikugie.dev) | Форк Loom (останній 1.17-SNAPSHOT на maven.architectury.dev), можливо API як залежність для гравців | Жодних |
| NeoForge згодом | Через Stonecraft | Природно | Модуль `platform-26-neoforge` (ModDevGradle) з тим самим `core`; mixin-и й події — свої |

Вибрано простий multi-module: він єдиний ізолює відмінності версій у модулях, а не в коментарях, не додає залежностей і
працює з тим Loom, що вже є. Якщо колись знадобиться багато сусідніх версій (1.21.1, 1.21.4, 1.21.5 …), де платформи
відрізняються на кілька рядків, Stonecutter можна додати *всередині* одного platform-модуля, не чіпаючи core.

## (a) Чиста логіка — `core`

Жоден клас нижче не імпортує Minecraft, завантажувач, Iris чи Spatial GUI (перевіряє збірка). Те, що їм треба від гри,
вони отримують через `net.shattergui.platform`.

| Пакет | Класи | Що це |
|---|---|---|
| `fx` | `FxDef`, `FxParser`, `FxSchema`, `FxProblems`, `FxLimits`, `FxIOException`, `FxPackage`, `Node`, `Value`, `Easing`, `Gradient`, `Fracture`, `FxSimulation` | Формат ефектів schema 2, парсер і валідація (шляхи JSON), криві й градієнти, розбиття (voronoi, grid, радіальне …), симуляція уламків як математика в площині зображення (рух, модулі, зіткнення, частинки-«спрайти», звуки як події) |
| `fx.game` | `FxTextures`, `FxRun`, `FxFiles` | Текстури ефекту (перевірка PNG, ліміти, яскравість масок; GPU — через `UiTextures`), запуск симуляції з налаштуваннями гравця (спільний для світу й прев'ю), теки ефектів і коди обміну |
| `params` | `Param`, `Params`, `ParamValues`, `ParamStore`, `Preset`, `Quality`, `OpenTiming`, `BundledParams` | Реєстр параметрів, пресети, якість, тривалість відкриття |
| `config` | `ShatterConfig`, `Themes`, `ScreenKeys` | Модель конфігу (`config/shatter_gui.json`, міграції), тематичні правила |
| `config.screen` | `ShatterConfigScreen`, `SettingRow`, `ParamUi`, `Thumb` | Екран налаштувань: вкладки, картки ефектів, екрани, «Про мод», власні ефекти |
| `custom` | `CustomEffectDef` | Власний ефект schema 1 (база + параметри + частинки/звуки), читання, запис, коди |
| `editor` | `FxEditor`, `FxDoc` (документ, undo/redo знімками), `Timeline`, `CurveEditor`, `GradientEditor`, `ColorPicker`, `Inspector`, `LayerPanel`, `EffectFiles`, `EditorState`, `EditorChecks`, `TextureLibrary`, `Templates`, … (31 клас) | Візуальний редактор ефектів |
| `ui` | `Widget`, `UiScreen`, `Ui`, `Draw`, `Container`, `ScrollView`, `TextField`, `Dropdown`, `Slider`, `Section`, `Theme`, `Icon`, `Anim`, `Reveal`, `MouseGuard`, … (30 класів) | Бібліотека UI: розкладка, фокус, оверлеї, підказки, стійкість до збоїв віджетів |
| `ui.preview` | `Sim`, `GlassSim`, `BurnSim`, `FlySim`, `DissolveSim`, `VortexSim`, `ReversedSim`, `FxSim`, `ExtrasSim`, `Sims`, `Scene`, `PreviewPlayer`, `SamplePainter`, `SampleImage` | 2D-прев'ю ефектів, намальовані зразки інтерфейсів |
| `debug` | `ShatterProfiler`, `CloseWatchdog` | Профіль і сторож часу закриття |
| — | `ShatterMod` (id і лог), `ModKeys` (що роблять клавіші, головний вимикач), `effect.EffectIds`, `effect.ShardTint`, `shatter.ImageRect` | |
| `platform` | інтерфейси (нижче) | Межа з грою |
| ресурси | `assets/shatter_gui/lang/*.json` (12 мов), `effects/*.json` (27), `editor/templates`, `examples`, `themes.json`, `icon.png` | Переклади й дані однакові для всіх версій |

## (b) Залежить від версії — `platform-26-shared` і `platform-26*`

Позначки: **R** рендер (blaze3d, `RenderType`, `RenderPipeline`, `SubmitNodeCollector`), **G** малювання GUI
(`GuiGraphicsExtractor`, `GuiRenderState`), **C** захоплення екрана (GPU-копії), **M** mixin, **I** введення
(`KeyEvent`, `MouseButtonEvent`, `KeyMapping`, події Fabric), **P** частинки, **S** звуки, **Rg** реєстри (`Identifier`,
`BuiltInRegistries`), **Rs** ресурси (`ResourceManager`), **K** ключі керування, **W** світ (`ClientLevel`, блоки, `Vec3`,
камера), **F** Fabric API/Loader, **Ir** Iris, **Sp** Spatial GUI. «Висока» чутливість — змінювалось між 1.21.1 і 26.1
(перевірено за офіційними мапінгами 1.21.1 і javap 26.1.2), «середня» — ті самі ідеї, інші імена/сигнатури, «низька» —
стабільний API.

| Клас | Що робить | Залежності | Чутливість |
|---|---|---|---|
| `ShatterGuiClient` | точка входу: порядок ініціалізації, тік, `LevelRenderEvents.COLLECT_SUBMITS` | F, R, Rs, Rg | висока (події рендера Fabric інші в 1.21.1) |
| `ShatterKeys` | реєстрація `KeyMapping` у своїй категорії, опитування | K, I, F | середня (`KeyMapping.Category`, `KeyMappingHelper` — нові в 26.1; у 1.21.1 категорія-рядок і `KeyBindingHelper`) |
| `ScreenRules` | ключ екрана (тип меню, класи), які екрани ніколи не розбиваються | G, Rg | середня |
| `capture.ScreenCapture`, `capture.CapturePool` | кадр закриття: GUI на прозорий таргет, `copyTextureToTexture` у слот пулу | C, R, G, W | висока (`GpuDevice`, `CommandEncoder`, `GpuTexture` у 1.21.1 немає) |
| `render.ShardRenderer` | вершини уламків, освітлення на CPU, типи для Iris | R, W, F | висока |
| `render.ShardRenderTypes` | свій `RenderPipeline` (premultiplied) через accessor | R, M | висока (`RenderPipelines` у 1.21.1 немає; одноіменний `RenderPipeline` 1.21.1 — інший клас) |
| `render.OnTopPass`, `render.DecorRenderer`, `render.WaveDecor` | «поверх блоків» (свій прохід після світу), накладки schema 2 | R, W | висока |
| `mixin.*` (10) | `MinecraftMixin` (тригер на `setScreen`), `GameRendererMixin` (кадр захоплення, матриці, прохід), `ScreenMixin` (фон), `GuiRenderStateMixin`, accessor-и | M + R/G | висока: цілі й дескриптори свої в кожній версії |
| `compat.spatial.*` (8) | площина Spatial GUI (міст, детектор, mixin-plugin, accessor-и) | Sp, M, C, R | висока (Spatial GUI для 1.21.1 — інший jar; перевіряти javap) |
| `compat.iris.*` | `IrisApi.isShaderPackInUse` | Ir, F | низька (публічний API) |
| `compat.modmenu.ShatterModMenu` | кнопка налаштувань | Mod Menu API | низька (інша версія Mod Menu) |
| `effect.*` (13) | вбудовані ефекти (скло, горіння, політ, розчинення, вихор), реєстр `ShatterEffects`, `ReversedEffect` (запис і відтворення назад), `EdgeTransition` | W, P, S | середня (`Vec3`, `RandomSource`, `ClientLevel` стабільні; частинки й звуки — через `EffectParticles`/`EffectSounds`) |
| `effect.EffectParticles`, `effect.EffectSounds` | спавн частинок (масштаб за відстанню), UI-звуки | P, S | середня |
| `mixin.SingleQuadParticleAccessor` | альфа частинок горіння | M, P | висока (у 1.21.1 поле `alpha` у `Particle`, не в `SingleQuadParticle`) |
| `shatter.*` (8) | `ShardManager` (хвилі, ліміти, тік), `ShardInstance` (фізика, зіткнення), `ShardMesh`, `BlockCollision`, `CameraPlane`, `ShardPlane`, `ShardSource`, `EffectClock` | W, R (частково), JOML | середня |
| `fly.*` (5) | політ у блок/з блока, джерело (скриня, сутність), відкриття-збирання | W, I, G, F | середня–висока (`UseBlockCallback`, `ScreenEvents`) |
| `fx.game.DataEffect`, `fx.game.DataWave`, `fx.game.FxEffects` | schema 2 у світі (уламки, частинки, звуки з реєстрів), завантаження з тек/пакетів/ресурспаків | W, P, S, Rg, Rs, F | середня |
| `custom.CustomEffect`, `custom.CustomEffects` | schema 1 у світі, завантаження | W, P, S, Rg, Rs | середня |
| `config.ScreenCatalog`, `config.screen.ScreenIcons`, `config.screen.PreviewRunner` | бачені екрани (назви модів — Loader), іконки (предмети, іконки модів), прев'ю ефекту у світі | G, F, Rg | середня |
| `ui.preview.RealPreview` | справжні ванільні екрани в текстуру для прев'ю | C, G, R, W | висока |
| `debug.FrameAudit` | аудит кадрів для тестів | G | середня |
| `platform.PlatformScreen`, `platform.impl.*` (13) | реалізація інтерфейсів core для 26.1.2 (нижче) | усі | висока — це і є версійна частина UI |

## Інтерфейси платформи (`core/src/main/java/net/shattergui/platform`)

`Platform` — точка доступу; кожен метод повертає один сервіс. Реалізація 26.1.2 лише пересилає виклики класам, що
робили цю роботу до появи core (`platform-26/.../platform/impl`).

| Інтерфейс | Що покриває | 26.1.2 | Хто з core викликає |
|---|---|---|---|
| `GuiDrawing` (+ `UiPose`, `UiRect`, `UiItem`, `UiTexture`) | прямокутники, градієнти, рамки, текст, іконки предметів, матриця, scissor, шари, трикутники з текстурою | `GuiDrawing26` над `GuiGraphicsExtractor` (трикутники — власний `GuiElementRenderState`, як раніше в `Draw`) | `ui.Ui`, `ui.Draw`, усі віджети |
| `Text`, `Texts`, `UiFont`, `TextLine` | переклади (з аргументами, ліниво), літерали, шрифт: ширина, обрізання, перенос | `ComponentText` (обгортка `MutableComponent`), `Texts26` | увесь UI, редактор, налаштування |
| `KeyInput`, `CharInput`, `Keys` | клавіші й символи; коди GLFW (звірено з `InputConstants` 26.1.2) | `Input26` (кожна відповідь — від `KeyEvent` гри) | віджети, `UiScreen` |
| `PlatformScreen` (клас, контракт) | екран гри, на якому стоять екрани core | `platform/PlatformScreen` над `Screen` | `UiScreen` |
| `UiTextures` | намальовані зразки, PNG-декодер гри, завантаження на GPU, звільнення | `UiTextures26` (`NativeImage`, `DynamicTexture`, `TextureManager`) | `SampleImage`, `FxTextures` |
| `ScreenCapture` | захоплення (скасування очікуваного), справжнє прев'ю екранів, ефект у світі з редактора | `Capture26` → `capture.ScreenCapture`, `RealPreview`, `PreviewRunner` | `ShatterConfigScreen`, `FxEditor`, `PreviewPane`, `SampleImage`, `ModKeys` |
| `ShardRenderer` | уламки у світі (зараз: скинути всі) | `ShardManager::clear` | `ModKeys.setEnabled` |
| `InputHooks` | хуки екранів і використання блоків (зараз: зупинити виліт) | `FlyOpen::stop` | `ModKeys.setEnabled` |
| `SpatialGuiBridge` | Spatial GUI (зараз: скасувати очікуване розбиття площини) | `SpatialGuiCompat::cancelPending` | `ModKeys.setEnabled` |
| `ShaderCompat` | шейдерпак увімкнено | `IrisCompat::shaderPackInUse` | поки ніхто з core (рендер у platform-26 кличе `IrisCompat` напряму) — контракт для наступного кроку |
| `ParticleSpawner` | реєстр частинок без опцій, налаштування частинок гравця | `Registries26.Particles` (+ `EffectParticles.allowed`) | `CustomEffectDef`, `Inspector`, `EditorChecks` |
| `SoundPlayer` | клік кнопки, клік закриття, реєстр звуків, програвання | `Registries26.Sounds` | `Widget`, `Inspector`, `CustomEffectDef`, `EditorChecks` |
| `KeyBindings` | реєстрація клавіш (що вони роблять — `ModKeys` у core) | `ShatterKeys` | `ModKeys.register` |
| `ConfigPaths` | тека конфігу | `FabricLoader.getConfigDir()` | `ShatterConfig`, `FxFiles` |
| `EffectCatalog` | реєстр ефектів, як його бачать налаштування й редактор: списки, імена, schema 2 (дані, коди, імпорт, перезавантаження, тестова збірка), schema 1 | `Effects26` → `ShatterEffects`, `FxEffects`, `CustomEffects` | налаштування, редактор, прев'ю, `ModKeys` |
| `GameInfo` | бачені екрани, моди (метадані), іконки екранів, світ/екран є, показати екран, action bar | `Game26` | налаштування, `ModKeys` |
| `Desktop` | буфер обміну, відкрити теку, масштаб GUI | `Game26` | `TextField`, редактор, налаштування, `Ui.smallScale` |

Найважче розділялись:
- `ShatterConfigScreen` (1931 рядок, посилався на 17 ігрових класів: реєстр ефектів, schema 1/2, каталог екранів,
  іконки, справжнє прев'ю, прев'ю у світі, Loader-метадані, `ConfirmLinkScreen`, клавіші) — звідси `EffectCatalog`,
  `GameInfo`, методи `PlatformScreen` (`inWorld`, `runLater`, `showScreen`, `currentScreen`, `confirmLink`).
- `UiScreen`: щоб ігрові тести й Mod Menu й далі бачили справжній `Screen`, знадобився контракт `PlatformScreen`.
- `Draw.triangles` (власний елемент `GuiRenderState`, межі через матрицю, scissor) — переїхав у `GuiDrawing26` цілком;
  у core лишились премультиплікація й виклик.
- `DataEffect`/`FxTextures`: дані ефекту й текстури потрібні і світу, і прев'ю. Чисте (`FxTextures`, `FxRun.simulate`,
  `FxFiles`) пішло в core, `DataEffect` у platform-26 реалізує `EffectCatalog.Data`.
- `CustomEffectDef`: записи частинок і звуків тримали `Identifier`/`SimpleParticleType`; тепер рядок id (як його пише
  гра) + непрозорий об'єкт типу частинки від `ParticleSpawner`.

Що лишилось у platform-26 і чому: ефекти у світі (`effect`, `shatter`, `fly`, `fx.game.DataEffect/DataWave`,
`custom.CustomEffect`) — це ~6 тис. рядків фізики, де `Vec3`, `RandomSource`, `ClientLevel` (форми блоків для зіткнень),
частинки й звуки гри йдуть через кожен метод. Їх перенесення в core означало б замінити генератор випадкових чисел і
векторну арифметику по всьому коду — ризик непомітно змінити поведінку (порядок викликів `random` визначає вигляд
кожного ефекту), а користі для 1.21.1 мало: `Vec3`, `RandomSource`, `Mth`, `ClientLevel` у 1.21.1 ті самі. Тому для
1.21.1 цей шар найпростіше скопіювати з platform-26 і правити точково; наступний крок — винести його в спільний модуль
`platform-common` для версій із тим самим API світу (або в core з `ShardRenderer`/`ParticleSpawner`/`SoundPlayer`
як повними інтерфейсами).

## 1.21.1: ті самі джерела, власні адаптери (29.11.2026)

`platform-1.21.1` не має власної копії логіки. Збірка (`gradle/shared-sources.gradle`) бере `platform-26-shared/src/main` і
`src/gametest`, проганяє їх через `source-renames.txt` (+ `source-renames-gametest.txt` для тестів) і кладе в
`build/generated/shared/<частина>/<тип>`. Файл модуля з тим самим шляхом **заміняє** спільний, `shared-excludes.txt` прибирає
спільні файли, яких 1.21.1 не потрібно (міксини двофазного GUI 26.x). Правило без дужок — ціле слово (і з крапками, і зі
слешами в рядках міксинів), правило з `(` або з крапкою на початку — буквальна заміна; стрілка — останнє ` -> ` у рядку.

Що 1.21.1 заміняє (усе тепер у `platform-gl-shared/src/main/java`, див. «1.20.1» нижче):

| Шар | Файли | Як на 1.21.1 |
|---|---|---|
| Адаптер гри | `platform/impl/Mc26` (та сама назва, що в 26.x) | `Minecraft#screen`, FOV через `GameRenderer#getFov` (invoker), `GlUtil` для діагностики |
| UI-адаптери | `platform/impl/*26`, `PlatformScreen`, `impl/input/*` | імена 26.x, щоб спільні `ScreenIcons`, `PlatformImpl` компілювались без змін; записи подій вводу 26.x для тестів |
| Захоплення | `capture/ScreenCapture`, `CapturePool`, `TextureFormat` (заглушка) | старий екран малюється в `TextureTarget` (без читання з GPU), межі — `BufferBuilderMixin`, альфа — `GlStateManagerMixin`; копія площини Spatial — blit FBO→FBO |
| Рендер | `render/OnTopPass`, `ShardRenderTypes`, `FrameHooks`, `LevelRenderContext`, `SubmitNodeCollector`, `GpuBufferSlice` | спільні `ShardRenderer` і `DecorRenderer` працюють через тонкі класи з іменами API 26.x; «у світі» малюється на `WorldRenderEvents.AFTER_ENTITIES` (до води), поверх — на `END` (до руки, яку гра малює з чистою глибиною); перший кадр закриття — одразу після захоплення перед HUD; відкриття — після `Screen#renderWithTooltip` |
| Шви | `fly/FlatPose` (`PoseStack`), `fly/ScreenInputBlock` (без drag у Fabric API 0.116) | |
| Прев'ю | `ui/preview/RealPreview` | екран малюється у власний `TextureTarget` перед HUD |
| Spatial GUI | `compat/spatial/SpatialGuiProbe` | імена класів гри перекладаються з intermediary через `MappingResolver`: у проді дескриптори класів Spatial — intermediary |
| Міксини | `mixin/*` | `ScreenChangeMixin` (як у 26.1), `GameRendererMixin` (HUD, після екрана, радіус розмиття в `processBlurEffect`), `ScreenMixin` (`render*Background` 1.21.1) |

Тести: Fabric API для 1.21.1 не має клієнтських gametest, тому `platform-gl-shared/src/gametest/.../gt` відтворює ту підмножину
API, яку беруть спільні сценарії (`ClientGameTestContext`, `TestInput`, `TestSingleplayerContext`, …), з тією самою моделлю,
що у Fabric: тест у своєму потоці, клієнт зупиняється на початку кожного `Minecraft#tick`, рівно один тік на кадр, розмір
вікна підміняється без зміни вікна ОС, фокус вікна вважається наявним. На 1.21.1 `partialTick` у кроковому режимі
фіксовано 0 (у 26.x він залежить від реального часу). Заміняються лише `McTest`, `Pixels`, `FrameView`.

## 1.20.1: шар `platform-gl-shared` (03.12.2026)

Усе, що було в `platform-1.21.1/src`, перенесено (`git mv`, ті самі шляхи й імена API 1.21.1) у `platform-gl-shared`, разом
із `source-renames*.txt` і `shared-excludes.txt`. Модулі 1.21.1 і 1.20.1 мають однаковий `build.gradle` (плагін Loom з remap і
`gradle/platform-gl.gradle`). `gradle/shared-sources.gradle` збирає шари по черзі: `platform-26-shared`, потім
`platform-gl-shared`, потім `src` модуля; файл пізнішого шару з тим самим шляхом заміняє попередній. Правила перейменування
читаються спершу з gl-shared (26.x → 1.21.1), потім із модуля (для 1.20.1: 1.21.1 → 1.20.1), і діють на обидва спільні шари;
`shared-excludes.txt` з gl-shared і з модуля прибирають файли з усіх шарів. Якщо в модулі є
`src/main/resources/shatter_gui.accesswidener`, збірка його підключає і дописує в `fabric.mod.json`.

Спільний код 26.x і `core` пишуться з API Java 17 (`Clamp.of` замість `Math.clamp`, `get(0)`/`Lists.last` замість
`getFirst/getLast`, без switch-шаблонів), `core` компілюється проти Gson 2.10 і SLF4J 2.0.1. Модулі 26.x і далі збираються
своєю Java (25), 1.21.1 — `--release 21`, 1.20.1 — `--release 17` (`java_version` у `gradle.properties`, і він же в
`fabric.mod.json`, `"java": ">=…"`). Міксини — `compatibilityLevel` `JAVA_17`.

Щоб 1.20.1 не копіював файли gl-shared цілком, місця, де 1.20.1 інший, винесено в маленькі класи, які модуль заміняє:

| Що | gl-shared (1.21.1) | platform-1.20.1 |
|---|---|---|
| Буфери вершин і model-view проходу «поверх» | `render/GlBuffers` (`ByteBufferBuilder`, `MeshData`, `Matrix4fStack`, `processBlurEffect`) | `BufferBuilder`, `RenderType.end(builder, VertexSorting)`, `PoseStack`; розмиття немає |
| Трикутники GUI (картинки ефектів у редакторі) | `platform/impl/GuiTriangles` (`addVertex`) | `vertex().uv().color().endVertex()`, `BufferUploader.drawWithShader` |
| Вершини 1.21 у спільному коді | — | `render/VertexSink`: `addVertex/setColor/setUv/setOverlay/setLight/setNormal` поверх `VertexConsumer` 1.20.1, елементи в порядку формату; правило `VertexConsumer -> VertexSink` |
| Прокрутка | `Screen#mouseScrolled(x, y, h, v)` | `platform/impl/ScrollScreen`: одна вісь `mouseScrolled(x, y, delta)` переводиться у двоосьову; правило ставить його батьком `PlatformScreen` |
| Межі намальованого | `mixin/BufferBuilderMixin` (`addVertex`) | той самий міксин на `endVertex` (позиція — перші 8 байт вершини) |
| Кадр, HUD | `mixin/GameRendererMixin` (`DeltaTracker`) | `render(float, long, boolean)`, `Gui#render(GuiGraphics, float)`, `getDeltaFrameTime()` |
| Фон екрана | `mixin/ScreenMixin` (`renderTransparentBackground`, `renderBlurredBackground`, `renderMenuBackground`) | лише `renderBackground(GuiGraphics)`: градієнт згасає з ефектом, розмиття немає |
| Доступ | — | `shatter_gui.accesswidener` (`RenderType$CompositeRenderType`, `$CompositeState`) |
| Звуки ефектів | — | `platform/impl/SoundAliases`: звуки, яких немає в 1.20.1, замінюються схожими (зараз один: `block.copper_bulb.turn_off` → `block.stone_button.click_off`) |
| Тести | `test/mixin/MinecraftTickMixin` + `DeltaTrackerTimerAccessor` | `Timer#advanceTime` (`partialTick` = 0 у кроковому режимі), без `DeltaTracker` |

Решту відмінностей закривають рядки `platform-1.20.1/source-renames.txt` (`new ResourceLocation(...)`, `getFrameTime()`,
`ConfirmLinkScreen.confirmLinkNow(url, parent, true)`, `GenericDirtMessageScreen`, без `Items.CRAFTER`,
`getAbilities().instabuild`, `WorldRenderContext.matrixStack()`), тести — `source-renames-gametest.txt`. Порядок правил
важливий: модульні правила бачать текст уже після правил gl-shared (тобто імена 1.21.1).

## NeoForge (06.12.2026)

### Версії й інструмент збирання

Дані з `maven.neoforged.net` (метадані від 02.12.2026) і шаблонів NeoForgeMDKs.

| Minecraft | NeoForge (остання) | Чим збирати | Стан у нас |
|---|---|---|---|
| 1.21 | 21.0.167 | ModDevGradle | той самий jar, що й 1.21.1 (`[1.21,1.21.1]`), див. нижче |
| 1.21.1 | 21.1.268 (стабільна, її ж бере MDK-1.21.1) | ModDevGradle 2.0.149 | `platform-1.21.1-neoforge`, готово |
| 26.1, 26.1.1, 26.1.2 | 26.1.2.130 (26.1.0.x і 26.1.1.x були `-beta`) | ModDevGradle 2.0.149 | `platform-26-neoforge`, короткий набір |
| 26.2 | 26.2.0.95 | ModDevGradle 2.0.149 | `platform-26.2-neoforge`, короткий набір |
| 26.3 | 26.3.0.119 | ModDevGradle 2.0.149 | `platform-26.3-neoforge`, короткий набір |

ModDevGradle, а не NeoGradle (7.1.39 теж існує): MDG — типовий інструмент у шаблонах NeoForge для всіх цих версій, простіший і
швидший (готує гру через NeoFormRuntime один раз у кеш Gradle), runs описуються так само, як `loom.runs`. Одна версія MDG
підходить і для 1.21.1, і для 26.x, тож модулі 26.x візьмуть той самий `gradle/platform-neoforge.gradle`.

Співіснування з Loom: обидва плагіни оголошено в `pluginManagement` у `settings.gradle` (версія MDG — `moddev_version` у
кореневому `gradle.properties`), а кожен модуль застосовує свій. `-Pmc=` і далі вмикає лише вибрані модулі (`-Pmc=1.21.1-neoforge`),
тож Loom і MDG не налаштовуються в одному запуску; `dist` і `verifyDist` і так запускають окремий Gradle на кожен модуль.

### Як зібрано

```
platform-neoforge-shared/   шар NeoForge для всіх модулів NeoForge (не модуль): адаптери імен Fabric, точка входу, метадані, тестовий мод
platform-1.21.1-neoforge/   Minecraft 1.21.1 + NeoForge: build.gradle, gradle.properties, accesstransformer.cfg
```

Модуль збирається тим самим `gradle/shared-sources.gradle`, що й `platform-1.21.1`, з одним шаром більше: `platform-26-shared` →
`platform-gl-shared` → `platform-neoforge-shared` → `src` модуля (`ext.extraSharedLayers`). Правила перейменування: спершу gl-shared
(26.x → 1.21.1), потім `platform-neoforge-shared/source-renames.txt` (Fabric → NeoForge). `shared-excludes.txt` шару прибирає
`compat/modmenu/ShatterModMenu.java` і `fabric.mod.json`. Жоден спільний файл не змінено, тому jar-и Fabric лишились побайтово тими
самими (крім коміту й часу збирання). Jar: `shatter-gui-<версія>+mc1.21.1-neoforge.jar` (задача `jar`, без remap: NeoForge 1.21.1
працює з іменами Mojang і в проді).

### Що залежало від Fabric і чим замінено

| Що | Fabric | NeoForge 1.21.1 | Як у коді |
|---|---|---|---|
| Точка входу | `ClientModInitializer` (`ShatterGuiClient`) | `@Mod(value = "shatter_gui", dist = Dist.CLIENT)`, конструктор `(IEventBus, ModContainer)` | свій `ShatterGuiClient` у шарі (той самий шлях заміняє файл gl-shared) |
| Тік клієнта | `ClientTickEvents.END_CLIENT_TICK` | `ClientTickEvent.Post` | адаптер `loader.ClientTickEvents` |
| Малювання у світі | `WorldRenderEvents.AFTER_ENTITIES`, `END` | `RenderLevelStageEvent`: `AFTER_ENTITIES` (перед `blockentities`, те саме місце), `AFTER_LEVEL` (після `LevelRenderer#renderLevel`, перед рукою) | `loader.WorldRenderContext` (камера, проєкція, model-view) |
| Кадр, HUD, екран | власні міксини `GameRendererMixin` | NeoForge обгортає `Screen#renderWithTooltip` у `ClientHooks.drawScreen` | одне правило перейменування цілі `@At` |
| Екрани | `ScreenEvents.AFTER_INIT`, `ScreenMouseEvents.allow*` | `ScreenEvent.Init.Post`; `ScreenEvent.MouseButtonPressed/Released/MouseScrolled.Pre` (скасування) | адаптер `loader.ScreenEvents`; свій `fly/ScreenInputBlock` (10 рядків) |
| Використання блоку/сутності | `UseBlockCallback`, `UseEntityCallback` | `PlayerInteractEvent.RightClickBlock`, `EntityInteract` | адаптери з тими самими іменами |
| Перезавантаження ресурсів | `ResourceManagerHelper` | `RegisterClientReloadListenersEvent` | у точці входу |
| Клавіші | `KeyBindingHelper` | `RegisterKeyMappingsEvent` (шина мода) | адаптер збирає клавіші до події |
| Mod Menu, конфіг-екран | `ShatterModMenu` | точка розширення `IConfigScreenFactory`: кнопка «Config» у списку модів NeoForge | у точці входу; «Про мод» і посилання — ті самі, з `neoforge.mods.toml` |
| Метадані | `fabric.mod.json` | `META-INF/neoforge.mods.toml` (`displayURL`, `issueTrackerURL`, `[modproperties.shatter_gui]` з тими самими контактами) | `processResources` заповнює з `ProjectLinks` |
| Міксини | `"mixins"` у `fabric.mod.json`, refmap від Loom | `[[mixins]]` у toml; refmap не потрібен (імена Mojang у рантаймі) | ті самі json; NeoForge має Mixin 0.8.7 (sponge-mixin 0.16.4) і MixinExtras 0.5.5 (`@Share`) |
| Приватні поля | accessor/invoker міксини; `RenderType$CompositeRenderType` відкриває Fabric API (access widener) | міксини ті самі; клас відкриває `META-INF/accesstransformer.cfg` модуля | |
| Інші моди | `FabricLoader.isModLoaded/getModContainer/getAllMods/getConfigDir/getGameDir`, `MappingResolver` | `LoadingModList`, `FMLPaths` (список є вже тоді, коли працюють плагіни міксинів) | адаптери `loader.Loader`, `LoadedMod`, `ModMetadata`, `Person`, `ModOrigin`; id з дефісом шукаються з `_` (`spatial-gui` → `spatial_gui`); intermediary не потрібен (правило прибирає переклад) |
| Діагностика | рядки `Fabric Loader`, `Fabric API` | `NeoForge`, `FancyModLoader`; лог на старті: `Shatter GUI for Minecraft 1.21.1 on NeoForge 21.1.268 (FancyModLoader 4.0.45), build …` | правила; у підказці «Copy diagnostics» `Fabric API` → `FancyModLoader` (фільтр ресурсів) |
| Тести | Fabric client gametest (26.x) / свій шар `gt` (1.21.1) | клієнтських gametest у NeoForge немає (його GameTest — серверні структури) | той самий шар `gt` (Lockstep); тестовий мод `shatter_gui_test` зі своїм `neoforge.mods.toml` і `@Mod`, що викликає `ShatterTestHarness` |

Шар — 16 малих класів у `net.shattergui.loader` (імена й методи ті, що бере спільний код), точка входу, `ScreenInputBlock`,
два toml і правила. Код модулів 1.21.1 і 26.x лишається спільним.

### Міксини

На NeoForge 1.21.1 і в розробці, і в проді імена Mojang, тож усі міксини компілюються й застосовуються без змін. Цілі звірено з
патчами NeoForge 21.1.268 (`patches/` у `neoforge-21.1.268-userdev.jar`): змінено лише виклик екрана в `GameRenderer#render`
(див. таблицю). `Minecraft#setScreen` (HEAD/RETURN), `Screen#renderWithTooltip`/`render*Background` (NeoForge додає події й
`disableDepthTest`), `InventoryScreen#renderEntityInInventoryFollowsMouse` (тепер делегує, HEAD лишився), `processBlurEffect`,
виклик `Gui#render`, тестові інвокери `MouseHandler`/`KeyboardHandler`/`Window` — без змін. `AbstractContainerScreen#render` у
NeoForge не кличе `super.render`, але наші міксини не чіпляються до `Screen#render`. Міксини Spatial GUI (`@Mixin(targets=…,
remap = false)`) знаходять цілі за іменами, плагін `SpatialGuiMixinPlugin` працює так само. В Iris і Sodium міксинів немає
(`IrisApi` той самий).

### Spatial GUI

Spatial GUI для NeoForge 1.21.1 існує від 1.4 до 1.13.2 (`<версія>-neoforge+1.21.1` на Modrinth), id мода `spatial_gui` (на Fabric
`spatial-gui`), потребує YACL (з 1.8; 1.4–1.7.2 — Cloth Config). Пакети й класи ті самі (`org.tastytrash.spatialGUI`); класи гри в
його байткоді — імена Mojang, тож проба не перекладає їх. `SpatialGuiApi.probe` на jar-ах NeoForge (офлайн, без гри): 1.8 і 1.10.1 —
`InventoryRenderer` через `getInventoryRenderer()`, текстура `getTargetManager().getInventoryTarget()`; 1.11.1, 1.12.0-hotfix,
1.13.0, 1.13.2 — `WorldScreenRenderer` через `getWorldScreenRenderer()`, `getScreenTexture().getTarget()`; усі `usable`, власного
розмиття немає (як на Fabric 1.21.1).

### Iris і Sodium

Для NeoForge 1.21.1 є офіційні збірки: Iris 1.8.8 (є й 1.8.12, 1.8.14-beta.1) і Sodium 0.6.13 (і новіші 0.8.x). Oculus і Embeddium
не потрібні. Тести беруть ту саму пару, що й Fabric 1.21.1: Iris 1.8.8 + Sodium 0.6.13 (`-Pshaders`).

### Запуск і тести

```
./gradlew :platform-1.21.1-neoforge:jar -Pmc=1.21.1-neoforge
./gradlew :platform-1.21.1-neoforge:runClientTest -Pmc=1.21.1-neoforge -PrunJavaHome=/path/to/java21 [-PspatialGui=1.13.2] [-Pshaders -PshaderPack=…] [-PtestOnly=…]
```

Ті самі сценарії й параметри, що й на Fabric 1.21.1 (`runs.configureEach` передає `testOnly`, `lang`, `shaderPack`, …). Задача run
у MDG має `javaLauncher`, тому `-PrunJavaHome` його скидає й ставить `executable`. `verifyDist` знає jar `-neoforge`
(`-PverifyOnly=1.21.1-neoforge`, Spatial GUI 1.8–1.13.2): run `distVerify` вантажить лише тестовий мод з класів, а наш jar, Spatial
GUI і YACL — з `mods/`.

Результати 06.12.2026 (ПК, gamescope headless, NeoForge 21.1.268, Java 21), усі `all checks passed`:

| Прогін | Час |
|---|---|
| повний набір без Spatial GUI | 22 хв |
| повний набір зі Spatial GUI 1.13.2 | 24 хв |
| повний набір зі Spatial GUI 1.10.1 | 24 хв |
| шейдери: Complementary Reimagined r5.8.1, Iris 1.8.8 + Sodium 0.6.13 | 6 хв |
| crawler: 3237 дій, 0 збоїв інтерфейсу | 3 хв |
| 12 мов | 7 хв |

Jar з `mods/` перевірено й на MC 1.21 + NeoForge 21.0.167 (діагностика). Перший запуск повного набору без Spatial упав ще до
завантаження мода: NPE у `FMLConfig.getBoolConfigValue` з `DisplayWindow.initRender` (рання заставка FML під gamescope);
повтор пройшов, більше не траплялось.

### NeoForge 26.x (07.12.2026)

| Модуль | Гра | NeoForge | FancyModLoader | Jar |
|---|---|---|---|---|
| `platform-26-neoforge` | 26.1, 26.1.1, 26.1.2 | 26.1.2.130 | 11.0.15 | `+mc26.1-neoforge`, `[26.1,26.2)` |
| `platform-26.2-neoforge` | 26.2 | 26.2.0.95 | 11.0.16 | `+mc26.2-neoforge`, `[26.2,26.3)` |
| `platform-26.3-neoforge` | 26.3 | 26.3.0.119 | 12.0.17 | `+mc26.3-neoforge`, `[26.3,26.4)` |

Шари модуля (`gradle/platform-neoforge.gradle`, властивість `era_layer`): `platform-26-shared` → `platform-gt-shared` →
`platform-26.x-era` → `platform-neoforge-shared` → `platform-neoforge-26-shared` → `src` модуля. Адаптери епохи (`Mc26`,
`ImmediateDraw`, `GameRendererMixin`, `ScreenChangeMixin`, тестовий `McTest`, `source-renames.txt`) перенесено з модулів Fabric у
`platform-26.1-era`, `-26.2-era`, `-26.3-era`: ними користуються обидва завантажувачі, копій немає. `platform-gl-shared` у ці модулі
не входить.

Чим замінено Fabric (`platform-neoforge-26-shared`):

- перезавантаження ресурсів: `AddClientReloadListenersEvent`;
- `LevelRenderEvents.COLLECT_SUBMITS`: `SubmitCustomGeometryEvent` (`getLevelRenderState`, `getSubmitNodeCollector`,
  `getPoseStack`), тобто та сама точка подання геометрії; `loader.LevelRenderContext` несе ці три значення;
- `ScreenEventsMixin`: NeoForge сам кидає `ScreenEvent.Render.Background/Foreground` усередині
  `Screen#extractRenderStateWithTooltipAndSubtitles` і `AbstractContainerScreen#extractRenderState`/`extractContents`. Міксин
  обгортає `IEventBus#post` і мовчить, поки `RealPreview` витягує екран для редактора. Набір методів різний у різних версіях,
  тому `require = 0`; після оновлення NeoForge цілі треба перевірити `javap`-ом, бо збірка й тест не впадуть;
- метадані: у 26.x `logoFile` застарів, `processResources` додає перед ним `iconFile` з тим самим шляхом і додає
  `[[mixins]]` з `shatter_gui.version.mixins.json`. `logoFile` лишається: Prism Launcher (`LocalModParseTask`) і NeoForge
  до 26.1.2.130 / 26.2.0.95 читають лише його. NeoForge 26.x попереджає про `logoFile` тільки тоді, коли немає ні
  `iconFile`, ні `bannerFile`. `dist` і `checkDistIcons` (`gradle/jar-icon.gradle`) перевіряють іконку кожного jar-а.

Решта цілей `GameRendererMixin`, `ScreenChangeMixin` і `ScreenMixin` у патчах NeoForge не змінилась (`defaultRequire = 1`, гра
з модом стартує на всіх трьох версіях).

Тести. Нейтральну до версії частину шару `gt` (каркас, `Lockstep`, `TestInput`, підміна вікна) винесено в `platform-gt-shared`, а
залежну (`InputDriver`, `Screenshots`, світ, інвокери) мають `platform-gl-shared` і `platform-neoforge-26-shared`. Кадр читається
через `Screenshot.takeScreenshot` гри, тож `GpuDevice`/`CommandEncoder` і renderpearl окремого коду не потребували. У 26.3 свої
чотири файли в `platform-26.3-neoforge/src/gametest`: у `KeyEvent` скан-код і keycode SDL, `MouseHandler#onMove` має ще відносний
зсув, а `Window#onResize` не отримує хендл. 26.2 і 26.3 мають по два перейменування в `source-renames-gametest.txt` своєї епохи
(готовність чанків); Fabric ці файли не читає.

```
./gradlew :platform-26-neoforge:jar -Pmc=26.1-neoforge
./gradlew :platform-26.3-neoforge:runClientTest -Pmc=26.3-neoforge [-PspatialGui=1.13.2-hotfix] [-Pshaders -PshaderPack=…] [-PtestOnly=…]
```

Що знадобилось тестовому шару NeoForge 26.x (і чого Fabric не потребує, бо там це робить client game test API):

- світ: `TestWorldBuilder` після створення плаского світу прибирає мобів (`kill @e[type=!minecraft:player]`, на 26.3 гравця
  вбивав слиз) і ставить гравця точно в точку появи світу, чекаючи, поки клієнт це побачить. Без цього гравець з'являвся у
  випадковому місці поруч, і наступний `tp` змагався з клієнтом (`fly` MISS, `ontop_flat`);
- `ShatterTestMod` пропускає `LoadingErrorScreen`: NeoForge 26.2/26.3 показує його через застарілий `logoFile` у YACL, Iris і
  Sodium, і прогони зі Spatial GUI на ньому зависали. Гравець побачить той самий екран попереджень (це не помилка мода);
- готовність чанків під Sodium: Sodium підміняє `hasRenderedAllSections`/`isSectionCompiledAndVisible`, а `visibleSections`
  лишається порожнім, тому `source-renames-gametest.txt` епох 26.2/26.3 перевіряють секцію під гравцем (у 26.3 метод має ще
  `fadeMillis`);
- знімки екрана: `Screenshot.takeScreenshot` читає кадр асинхронно, і шар чекав на нього, крокуючи тіками гри. На повільному
  клієнті зі Spatial GUI кожен знімок з'їдав 2–4 тіки, і `VortexScenario` пропускав замір на 3-му тіку. Тепер, поки знімок не
  готовий, `Lockstep.renderWithoutTicks` пускає кадри з відміненим `Minecraft#tick` і закритим сервером (так робить Fabric). Значення
  `vortex` після цього збігаються з Fabric до третього знака.

Перевірено 07–09.12.2026 (ПК — Arch, gamescope без вікна; ноутбук — Windows, RTX 3050, Java 25). Критерій — `all checks passed`.

| | 26.1 (NeoForge 26.1.2.130) | 26.2 (26.2.0.95) | 26.3 (26.3.0.119) |
|---|---|---|---|
| повний набір без Spatial GUI | так (ПК; ноутбук після 9bfce46) | так (ПК); ноутбук після 9bfce46 — крім `editor` | так (ПК; ноутбук після 9bfce46) |
| Spatial GUI 1.13.2-hotfix | так (ПК, 5b377e9); ноутбук: `ontop`, `spatialflow` (див. нижче) | так (ПК, 5b377e9); ноутбук: `ontop`, `spatialflow` | так (ноутбук після 9bfce46) |
| Spatial GUI 1.10.1 | ПК до 9bfce46: `ontop_spatial_on_glass`; повтор `ontop` на 5b377e9 (ПК) — так | ноутбук: `spatial_third_close_frozen`, повтор `spatialflow` — так | так (ПК, 5b377e9); ноутбук: `spatialflow`, `editor` |
| шейдери (Complementary Reimagined r5.8.1) | так, Iris 1.11.4 + Sodium 0.9.2 (ПК, і на 5b377e9) | ні: Iris 1.11.4 падає на першому кадрі світу | так, Iris 1.12.3 + Sodium 0.9.4 (ноутбук після 9bfce46; до нього — крім `editor`) |
| crawler | так (ПК, і на 5b377e9) | так (ноутбук, 3237 дій) | так (ноутбук, 3237 дій) |
| 12 мов | так (ПК; ноутбук на 5b377e9) | так (ПК) | так (ПК) |
| `verifyDist` (Spatial GUI 1.8–1.13.2-hotfix, міст; jar-и з dist/ на 5b377e9) | 13/13 | 13/13 | 13/13 |

На ПК на 5b377e9 усі повні набори, що там ішли, — `all checks passed`. Збої нижче бачено лише на ноутбуці (20–30 к/с, паузи
між кадрами); вони однакового роду і проходять при повторі, окремо або на ПК:

- `spatial_*_close_frozen` (перший кадр ефекту проти останнього кадру площини: зсув 0.022 при межі 0.02, рамка 1.06–1.12) і
  `ontop_spatial_*` (рука 0.94–0.97 змінена, двомодально) — ті самі, що на Fabric описано як кадр із запізненням під навантаженням;
- `editor: a click outside must close the list` у повних наборах на ноутбуці при 20–30 к/с (без Spatial GUI на 26.2, зі
  Spatial GUI 1.10.1 і під шейдерами на 26.3): клік спрацьовує (список переходить у `CLOSING`), але за 6 тіків анімація
  закриття (0.09 с, її крокує `Popup#draw` через `UiClock`) не доходить до `CLOSED`. Причину не знайдено. Окремо (62 к/с), у
  повних наборах на ПК і на Fabric — так.

`spatialflow` на ноутбуці падає на NeoForge частіше, ніж на Fabric. Той самий `-PtestOnly=spatialflow` зі
Spatial GUI 1.13.2-hotfix на 26.2 на тому самому ноутбуці: Fabric — `all checks passed`, NeoForge — `spatial_third_close_frozen`
і `spatial_third_open_soul_fire`. У NeoForge-прогоні між кадрами бувають паузи 450–600 мс (170 інтервалів понад 300 мс проти 32
на Fabric), хоча сам `GameRenderer.render` триває 1–2 мс, а в третій особі після закриття ефект живий (`live 128`), але кілька
кадрів поспіль не має жодного пікселя (до +1.1 с). `spatialflow` не робить знімків через `Screenshots`, тож 9bfce46 тут ні до чого.
На ПК (5b377e9) той самий прогін проходить і на NeoForge, і на Fabric, а пауз понад 300 мс там 1 з 624 інтервалів на NeoForge і
0 на Fabric. Отже паузи — це ноутбук із NeoForge, а не тестовий шар як такий. Імовірна, але не перевірена причина — збирач
сміття: NeoForge-прогони на ноутбуці йшли з `-PgameHeap=2G` (на ПК 2500m, Fabric без обмеження), а сценарій щокадру читає кадр
1920×1080. Для таких прогонів на ноутбуці варто дати більшу купу.

Шейдери на 26.2: `ArrayIndexOutOfBoundsException` у `GlCommandEncoder.validateDraw` з `HandRenderer.renderSolid` Iris 1.11.4
(конвеєр має дві прив'язки вершин, прохід — одну), однаково на NeoForge 26.2.0.88 (вийшов того ж дня, що Iris) і 26.2.0.95. Коду
Shatter GUI у стеку немає; Fabric 26.2 з тим самим Iris 1.11.4 проходить. Sodium 0.9.4 вимагає Iris ≥ 1.11.5, а для NeoForge 26.2
такого Iris немає. Запуск без Shatter GUI для остаточного доказу не вдався (`--quickPlaySingleplayer` на NeoForge світ не відкрив).

На 26.3 модуль тепер тестується з Iris 1.12.3 + Sodium 0.9.4: Sodium 0.9.2 для 26.3 на NeoForge 26.3.0.119 падає при застосуванні
`LevelExtractorMixin`.

Не перевірено: запуск jar-а 26.1 на NeoForge для 26.1 і 26.1.1 (там лише beta-збірки NeoForge).

## Усі 26.1.x одним jar

`fabric.mod.json`: `"minecraft": "~26.1"`. У Fabric Loader 0.19.3 `~` — це `SAME_TO_NEXT_MINOR` (вихідний код
`VersionPredicateParser`/`VersionComparisonOperator`): версія ≥ 26.1 і та сама пара major.minor, тобто 26.1, 26.1.1,
26.1.2 (і майбутні 26.1.x), без 26.1-pre/-rc і без 26.2. Список стабільних версій — з Fabric meta
(`meta.fabricmc.net/v2/versions/game`: 26.1, 26.1.1, 26.1.2). Fabric API 0.155.3+26.1.2 сам оголошує
`"minecraft": "~26.1-"`, тож той самий Fabric API працює на всіх трьох. Jar зібрано проти 26.1.2; ім'я —
`shatter-gui-<версія>+mc26.1-fabric.jar` (`minecraft_label` у `platform-26/gradle.properties`). Ігрові тести на кожній
патч-версії: `./gradlew :platform-26:runClientGameTest -Pminecraft_version=26.1` (і `26.1.1`; NOTES.md, «Усі 26.1.x»).

## 26.2 і 26.3

Версії, епохи, те, що їх розділяє, і рейтинг 1.20.x/1.21.x — у [VERSIONS.md](VERSIONS.md). Як це зібрано:

- `platform-26-shared/src/{main,gametest}` — увесь код 26.x, що не залежить від епохи. Як і `core`, він не модуль: кожен
  `platform-26*` компілює його ще раз (`gradle/platform-26x.gradle`).
- У `platform-26.1-era`, `-26.2-era`, `-26.3-era` адаптери епохи: `platform.impl.Mc26` (те, що переїхало; однакові
  методи в кожній епосі, як `PlatformScreen`), `render.ImmediateDraw`, `mixin.ScreenChangeMixin`, `mixin.GameRendererMixin`,
  у тестах `test.McTest`. Модуль називає свою епоху властивістю `era_layer`. У модулях Fabric лишились `mixin.ScreenEventsMixin`
  (26.2+) і список mixin-ів `shatter_gui.version.mixins.json`.
  Логіка цих mixin-ів — у спільних `ScreenTransition` і `render.FrameHooks`.
- `source-renames.txt`: класи, що лише змінили ім'я чи пакет (`old -> new`). Спільний код пишеться іменами 26.1, а перед
  компіляцією `Sync` із фільтром кладе перейменовану копію в `build/generated/shared` (цілі слова, крапки в коді й слеші в рядках
  mixin). Так перехід `com.mojang.blaze3d` → `com.mojang.renderpearl.api` у 26.3 коштує 16 рядків, а не копії файлів.
  IDE бачить спільний код проти 26.1; правильність для 26.2 і 26.3 перевіряє збірка.
- У 26.3 гра перейшла з GLFW на SDL: коди клавіш стали скан-кодами, кнопки миші 1/2/3 замість 0/1/2. `core` лишається з кодами
  GLFW (`Keys`), переклад на межі: `Mc26.uiKey`, `Mc26.uiMouseButton`. Клавіші, яких core не знає, — `-1`, бо скан-код 32 (цифра 3)
  збігся б із `KEY_SPACE`. У тестах лише константи `InputConstants`, не числа.
- Компілювати лише проти мінімального Loader (`loader_version`). У новому Mixin `@Redirect#at` — масив, і javac записує його так
  у клас; на старому Loader MixinExtras падає на старті. Dev-запуски цього не показують, це виявив запуск jar-а поза Gradle.

Нова версія тієї самої епохи — новий рядок у `settings.gradle`, `VERSIONS` у `gradle/version-matrix.gradle` і, якщо треба,
властивості. Нова епоха — копія найближчого шару `-era` (це 100–200 рядків адаптерів) і нові модулі, далі компілятор показує, що змінилось.
Але компілятор бачить не все: reversed-Z у 26.2 і SDL у 26.3 — це ті самі типи з іншим значенням, тож після компіляції
обов'язково запускати ігрові тести.

## Матриця версій

`./gradlew runVersionMatrix` — скорочений набір (`MatrixScenario`) на кожній версії, у режимах `plain`, `spatial`, `shaders`,
`vulkan`, до двох ігор одночасно. Результат — `docs/TEST_MATRIX.md`, що переписується після кожного рядка; аркуші скріншотів і логи —
у `build/version-matrix`. Параметри — на початку `gradle/version-matrix.gradle`. Для ночі:

```
./gradlew runVersionMatrix --no-daemon -PshaderPack=C:/path/to/Pack.zip
```

Кожна гра — окремий Gradle з `--no-daemon` і власним `--project-cache-dir` (це і є `--stop` між версіями: `./gradlew --stop` звідси
зупинив би й сам запуск, і сусідню гру). `-PmatrixParallel=1` — по одній грі, для слабкої машини. Дві гри одного модуля разом не
йдуть ніколи: у них спільна тека запуску. Перед кожною грою перевіряється вільна пам'ять, а купа гри обмежена 2.5 ГБ (3 ГБ, якщо гра
одна). Зависання вбивається за тайм-аутом, відмова Fabric Loader розпізнається в лозі. Гра, що впала нативно до першого результату,
запускається знову (до трьох разів) і це записується в таблицю: див. NOTES.md про збій 26.3 на Intel, що є і без мода.

Після обриву (вимкнули світло, вбитий процес) `-PmatrixResume` лишає завершені рядки й проганяє решту. Завершений — той, де гра
дійшла до кінця всіх сценаріїв, навіть із `FAIL`; перервані й пропущені рядки запускаються знову.

`./gradlew --stop` з іншого вікна чи проєкту з тією самою версією Gradle зупиняє й запуски з `--no-daemon`: у лозі `stop command received`,
рядок стане `FAIL`, а `-PmatrixResume` його поверне. На ніч не запускати поруч інших збірок.

## Перевірка рефакторингу (26.1.2)

`build` (85/85 юніт-тестів), повний `runClientGameTest` без Spatial GUI, з `-PspatialGui=1.8`, з Iris + шейдерпаком,
`crawler` (3237 дій, 0 збоїв), `lang` (uk_ua, ja_jp) — так само, як на незміненому `main`. Поодинокі провали
(`ontop_flat`, `spatial_collide_land`, `ontop_spatial_on_glass`) траплялись і до, і після змін — це перевірки за
випадковим розльотом уламків біля порогу; повтор проходить. Ресурси jar побайтово ті самі, класи з незміненого коду —
теж. Скріншоти чотирьох повних прогонів (база ×2, після ×2) порівняно попіксельно: усі відмінності пояснені —
випадкове розбиття, фаза анімацій, ванільні тости, стан світу (див. NOTES.md, «Мультиверсія»).
