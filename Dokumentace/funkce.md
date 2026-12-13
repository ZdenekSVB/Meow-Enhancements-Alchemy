# Alchemy – funkce a chování

Dokument podle bodu 3.8 Standardu série popisuje celkový stav modu (Minecraft 26.4, verze 0.3.1) a mění se ve stejném commitu jako kód. Testy jsou serverové gametesty v `src/gametest` (`./gradlew runGameTest`) a klientský test `AlchemyClientTest` (`./gradlew runClientGameTest`).

## Funkce bez dalších modů

### Nové lektvary

- **11 lektvarů ze Zvláštního lektvaru:** spěch (zlatý ingot), odolnost (štítek pásovce), absorpce (plástev), sytost (lahev medu), levitace (schránka shulkera), záře (svítivý inkoust), delfíní milost (ulita loděnky), posílení zdraví (zlaté jablko), hlad (zkažené maso), temnota (střep ozvěny), štěstí (smaragd, vanilla lektvar). Redstone prodlouží, světlitový prach zesílí, střelný prach udělá vrhací, dračí dech doznívající. Recepty jsou data typu `minecraft:brewing` (`data/meow_alchemy/recipe/brewing`, generuje `tools/gen_brewing.py`). (`AlchemyPotions`, testy `BrewingTest.everyNewPotionHasItsRecipes`, `BrewingTest.brewingStandBrewsHaste`)
- **Lektvary pro zvířata:** Růst (kostní moučka, mládě hned vyroste), Plodnost (pšenice, dospělé se může hned pářit), Omlazení (zlatá pampeliška, dospělý je na čas mládětem), proměny ve slepici (pero), králíka (králičí kůže) a papouška (semínka). Proměněný hráč si nechá ruce, ale padá, léčí se a je loven jako to zvíře; slepice snese vejce při plížení (nejvýš jednou za 30 s). (`AnimalPotions`, `AnimalForms`, testy `AnimalPotionsTest.*`)
- **Popisy účinků:** každý ze 7 vlastních účinků má popis v klíči `effect.meow_alchemy.<účinek>.description` (česky i anglicky). Ukazuje ho JEI u lahví a šípů s tím účinkem, mody s popisy účinků ho najdou samy. (lang, `AlchemyJeiPlugin.effects`, klientský test s `-PwithJei`)
- **Mohutný doznívající lektvar:** doznívající lektvar uvařený ještě jednou s dračím dechem; mrak se nezmenšuje a drží celých 30 s. Silnější už být nemůže. (`PotentVapors`, `PotentCloudMixin`, testy `VaporsTest.*`)

### Varný stojan a plánky

- **Okno stojanu:** záložky Vaření, Úložiště a Řetěz. Úložiště a Řetěz jsou zamčené, dokud se do nich nevloží plánek; ostatní plánky jdou do 3 jamek vedle stojanu. Plánek zůstane ve stojanu a vypadne jen při jeho rozbití. (`AlchemyStandMenu`, `AlchemyStandScreen`, `StandUpgrades`, testy `StandUpgradeTest.plansGoInAndStay`, `StandUpgradeTest.brokenStandDropsItsUpgrades`)
- **Plánek: Úložiště:** 9 slotů ve stojanu. (`StandPlan.STORAGE`, test `StandUpgradeTest.everyPlanHasARecipe`)
- **Plánek: Silnější:** světlitový prach na lektvar II uvaří úroveň III. (`AlchemyBrewing`, testy `StandUpgradeTest.potencyPlanBrewsLevelThree`, `StandUpgradeTest.potencyNeedsThePlan`)
- **Plánek: Rychlé vaření:** vaří 2× rychleji, spálí 2× víc paliva. (`BrewingStandMixin`, test `StandUpgradeTest.quickBrewTakesHalfTheTime`)
- **Plánek: Míchání:** se slizem v přísadě přilij lektvar na lahev ve stojanu; uvaří se jedna lahev s oběma účinky, každý na polovinu času. (`AlchemyBrewing.mix`, test `StandUpgradeTest.mixingPoursAndBrewsBothEffects`)
- **Plánek: Řetěz a Alchymistův zápisník:** zápisník počítá lahve vyndané ze stojanu; lektvar uvařený 5, 10 nebo 15× (podle obtížnosti) se zapíše. Se zápisníkem ve stojanu Řetěz vaří zapsané lektvary sám, dávku po dávce, z Úložiště. (`AlchemyChain`, `AlchemyNotebook`, testy `ChainTest.*`)
- **Kniha receptů:** pravým tlačítkem se zápisník otevře jako kniha se stromem postupů a popisem vybavení. Do vypnutí hry se otevře tam, kde se zavřela (záložka, stránka, posun). (`book/AlchemyBookScreen`, `BookIndex`, testy `BookTest.*`, klientský test snímky `book-*`)

