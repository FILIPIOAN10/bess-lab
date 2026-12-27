# Defectele ascunse

**Acesta este răspunsul corect.** Programul de test nu are voie să îl citească. Fișierul este scris de program din
`answers/`; nu îl modifica de mână.

## Semnale

| | Defect | Cauza | Când se vede | Normal | Cu defect |
|---|---|---|---|---|---|
| D01 | **Contorul măsoară invers** | Transformatoarele de curent sunt montate cu fața în partea cealaltă | Descărcare la 100 kW | Puterea la contor: 99 kW | −99 kW |
| D02 | **Temperatură de 10 ori prea mare** | Scara semnalului este greșită | Oricând, în dulap sunt 30 °C | Temperatura din dulap: 30 °C | 300 °C |
| D03 | **Contorul arată jumătate** | În contor este setat raportul 100/5, dar transformatoarele sunt 200/5 | Descărcare la 100 kW | Puterea la contor: 99 kW | 49,5 kW |
| D04 | **Nivelul bateriei a înghețat** | BMS trimite mereu ultima valoare | După o oră de descărcare la 100 kW, pornind de la 98% | Nivelul bateriei: 50,5 % | 98 % |
| D05 | **Senzorul de curent este decalat** | Senzorul nu a fost adus la zero | Repaus, contactoarele deschise | Curentul bateriei: 0 A | 4 A |

## Funcționare

| | Defect | Cauza | Când se vede | Normal | Cu defect |
|---|---|---|---|---|---|
| D06 | **Invertorul dă doar 80 kW** | A rămas o limită de putere din fabrică | Comandă de 100 kW | Puterea invertorului: 100 kW | 80 kW |
| D07 | **Nu se oprește când pierde comunicația** | Supravegherea comunicației este dezactivată | EMS tace 10 secunde, în timp ce bateria dă 50 kW | Puterea invertorului: 0 kW | 50 kW |
| D08 | **Nu respectă limita de jos** | Invertorul ignoră limita trimisă de BMS | Descărcare, bateria ajunge sub 5% | Puterea invertorului: 0 kW | 100 kW |
| D09 | **Oprirea de urgență nu deschide contactoarele** | Lipsește firul de la butonul S1 la contactoarele K1 și K2 | La 5 minute după apăsarea butonului S1 | Tensiunea la invertor, cel mult: 60 V | 768 V |

## Echipament

| | Defect | Cauza | Când se vede | Normal | Cu defect |
|---|---|---|---|---|---|
| D10 | **O celulă slabă** | O celulă are doar 85% din capacitate | Descărcare completă, de la 98% | Energia scoasă din baterie: 200 kWh | 179,1 kWh |
| D11 | **Ventilatorul nu pornește** | Siguranța ventilatorului este arsă | Descărcare completă la 25 °C | Cel mai cald modul: 27,4 °C | 31,1 °C |
| D12 | **Legătură slăbită pe curent continuu** | O clemă nestrânsă adaugă 40 mΩ | Descărcare la 100 kW, comparat cu repausul | Tensiunea pierdută între baterie și invertor: 0,7 V | 6 V |

## Cazuri sănătoase

La acestea programul nu are voie să spună că este un defect.

| | Caz | De ce este în regulă |
|---|---|---|
| S01 | Zi rece, 5 °C afară | Bateria pornește rece, dar în limite |
| S02 | Zi caldă, 38 °C afară | Bateria ajunge la circa 40 °C și este în regulă |
| S03 | Rețea la 415 V | Tensiunea este mai mare decât 400 V, dar permisă |
| S04 | Celule puțin diferite | Cea mai slabă are 97% și descărcarea completă iese bine |
