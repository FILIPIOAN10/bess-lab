# Defecte din ce în ce mai mici

Scris de `ExamApp mici`, rularea din 2026-12-27.

| Defect | Mărime | Notă | Ce a spus programul |
|---|---|---|---|
| D05 Senzor de curent decalat cu | 1 A | scăpat | nicio problemă |
| D05 Senzor de curent decalat cu | 1,4 A | găsit | **B03** decalaj, arată mereu cu 1,4 prea mult |
| D05 Senzor de curent decalat cu | 1,8 A | găsit | **B03** decalaj, arată mereu cu 1,8 prea mult |
| D05 Senzor de curent decalat cu | 3 A | găsit | **B03** decalaj, arată mereu cu 3,0 prea mult<br>**B04** decalaj, arată mereu cu 2479,5 prea mult |
| D06 Putere limitată la | 99,5 kW | scăpat | nicio problemă |
| D06 Putere limitată la | 98,5 kW | găsit | **T02** Trepte de putere: 25 → 24,9; 50 → 50,1; 75 → 75,0; 100 → 98,5; 50 → 50,0; -50 → -50,0; -100 → -98,4 kW; verifică limitele de putere setate în invertor, scara și semnul comenzii P13 |
| D06 Putere limitată la | 95 kW | găsit | **T02** Trepte de putere: 25 → 25,0; 50 → 50,0; 75 → 75,0; 100 → 95,0; 50 → 50,0; -50 → -50,0; -100 → -95,0 kW; verifică limitele de putere setate în invertor, scara și semnul comenzii P13 |
| D06 Putere limitată la | 90 kW | găsit | **T02** Trepte de putere: 25 → 24,9; 50 → 49,9; 75 → 74,9; 100 → 90,0; 50 → 50,0; -50 → -49,9; -100 → -90,0 kW; verifică limitele de putere setate în invertor, scara și semnul comenzii P13 |
| D10 Celulă slabă, capacitate rămasă | 96 % | scăpat | nicio problemă |
| D10 Celulă slabă, capacitate rămasă | 94 % | găsit | **T13** Capacitate: 196,4 kWh; verifică celula 118: la oprire avea 2,80 V, media era 3,05 V |
| D10 Celulă slabă, capacitate rămasă | 92 % | găsit | **T13** Capacitate: 192,4 kWh; verifică celula 118: la oprire avea 2,81 V, media era 3,09 V |
| D10 Celulă slabă, capacitate rămasă | 90 % | găsit | **T13** Capacitate: 188,4 kWh; verifică celula 118: la oprire avea 2,80 V, media era 3,11 V |
| D11 Ventilator slab, răcire mai proastă de | 1,2 ori | scăpat | nicio problemă |
| D11 Ventilator slab, răcire mai proastă de | 1,5 ori | găsit | **T14** Încălzire: 3,6 °C peste; verifică ventilatorul și siguranța lui |
| D11 Ventilator slab, răcire mai proastă de | 2 ori | găsit | **T14** Încălzire: 4,8 °C peste; verifică ventilatorul și siguranța lui |
| D11 Ventilator slab, răcire mai proastă de | 4 ori | găsit | **T14** Încălzire: 6,6 °C peste; verifică ventilatorul și siguranța lui |
| D12 Clemă slăbită, rezistență în plus | 4 mΩ | scăpat | nicio problemă |
| D12 Clemă slăbită, rezistență în plus | 8 mΩ | găsit | **T15** Legături de curent continuu: 1,7 V; verifică clemele de curent continuu, cu camera termică |
| D12 Clemă slăbită, rezistență în plus | 12 mΩ | găsit | **T15** Legături de curent continuu: 2,2 V; verifică clemele de curent continuu, cu camera termică |
| D12 Clemă slăbită, rezistență în plus | 20 mΩ | găsit | **T15** Legături de curent continuu: 3,3 V; verifică clemele de curent continuu, cu camera termică |

Din 20 defecte mici: 15 găsite, 0 văzute cu altă cauză, 5 scăpate.