### Vybavení

- **Pouzdro na lektvary:** kožené 4, železné 6, zlaté 9 pitných lektvarů. Plížení + pravé tlačítko vypije vybraný, Alt + kolečko vybírá. Kovářský stůl zvedne stupeň a lahve nechá. (`PotionPouch`, `PouchItem`, testy `PouchTest.*`)
- **Plánek: Samopití:** pouzdro pije samo při nízkém zdraví (záchrana) a v boji, má sady kláves. (`PouchAutomation`, testy `PouchTest.rescueDrinksOnlyWhenNeeded`, `PouchTest.battleDrinksOnlyInCombat`, `PouchTest.keySetDrinksAllItsBottles`)
- **Baňka:** 3 doušky jednoho pitného lektvaru, ve stojanu se uvaří celá najednou. (`AlchemyFlask`, `FlaskItem`, testy `FlaskTest.*`)
- **Kotlík s lektvarem:** do prázdného kotlíku jde nalít pitný lektvar (1 lahev = 1 úroveň, jen jeden druh). Šípy se v něm namočí (16 na úroveň), zbraň potře, kdo v něm stojí, má jeho účinky a kotlík ubývá o úroveň za 30 s. Voda zůstává vanilla. (`PotionCauldron`, `PotionCauldronBlock`, testy `CauldronTest.*`)
- **Velký kotel:** 4 prázdné kotlíky 2×2 na 4 táborácích se samy spojí v jeden kotel nad jedním ohněm. Vejde se 9 dávek; hozená přísada uvaří všechny podle receptů stojanu za 60 s (z duševních táboráků za 40 s). Lopata oheň uhasí, křesadlo zapálí, rozbitý se rozpadne zpět. (`GreatKettle`, `GreatKettleBlock`, `GreatKettleBlockEntity`, testy `KettleTest.*`)
- **Velký kotel ukáže, co vaří:** přísada plave na hladině a s vařením se zmenšuje, bublinky mají barvu výsledku, po dovaření vyletí jiskry, bez ohně stoupá kouř. Přísada hozená během vaření počká a přidá se sama; co nic neuvaří (nebo do prázdného kotle) kotel vyhodí ven a napíše proč. (`GreatKettleRenderer`, `GreatKettle.ingredientIn`, testy `KettleTest.somethingThatBrewsNothingIsThrownOut`, `KettleTest.anIngredientThrownWhileBrewingWaitsItsTurn`, klientský test snímky `kettle-*`)
- **Potřená zbraň:** lektvar kliknutý na meč, sekeru, kopí, palcát nebo trojzubec. Každý zásah dá cíli 3 s účinku, až do délky lektvaru. Voda nebo mléko nátěr smyje. (`WeaponCoating`, `WeaponCoatingClickMixin`, testy `CoatingTest.*`)
- **Kadidelnice:** z leštěného černokamene, až 3 lahve jednoho lektvaru a ohnivý prach (1 kus = 4 min). Pitný dělá sloup dýmu, vrhací šplíchá kolem, doznívající drží stálý mrak. Dosah 2, 4 nebo 6 bloků; na koho: podle lektvaru, nebo na všechny. Redstone ji vypne, rozbitá si nechá obsah a v druhé ruce kouří kolem hráče. (`Censer`, `CenserBlockEntity`, `HeldCenser`, testy `CenserTest.*`)
- **Kreativní záložka** „Meow – Alchymie“ se vším z modu. (`AlchemyCreativeTab`)

