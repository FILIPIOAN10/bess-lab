# Etapa 1, pe scurt: bateria simulată

![Un ciclu complet](ciclu.png)

## Ce vezi în grafic

1. **Descărcare:** bateria dă 100 kW aproape 2 ore și coboară de la 98% la 5%.
2. **Pauză:** puterea e zero, bateria se răcește încet.
3. **Încărcare:** durează puțin mai mult, pentru că o parte din energie se pierde.

Tensiunea celulei stă aproape dreaptă la mijloc și cade repede la capăt. Așa sunt bateriile LFP, de aceea nu poți citi nivelul
bateriei doar din tensiune.

## Pierderile

| Ce | kWh |
|---|---|
| Intră la încărcare | 210 |
| Iese la descărcare | 197 |
| Se pierde, mai ales în căldură | 13 |

Randamentul este 94%, măsurat la invertor. La contor iese mai mic, pentru că ventilatorul și comanda consumă și ele.

## Paznicul (BMS) are două linii de apărare

| | Când | Ce face |
|---|---|---|
| **1. Roagă** | sub 5%, peste 98%, celulă sub 2,80 V sau peste 3,60 V, peste 50 °C; nu încarcă la îngheț | cere invertorului să se oprească |
| **2. Taie** | celulă sub 2,50 V sau peste 3,65 V, peste 55 °C, peste 180 A | deschide contactoarele; alarma rămâne până o șterge un om |

Este ca frâna și centura: a doua contează când prima nu merge. Defectul D08 (invertorul nu ascultă) ajunge la a doua.

## Întrebare de interviu

**De ce o singură celulă slabă oprește toată bateria?** Celulele sunt în serie, deci prin toate trece același curent. Cea slabă se
golește prima. Dacă ai continua, ai strica-o. În simulare, o celulă cu 85% din capacitate face bateria să se oprească în timp ce BMS arată
încă peste 14%.

## Ce este simplificat

Curba tensiunii are forma obișnuită LFP, dar valorile sunt alese de noi. Rezistența celulei nu se schimbă cu temperatura, bateria nu
îmbătrânește, iar randamentul invertorului este mereu 98%.
