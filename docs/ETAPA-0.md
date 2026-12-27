# Etapa 0, pe scurt

![Schema](schema.png)

## Cum citești schema

Curentul merge de sus în jos: rețea → invertor → baterie. La descărcare merge invers.

| Pe schemă | Ca în casă |
|---|---|
| Q1 | siguranța mare din tablou |
| T1 + M1 | contorul |
| PCS | încărcătorul de telefon, dar merge în ambele sensuri |
| K1, K2 | un comutator pe care îl apasă calculatorul |
| K3 + R | robinetul deschis puțin la început, ca să nu lovească apa în țevi |
| BMS | paznicul bateriei |
| EMS | șeful, dă comenzile |
| S1 | butonul roșu: oprește tot, prin fir, chiar dacă nu merge calculatorul |

## Calculele, cu calculatorul de buzunar

| Ce | Calcul | Rezultat |
|---|---|---|
| Tensiunea bateriei | 240 celule × 3,2 V | 768 V |
| Energia totală | 768 V × 280 Ah | 215 kWh |
| Energia folosită | 215 kWh × 93% (de la 5% la 98%) | 200 kWh |
| Curentul spre rețea | 110 kVA / (√3 × 400 V) | 159 A, deci Q1 de 200 A |
| Curentul bateriei, cel mai mare | (100 kW / 0,98) / 672 V | 152 A, deci siguranțe de 250 A |
| Cât ține la putere maximă | 200 kWh / 102 kW | aproape 2 ore |

## Ce verifici tu

1. **[Schema](schema.png):** lipsește ceva ce ai văzut în dulapuri reale?
2. **[Defectele](DEFECTE.md):** care nu se întâmplă pe șantier? Care lipsește?
3. **[Semnalele](SEMNALE.md):** ajunge să știi primele 11.

## Ce am ales noi, nu o normă

Mărimea bateriei, toleranțele, limitele, încălzirea și valorile Q1, F1 și F2. Pe un proiect real ele vin din fișele aparatelor, din
contract și din norme. Aici nu am verificat curentul de scurtcircuit, cablurile și legarea la pământ.