### Nastavení

- **Soubor `config/meow-alchemy.json`**, obrazovka z Cloth Config (přibalený v modu): z Mod Menu, nebo tlačítkem „Alchymie…“ vpravo nahoře v Možnostech (pod tlačítky ostatních Meow modů). (`AlchemyConfig`, `client/settings/AlchemyConfigScreen`, `AlchemySettings`)
- **Hratelnost** (platí ve vlastním světě a v LAN; na serveru platí hodnoty serveru, server je pošle hráči při připojení a po každé změně): vaření ve velkém kotli 60 s a nad duševním ohněm 40 s, počet uvaření pro Řetěz 5/10/15, potřená zbraň 3 s za zásah, ohnivý prach v kadidelnici 4 min, úroveň kotlíku s lektvarem 30 s, proměny na hráče zapnuté. Výchozí hodnoty jsou původní chování. (test `CompatTest.settingsDefaultsAreTheOldValues`, i přenos ze serveru)
- **Můj klient:** bublinky a kouř nad velkým kotlem, řada lahví pouzdra nad lištou.
- **Tagy `c:`:** recepty vybavení berou `c:strings`, `c:leathers`, `c:slime_balls`, `c:ingots/*`, `c:dusts/*`, `c:gems/amethyst`, `c:rods/blaze`, `c:glass_blocks/colorless`, takže projdou i stejné věci z jiných modů. Sliz pro Míchání se pozná podle `c:slime_balls`. Baňka je v `c:drinks/magic`. (`data/meow_alchemy/recipe`, `data/c/tags/item/drinks/magic.json`, test `CompatTest.conventionTagsHoldOurItems`)

## S dalšími mody

Všechno je volitelné: mod bez nich běží (`suggests` ve `fabric.mod.json`, API jen `clientCompileOnly`).

