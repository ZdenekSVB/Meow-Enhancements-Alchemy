# Meow Enhancements — Alchemy

Víc možností u alchymie: vylepšení varného stojanu (podobně jako rozšíření Fletching Table), nové lektvary a věci čistě pro alchymii.

## Standard Meow Enhancements

Společná pravidla celé série jsou v repu standardu: `../Meow Enhancements - Standard/README.md` (GitHub `ZdenekSVB/meow-enhancements-standard`). Patří sem priority, technický základ, hratelnost, stavba GUI, texty, návrhy, testy, vydávání a git. Vzorem je Fletching Table. Tento soubor obsahuje jen pravidla navíc pro tento mod. Když se se standardem rozchází, platí standard, pokud tu výjimka není výslovně uvedená. Nové obecné pravidlo patří do standardu, ne sem.

## Kompatibilita s ostatními Meow mody (vždy dodržet)

Všechny mody ve složce `Meow Enhancements` musí jít nainstalovat a hrát spolu v jedné instanci.

- **Stejné verze** jako ostatní mody: Minecraft `26.4`, Fabric Loader `0.20.1`, Fabric API `0.169.3+26.4`, Java 25, Loom `1.20.2`, Gradle wrapper `9.9.4`. Když se zvedá verze, zvedá se ve všech modech najednou.
- **Vlastní jmenný prostor**: mod id `meow_alchemy`, balíček `dev.meow.alchemy`, všechny registry, data, textury, lang klíče, mixiny a síťové payloady pod `meow_alchemy`. Nikdy nepřepisovat vanilla soubory (`assets/minecraft/...`, `data/minecraft/...`), pokud to nejde jinak.
- **Žádný mod nevyžaduje jiný Meow mod.** Spolupráce jen volitelně (`suggests` ve `fabric.mod.json`, kontrola `FabricLoader.isModLoaded`).
- **Cizí mody jen volitelně**: JEI je jen `clientCompileOnly` (plugin přes entrypoint `jei_mod_plugin` v `client/compat/jei`), mod bez něj běží. `./gradlew runClientGameTest -PwithJei` spustí klientský test i s JEI a zkontroluje recepty pluginu. Jade a WTHIT (`client/compat`, řádky v `LookTooltip`) jsou v testech vždy.
- **Dokumentace funkcí**: `Dokumentace/funkce.md` (Standard 3.8) se mění ve stejném commitu jako kód; plán kompatibility je ve `Vydani/kompatibilita-plan.md`.
- **Mixiny šetrně**: raději `@Inject`/`@ModifyReturnValue` než `@Overwrite`/`@Redirect`, aby se nepraly s jinými mody (ani cizími).
- **Data bloků a předmětů** přes Fabric Data Attachment API / data komponenty, ne přes vlastní NBT hacky — přežijí odinstalaci modu bez rozbití světa.
- **Sdílená místa s Fletching Table** (`meow_fletching`):
  - Kotlík s vodou: Fletching Table v `LayeredCauldronBlock.entityInside` myje obarvený toulec. Alchymie na vodní kotlík nesahá jinak než přes vlastní stav/blok a nesmí měnit chování pro předměty, které nejsou její.
  - Šípy: Fletching Table vlastní šípy a jejich části (hrot, opeření; slovo „tipped“ tam znamená hrot, ne lektvar) a zachází i s `POTION_CONTENTS` na šípech mobů. Alchymie šípy nemění; nový lektvar musí být běžný `PotionContents`, aby ho vanilla šíp s lektvarem i Fletching Table zvládly.

## Testování

Uživatel během práce pracuje na počítači dál — build a testy jen přes Gradle na pozadí, ve hře testuje uživatel sám.

Java není v PATH. Build běží se stejným JDK a Gradle cache jako Fletching Table:
`JAVA_HOME=%LOCALAPPDATA%/Temp/meow-fletching-26/jdk-25.0.5.1+2`, `GRADLE_USER_HOME=%LOCALAPPDATA%/Temp/meow-fletching-26/gradle-cache`, pak `./gradlew build`.

## Návrhy

Před implementací GUI a textur ukázat varianty k výběru (`Navrhy/`), málo textu, vanilla styl 16×16.
