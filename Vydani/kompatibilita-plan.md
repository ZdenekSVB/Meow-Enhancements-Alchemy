# Alchemy – plán kompatibility s dalšími mody

Stav k 13. 12. 2026 (Minecraft 26.4, Fabric). Pravidla jsou ve Standardu série, bod 3.7: cizí mod je vždy volitelný a napojuje se jen na to, co pro 26.4 vyšlo.

## Hotovo

| Co | Verze |
|---|---|
| JEI: recepty, Plánky stojanu, mohutné výpary, popisy vybavení, okraje obrazovek | 0.3.0 |
| Jade a WTHIT (S1-A): velký kotel, kotlík s lektvarem, kadidelnice, proměněný tvor | 0.3.1 |
| Popisy 7 vlastních účinků (`effect.meow_alchemy.<účinek>.description`), v JEI u lahví a šípů | 0.3.1 |
| S2-A nastavení: Cloth Config + Mod Menu, hratelnost ze serveru | 0.4.0 |
| S6-A tagy `c:` v receptech, baňka v `c:drinks/magic` | 0.4.0 |
| P1-A Shulker Box Tooltip: lahve pouzdra v náhledu | 0.4.0 |
| P4-A plánky v truhlách modů se stavbami (Formations je v testu vynechaný, ve vývojovém běhu padá; jeho tabulky jsou jen podle id) | 0.4.0 |
| P8-A Controlify: body pro kurzor gamepadu | 0.4.0 |
| P10-A, P11-A: testy s 225 mody, Alt + kolečko nad pouzdrem před Item Scrollerem | 0.4.0 |
| P13-A Lootr a Healing Campfire ověřené, chování popsané ve funkce.md | 0.4.0 |

## Rozhodnuto, čeká na práci

Ze společných rozhodnutí série (`SERIE S1-A … S7-B`, `POP P1-A … P13-A`):

- **P2-A Farmer's Delight Refabricated:** „velký kotel přijme jejich suroviny a vývary“; co přesně má kotel s nimi dělat, čeká na výběr (kotel teď bere jen přísady varného stojanu).
- **Sodium, Iris, Lithium (S3-A):** zkouší uživatel ručně v testovací instanci `meow-kompatibilita`.

## Možná později (pro 26.4 zatím nevyšlo)

| Mod | Co by se udělalo |
|---|---|
| EMI, REI | nejdřív ověřit, jestli samy načtou JEI plugin; vlastní plugin jen kde něco chybí |
| Accessories (Trinkets) | pouzdro na lektvary na opasek podle společného rozpisu slotů série (S5-A) |
| AppleSkin | hodnoty u lektvaru sytosti |
| JEED | popisy účinků už jsou v lang, jen ověřit, že je ukáže |
| Patchouli | příručka, jen pokud nestačí kniha receptů a JEI |
