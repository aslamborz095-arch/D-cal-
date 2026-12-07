# Décalé — Planning, sommeil, paie

App Android pour travailleurs de nuit et en horaires postés.

- `web/index.html` : l'application (une page, hors ligne, données locales).
- `app/` : coque Android (WebView, Google Play Billing 8, rappels en notification, partage de fichiers).
- `store/` : fiche Play Store, politique de confidentialité, icône, bannière, captures.
- `.github/workflows/android.yml` : compile un APK de test et un bundle .aab signé à chaque push sur `main`.

## Pont JavaScript (`window.Android`)
| Méthode | Rôle |
|---|---|
| `isPremium()` | état Premium enregistré |
| `purchase(sku)` | lance l'achat (`decale_monthly`, `decale_annual`, `decale_lifetime`) |
| `restore()` | relit les achats Google Play |
| `scheduleReminders(json)` | programme les rappels `[{at,title,text}]` |
| `askNotif()` | demande l'autorisation des notifications (Android 13+) |
| `saveFile(name,data,type)` | partage un fichier (.ics, .json) |

Retour natif → page : `window.onPremium(true|false)`.

## Signature
Secrets GitHub (les mêmes que CodePlay conviennent) : `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Sans eux, seul l'APK de test est utile.
