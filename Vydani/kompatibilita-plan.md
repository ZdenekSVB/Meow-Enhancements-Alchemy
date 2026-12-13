# Alchemy – plán kompatibility s dalšími mody

Stav k 13. 12. 2026 (Minecraft 26.4, Fabric). Pravidla jsou ve Standardu série, bod 3.7: cizí mod je vždy volitelný a napojuje se jen na to, co pro 26.4 vyšlo.

## Hotovo

| Co | Verze |
|---|---|
| JEI: recepty, Plánky stojanu, mohutné výpary, popisy vybavení, okraje obrazovek | 0.3.0 |
| Jade a WTHIT (S1-A): velký kotel, kotlík s lektvarem, kadidelnice, proměněný tvor | 0.3.1 |
| Popisy 7 vlastních účinků (`effect.meow_alchemy.<účinek>.description`), v JEI u lahví a šípů | 0.3.1 |

## Rozhodnuto, čeká na práci

Ze společných rozhodnutí série (`SERIE S1-A … S7-B`, `POP P1-A … P13-A`):

- **S2-A nastavení:** Cloth Config (přibalený) + Mod Menu podle Standardu 3.6, vzor `FletchingConfig`: čas vaření kotle, počet uvaření pro Řetěz.
- **S6-A tagy `c:`:** lektvary do `c:potions` / `c:potions/bottle`, pitné do `c:drinks/magic`; recepty berou `c:` tam, kde vanilla bere tag.
- **P1-A Shulker Box Tooltip:** pouzdro ukáže své lahve v náhledu.
- **P2-A Farmer's Delight Refabricated:** velký kotel přijme jejich suroviny a vývary.
- **P4-A stavby:** plánky stojanu do truhel Dungeons and Taverns, Moog's (End, Voyager, Soaring), Formations, Villages and Pillages, Towers of the Wild (jen data).
- **P8-A Controlify:** stojan, pouzdro, kadidelnice a kniha ovladatelné gamepadem.
- **P10-A, P11-A:** ověřit kotel a částice s optimalizačními mody a pouzdro s mody na inventář (Tom's Simple Storage, Item Scroller, Tweakeroo, třídění, InvMove, Universal Graves). Pozor: Item Scroller bere kolečko na začátku `MouseHandler.onScroll`, Alt + kolečko nad pouzdrem musí Alchemy zpracovat dřív (jako Fletching `QuiverScrollFirstMixin`).
- **P13-A:** Healing Campfire pod velkým kotlem, Lootr (naše věci v truhlách).
- **Sodium, Iris, Lithium (S3-A):** zkouší uživatel ručně v testovací instanci `meow-kompatibilita`.

## Možná později (pro 26.4 zatím nevyšlo)

| Mod | Co by se udělalo |
|---|---|
| EMI, REI | nejdřív ověřit, jestli samy načtou JEI plugin; vlastní plugin jen kde něco chybí |
| Accessories (Trinkets) | pouzdro na lektvary na opasek podle společného rozpisu slotů série (S5-A) |
| AppleSkin | hodnoty u lektvaru sytosti |
| JEED | popisy účinků už jsou v lang, jen ověřit, že je ukáže |
| Patchouli | příručka, jen pokud nestačí kniha receptů a JEI |
