# Demo BESS-Lab, cam 5 minute

Merge fără internet, fără cheie și fără costuri. Totul este simulat pe calculatorul tău.

## Pornire

```powershell
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.page.PageApp"
```

Deschide http://localhost:8096. Oprești pagina cu Ctrl+C.

## Ce arăți

1. **Problema (40 s).** O baterie mare se probează înainte de predare. Un semn greșit la contor sau o celulă slabă se găsesc greu și costă
   mult mai târziu. Pe o baterie adevărată nu ai voie să strici ceva ca să exersezi. Aici ai voie.
2. **Alege „Surpriză” și apasă „Pornește inspectorul” (60 s).** Nici tu nu știi ce e ascuns. Cât rulează, arată schema: dungile albastre spun
   încotro merge energia, iar cei 5 pași spun unde a ajuns proba. Cam 6 ore simulate trec în circa 15 secunde.
3. **Rezultatul (60 s).** Citește ce a găsit programul și arată chenarul roșu din schemă. Abia apoi apasă „Arată ce era ascuns”: pagina
   spune singură dacă a găsit cauza.
4. **Raportul PDF (30 s).** Descarcă-l: răspunsul este sus, listele complete jos, iar la final scrie ce **nu** a fost testat.
5. **Condu tu (60 s).** Apasă „Încearcă-l cu mâna ta” sau alege „STOP nu desparte bateria” în fila „Condu tu bateria”. Încarcă, apoi apasă
   STOP: puterea se oprește, dar întrerupătorul rămâne închis. Se vede imediat de ce contează proba.
6. **Scorul (40 s).** Fila „Examenul” durează peste un minut, deci pornește-l înainte de interviu și arată doar rezultatul. 12 din 12 defecte ascunse găsite, nicio alarmă falsă pe 24 de instalații sănătoase, 5 scăpate din 20 de defecte mult
   mai mici. Spune și limita: programul nu a văzut răspunsurile, dar tu știai lista când l-ai scris.

Dacă ai timp de un singur defect ales de tine, ia **D10, o celulă slabă**: din 200 kWh ies doar 178, iar raportul spune că e celula 118.

## Întrebări probabile

- **De ce Modbus și SunSpec?** Modbus este felul obișnuit în care vorbesc invertoarele și bateriile. SunSpec este o hartă publică de
  registre, deci nu am inventat adresele.
- **Cum știe programul că un semnal e greșit?** Îl compară cu o măsurătoare independentă, în patru situații: oprit, dă 100 kW, după 10
  minute, ia 100 kW. Nu compară două calculatoare între ele, pentru că pot avea aceeași greșeală.
- **De ce butonul roșu merge prin fir?** Trebuie să oprească și când calculatorul a căzut.
- **Ai lucrat cu o baterie reală?** Spune adevărul. Proiectul este o simulare; arată că înțelegi pașii unei puneri în funcțiune.
- **Unde este AI-ul?** Nu este. Aici regulile sunt clare, deci un program obișnuit este mai sigur și gratuit.
- **Ce ai face mai departe?** Două defecte în același timp și o probă cu un aparat Modbus adevărat.
