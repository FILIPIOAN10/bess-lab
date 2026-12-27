# Etapa 5, pe scurt: examenul

## Cum a fost

Am ascuns 12 defecte și 4 instalații sănătoase, în ordine amestecată. Programul de test a primit doar legătura Modbus și aparatele de
măsură. Abia după ce a terminat, am deschis răspunsurile. Cheia de corectare a fost salvată în istoric **înainte** de prima rulare.

„Găsit” înseamnă că a numit **locul corect și cauza corectă**, nu doar că „ceva nu e bine”.

## Scorul

| Runda | Găsite | Scăpate | Alarme false |
|---|---|---|---|
| [12 defecte ascunse](rezultate/examen.md) | **12 din 12** | 0 | – |
| 4 instalații sănătoase, în același examen | – | – | **0 din 4** |
| [20 de defecte mici](rezultate/mici.md) | 15 din 20 | **5** | – |
| [Încă 20 de instalații sănătoase](rezultate/sanatoase.md) | – | – | **0 din 20** |

## Ce scapă: defectele prea mici

| Defect | Scapă | Vede |
|---|---|---|
| Senzor de curent decalat | 1 A | 1,4 A (la limită), sigur de la 1,8 A |
| Putere limitată | 99,5 kW | 98,5 kW |
| Celulă slabă | 96% din capacitate | 94% |
| Ventilator slab | răcire de 1,2 ori mai proastă | de 1,5 ori |
| Clemă slăbită | 4 mΩ | 8 mΩ (la limită), sigur de la 12 mΩ |

Toate cele scăpate sunt sub toleranța aleasă. Dacă strângi toleranța, vezi defecte mai mici, dar apar alarme false. Acesta este compromisul
oricărui test.

## Cât valorează 12 din 12

- Programul nu a văzut răspunsurile, **dar cine l-a scris știa lista de defecte**. De aceea scorul arată că testele merg, nu că ar găsi
  orice defect de pe un șantier.
- Câte un singur defect o dată. Două defecte în același timp nu am încercat.
- Totul este simulat. Aparatele de măsură sunt foarte bune și nimeni nu greșește o citire.

## Rulează tu

```bash
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.ExamApp" "-Dexec.args=examen"
```

În loc de `examen` poți scrie `mici` sau `sanatoase`. Fiecare durează cam 1–2 minute.

## Întrebare de interviu

**De ce numeri și alarmele false?** Un program care strigă mereu „defect” găsește 12 din 12. Este bun doar dacă tace când totul e în regulă.