| Mod (id) | Co se změní | Napojení | Kód | Test | Od verze |
|---|---|---|---|---|---|
| JEI (`jei`) | recepty modu ve vaření (JEI je čte samo), kategorie Plánky stojanu (Silnější, Míchání), mohutné výpary ve vaření, popisy vybavení z knihy, popisy 7 účinků u lahví a šípů; JEI se nepřekrývá se záložkami a poznámkou stojanu, pouzdra a kadidelnice | entrypoint `jei_mod_plugin` | `client/compat/jei/AlchemyJeiPlugin`, `PlanCategory`, `client/gui/ExtraAreas` | `JeiCheck` v `AlchemyClientTest` s `-PwithJei` | 0.3.0 (účinky 0.3.1) |
| Jade (`jade`) | pod velkým kotlem (i jeho ohněm): lektvar a dávky, co se vaří a jak dlouho ještě, nebo že oheň nehoří; pod kotlíkem s lektvarem: lektvar, úroveň a účinky; pod kadidelnicí: stav, dosah a účinky; pod proměněným tvorem „Proměna: …“ | entrypoint `jade`, jen klientská část (vše zná klient) | `client/compat/LookTooltip`, `JadePlugin` | `AlchemyClientTest.lookLines`, snímky `censer-world`, `kettle-look` | 0.3.1 |
| WTHIT (`wthit`) | tytéž řádky jako v Jade | `waila_plugins.json`, klientský entrypoint | `client/compat/WthitPlugin` | totéž (test běží s Jade i WTHIT) | 0.3.1 |
| Mod Menu (`modmenu`) | v seznamu modů otevře nastavení | entrypoint `modmenu` | `client/settings/AlchemyModMenu` | – (bez Mod Menu je tlačítko v Možnostech) | 0.4.0 |
| Shulker Box Tooltip (`shulkerboxtooltip`) | pouzdro na lektvary ukáže v náhledu své lahve, vybraná je zvýrazněná | entrypoint `shulkerboxtooltip` | `compat/ShulkerBoxTooltipPlugin` | v logu „Registered 1 provider for mod meow_alchemy“ s `-PwithMods` | 0.4.0 |
| Item Scroller a jiné mody, které berou kolečko v inventáři | Alt + kolečko nad pouzdrem vybere lahev dřív, než kolečko dostane jiný mod; nic se nepřesune | mixin na začátek `MouseHandler.onScroll` | `mixin/client/PouchScrollFirstMixin`, `HoveredSlotAccessor`, `PouchClient.scrollTarget` | `AlchemyClientTest.pouchScroll` (i s `-PwithMods`, kde je Item Scroller) | 0.4.0 |
| Controlify (`controlify`) | kurzor gamepadu se zastaví i na záložkách, jamkách plánků, tlačítkách Řetězu, kadidelnice a pouzdra a na řádcích knihy; klávesy modu (bojový režim, sady pouzdra) jsou akce ovladače samy | entrypoint `controlify` | `client/compat/ControlifyPlugin`, `client/gui/SnapPoints` | – (jen překlad; ve hře s gamepadem nezkoušeno) | 0.4.0 |
| Mody se stavbami: Dungeons and Taverns (`nova_structures`), Moog's End/Voyager/Soaring (`mes`, `mvs`, `mss`), Formations Overworld, Villages and Pillages, Towers of the Wild | do jejich truhel přibude s šancí 25 % plánek podle místnosti: čarodějnické varny Silnější, varny a sklepy Rychlé vaření, laboratoře a bylinkárny Míchání, knihovny Řetěz, domy a věže Úložiště, vzácné truhly Samopití | `LootTableEvents.MODIFY` podle id tabulky (bez modu se nic nestane) | `compat/StructureLoot` | `CompatTest.structureChestsGetThemedPlans` (s `-PwithMods` vytáhne 200 truhel z 5 tabulek a plánek v nich je) | 0.4.0 |
| Farmer's Delight Refabricated (`farmersdelight`) | velký kotel uvaří, co jejich hrnec (všechny recepty `farmersdelight:cooking`, i z datapacků): do vody se hodí suroviny, jedna sada na každou porci (plný kotel = 9 sad = 9 porcí); suroviny plavou v kruhu na hladině, prázdná ruka je vyloví; když vyplní recept, kotel vaří jako lektvar (60 s, nad duším ohněm 40 s, podle nastavení); hladina má barvu jídla, nabírá se nádobou z receptu (miska, lahvička, dýně), zkušenosti vypadnou po dovaření, kbelík od mléka vypadne zpět; Jade/WTHIT ukáže suroviny, co z nich bude, co se vaří a čím nabírat | recepty z recipe manageru, výsledek, nádoba a zkušenosti přes veřejné metody receptu (reflexe, bez závislosti) | `compat/KettleCooking`, `GreatKettle.ingredientIn`/`settle`/`useEmpty`, `GreatKettleBlockEntity`, `GreatKettleRenderer`, `LookTooltip` | `KettleCookingTest.*` (s `-PwithMods`: 9 sad = 9 misek guláše, prázdná ruka vrátí suroviny; bez FD jídlo kotel vyhodí), klientský test snímky `kettle-gathering`, `kettle-cooking`, `kettle-stew` | 0.5.0 |
| Lootr (`lootr`) | jeho truhly plní stejné tabulky, plánky v nich jsou také | – | – | běží v `-PwithMods` bez chyby; truhla Lootru ve světě neotevřena | 0.4.0 |
| Healing Campfire (`healingcampfire`) | táborák pod kotlíkem s lektvarem léčí dál; pod spojeným velkým kotlem táboráky neléčí, protože se schovají do ohniště kotle (Healing Campfire hledá jen táboráky); po rozbití kotle se vrátí a léčí zas | – | – | z rozboru kódu Healing Campfire (hledá bloky táboráku přes Collective) | 0.4.0 |
| Mody s popisy účinků (např. JEED) | najdou popis v klíči `effect.meow_alchemy.<účinek>.description` | jen lang | `assets/meow_alchemy/lang` | – (JEED pro 26.4 zatím nevyšel) | 0.3.1 |

