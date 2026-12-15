> Historická dokumentace 0.13-dev. Aktuální postup a rozsah změn: [SECURITY_REPORT.md](SECURITY_REPORT.md). Interní stahování a instalace APK jsou odstraněny; starý instalační postup neplatí.

# Trvalé podepisování Pocketu – návrh migrace, ne automatický updater

První APK 0.3 bylo podepsáno dočasným debug klíčem na GitHub runneru. Pokud tento klíč nebyl uložen, další APK podepsané jiným klíčem jej běžně nemůže aktualizovat. SHA-1 certifikátu není soukromý klíč a nelze z něj klíč obnovit. Pro starou instalaci 0.3 ručně ulož důležité názvy a odkazy, protože nemá úplný export zálohy.

1. Nejprve dokonči testy 0.3.1. Na oddělené větvi sestav 0.12-dev s již funkčním workflow; ověř Java testy, lint a APK. Debug klíč pro testy není produkční klíč.
2. Až bude k dispozici důvěryhodný počítač s Android Studio, vytvoř dlouhodobý podpisový klíč lokálně přes Build → Generate Signed Bundle / APK → APK → Create new. Použij jedinečné silné heslo a bezpečně uschovej šifrovanou zálohu keystore i hesla odděleně. Nic z toho neposílej do chatu, veřejného repozitáře ani Dotovi. Nevytvářej klíč jako běžný veřejný CI artefakt.
3. Sestav release APK z prověřeného zdrojového kódu. Zachovej applicationId `cz.desktoptools.pocket`, zvyšuj versionCode. Tento projekt má 11; pro další vydání použij vyšší číslo. Nejdříve ověř APK příkazem `apksigner verify --verbose --print-certs` z Android SDK Build Tools; zaznamenej veřejný SHA-1 certifikátu a SHA-256 APK. Je-li předchozí certifikát jiný a původní klíč nelze získat, bude jednorázově nutná přeinstalace po bezpečné záloze.
4. Založ Android OAuth klienta v existujícím Google projektu pro package name `cz.desktoptools.pocket` a SHA-1 skutečného dlouhodobého podpisu. Windows JSON ani dočasný SHA-1 se nepoužívají pro finální instalaci.
5. Před publikováním otestuj instalaci, zálohu, obnovu a aktualizaci s vyšším versionCode a stejným podpisovým klíčem na necitlivých záznamech. Dotovi předávej až hotové podepsané APK, veřejné otisky a dokumentaci. Ruční kontrola a ověřené stahování s potvrzením systémové instalace jsou implementovány experimentálně. Viz UPDATER_KONTRAKT.md. Nejsou ověřeny na Androidu.

Oficiální dokumentace: https://developer.android.com/studio/publish/app-signing a https://developers.google.com/android/guides/client-auth
