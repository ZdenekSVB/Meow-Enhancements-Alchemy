# Změny – Meow Enhancements Alchemy

## 0.5.0 · Velký kotel vaří jídla z Farmer's Delight

- S modem Farmer's Delight uvaří velký kotel všechno, co jejich hrnec: guláše, polévky, rýži, těstoviny, kakao, mošt i plněnou dýni. Do vody hoď suroviny receptu, jednu sadu na každou porci, z plného kotle je 9 porcí. Suroviny plavou na hladině, dokud jich není dost, a prázdnou rukou je vylovíš. Pak kotel vaří jako lektvar (60 s, nad duším ohněm 40 s).
- Hotové jídlo nabíráš miskou nebo jinou nádobou z receptu. Po dovaření vypadnou zkušenosti a kbelík od mléka se vrátí. Hladina má barvu jídla.
- Jade a WTHIT u kotle ukážou nasbírané suroviny, co z nich bude, co se vaří a čím jídlo nabírat.
- Bez Farmer's Delight se kotel nemění.

## 0.4.0 · Nastavení a další mody

- Nastavení: čas vaření ve velkém kotli, kolikrát uvařit lektvar pro Řetěz, délka účinku potřené zbraně, jak dlouho hoří ohnivý prach v kadidelnici a vydrží úroveň kotlíku s lektvarem, jestli proměny působí na hráče, bublinky nad kotlem a řada lahví nad lištou. Otevře se z Mod Menu nebo tlačítkem „Alchymie…“ v Možnostech. Na serveru platí hodnoty serveru. Cloth Config je v modu přibalený.
- Recepty berou tagy `c:` (provázek, kůže, sliz, ingoty, prach, ametyst, ohnivá tyč, sklo), takže projdou i stejné věci z jiných modů. Baňka je v `c:drinks/magic`.
- S Shulker Box Tooltip ukáže pouzdro v náhledu své lahve.
- Alt + kolečko nad pouzdrem v inventáři vybere lahev dřív, než kolečko dostane Item Scroller nebo podobný mod, takže se nic nepřesune.
- S Controlify se kurzor gamepadu zastaví na záložkách a jamkách stojanu, tlačítkách kadidelnice a pouzdra a na řádcích knihy.
- V truhlách Dungeons and Taverns, Moog's End/Voyager/Soaring Structures, Formations, Villages and Pillages a Towers of the Wild může být plánek stojanu podle místnosti (25 %). Funguje i s Lootrem.

## 0.3.1 · Jade, WTHIT a popisy účinků

- S modem Jade nebo WTHIT ukáže pohled na velký kotel, jaký lektvar a kolik dávek v něm je, co se vaří a jak dlouho ještě, nebo že oheň nehoří. U kotlíku s lektvarem ukáže lektvar, úroveň a účinky, u kadidelnice, jestli kouří, její dosah a účinky. Pod proměněným zvířetem nebo hráčem je, v co je proměněný.
- Všech 7 nových účinků (Růst, Plodnost, Omlazení, tři proměny a Změna pohlaví) má popis, co dělá. JEI ho ukáže u lahví a šípů s tím účinkem.

## 0.3.0 · Velký kotel ukáže, co vaří, a JEI

- Velký kotel ukáže, co se v něm děje: přísada plave na hladině a s vařením se zmenšuje, bublinky mají barvu toho, co vznikne, a po dovaření vyletí jiskry. Když oheň nehoří, stoupá místo bublinek kouř.
- Přísada hozená do kotle, který ještě vaří, počká na hladině a přidá se sama po dovaření. Co nic neuvaří (nebo když je kotel prázdný), kotel vyhodí ven a nad lištou napíše proč.
- Kniha receptů se otevře tam, kde jsi ji zavřel: na stejné záložce, stránce a posunu (do vypnutí hry).
- Podpora JEI (volitelná): recepty modu jsou vidět v kategorii vaření, nová kategorie Plánky stojanu ukazuje lektvary III s plánkem Silnější a míchání, mohutné výpary jsou ve vaření a předměty modu mají v JEI popis z knihy. JEI se nepřekrývá se záložkami a poznámkou stojanu, pouzdra a kadidelnice.

## 0.2.1 · Minecraft 26.4

- Mod běží na Minecraftu 26.4 (Fabric API 0.169.3+26.4). Pro 26.3 zůstává verze 0.2.0.
- Hratelnost se nemění: okna stojanu, pouzdra a kadidelnice vypadají a chovají se stejně jako v 0.2.0.

## 0.2.0 · Pouzdra, kotle a lektvary pro zvířata

- Varný stojan má nové okno ve stylu Fletching Table: záložky Vaření, Úložiště a Řetěz. Plánky Úložiště a Řetěz se vkládají do zamčených záložek, ostatní plánky do tří jamek vedle stojanu.
- Plánek Řetěz už funguje: se zápisníkem alchymisty ve stojanu vaří zapsané lektvary sám, dávku po dávce.
- Zápisník alchymisty počítá lahve vyndané ze stojanu. Když lektvar uvaříš dost krát (5, 10 nebo 15 podle obtížnosti), zapíše se. Pravým tlačítkem se otevře jako kniha receptů se stromem postupů a popisem vybavení.
- Pouzdro na lektvary nosí 4 (kožené), 6 (železné) nebo 9 (zlaté) lektvarů. Plížení a pravé tlačítko vypije vybraný lektvar, Alt a kolečko vybírá. S plánkem Samopití pije samo při nízkém zdraví a v boji a má sady kláves.
- Baňka unese 3 doušky jednoho lektvaru. Ve stojanu se uvaří celá najednou.
- Do prázdného kotlíku jde nalít lektvar. Šípy v něm namočené dostanou lektvar a kdo v kotlíku stojí, má jeho účinky.
- Velký kotel: 4 prázdné kotlíky 2×2 na 4 táborácích se samy spojí v jeden velký kotel nad jedním ohněm. Vejde se do něj 9 lahví a hozená přísada uvaří všechny naráz. Hladina stoupá s každou dávkou. Lopata oheň uhasí, křesadlo ho zapálí.
- Meč, sekeru, kopí, palcát nebo trojzubec jde potřít lektvarem. Každý zásah dá cíli kousek jeho účinků. Voda v lahvi nebo mléko nátěr smyje.
- Doznívající lektvar uvařený ještě jednou s dračím dechem je mohutný: jeho mrak se nezmenšuje a vydrží celých 30 s.
- Kadidelnice z leštěného černokamene vypouští lektvar do okolí: sloupec dýmu, šplíchání nebo stálý mrak. Pálí ohnivý prášek a redstone ji zastaví.
- Nové lektvary pro zvířata: Růst (kostní moučka), Plodnost (pšenice), Omlazení (zlatá pampeliška) a proměny ve slepici (pero), králíka (králičí kůže) a papouška (semínka). S modem Animal Genetics navíc Změna pohlaví (chorusové ovoce).
- V kreativu je záložka „Meow – Alchymie“ se všemi předměty a lektvary modu.
- Čeština používá vanilla názvy (doznívající lektvar, světlitový prášek).

## 0.1.0 · První alfa

- 11 nových lektvarů z mrzutého lektvaru a plánky stojanu Úložiště, Silnější, Rychlé vaření a Míchání.