**Známé problémy a co se úmyslně nemění**

- Obsah kadidelnice (lahve, ohnivý prach) vypisuje Jade a WTHIT samo; naše řádky ho neopakují.
- U kadidelnice se u účinků neukazuje čas: kadidelnice dávkuje jinak než lahev, čas lahve by mátl.
- S Jade i WTHIT najednou se kreslí oba popisky přes sebe (v testu jsou oba schválně); hráč obvykle má jen jeden.
- Jídlo z Farmer's Delight: přísada lektvaru hozená do čisté vody uvaří lektvar, ne jídlo. Cukr do kakaa a moštu (a jiná přísada stojanu, která je zároveň surovinou) se proto hází až po ostatních surovinách; jakmile se suroviny sbírají, jde všechno do jídla.
- Jídlo z Farmer's Delight: když se z hozených surovin dá ještě uvařit větší recept (rýže → smažená rýže), kotel počká 3 s po poslední surovině, než začne vařit ten menší.
- Jídlo z Farmer's Delight: dokud se suroviny sbírají, nejde do kotle přidat ani z něj nabrat vodu (počet porcí by nesedil); prázdná ruka suroviny vyloví.
- Barvu jídla v kotli odhaduje mod podle jména předmětu (server textury nezná); neznámé jídlo je hnědé.
- Velký kotel s Jade/WTHIT jde zaměřit jen zblízka (dosah ruky); přes hladinu z dálky popisek nebude.
- Testy s mody z instance `meow-kompatibilita` (`./gradlew runGameTest -PwithMods -PskipMods=xaero*.jar` a `./gradlew runClientGameTest -PwithMods`): serverový test musí vynechat mapy Xaero, ty na samotném testovacím serveru spadnou (`Registry is not frozen yet!` v xaero.lib), ve hře hráče to nevadí.
- Sodium, Iris a Lithium se zkoušejí ručně v instanci `meow-kompatibilita`; v automatickém testu s nimi kotel a částice běží bez chyby, vzhled nikdo neviděl.

## S ostatními Meow mody

- **Animal Genetics:** s ním přibude Lektvar změny pohlaví (chorusové ovoce). Alchemy registruje účinek `meow_alchemy:sex_change` a recept, jen když je `meow_genetics` načtený; Genetics ho pozná podle id (`AlchemySexChange` na jeho straně) a klisnu natrvalo změní v hřebce a naopak. Žádný z modů druhý nepotřebuje. Lektvary pro zvířata (Růst, Plodnost, Omlazení, proměny) působí i na koně z Genetics (jsou to vanilla koně; netestováno spolu). (`AnimalPotions.SEX_CHANGE`, test `AnimalPotionsTest.animalPotionsHaveRecipes`)
- **Fletching Table:** kód na Fletching neodkazuje, okno stojanu je jen postavené podle stolu. Kotlík s lektvarem máčí jen `minecraft:arrow` a vodní kotlík nemění (Fletching v něm myje toulec). Šípy s lektvarem jsou běžný `PotionContents`, takže jdou do toulce i na stůl.
- **Archaeology, Mob Variants:** žádné napojení v kódu.

## Možná později

Plán: [`../Vydani/kompatibilita-plan.md`](../Vydani/kompatibilita-plan.md)
