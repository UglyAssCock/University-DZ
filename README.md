# University DZ

Android app for Algerian LMD students (L1 to M2), fed by a robot that finds, checks, classifies and
hosts university PDFs every day. Everything runs on GitHub: no PC needed.

```
targets.json ─► hunter.py ─► pdf-vault release (PDF files)
                    └──────► data/catalog.json ─► Android app
```

## First setup (phone browser, about 5 minutes)

1. **Gemini key.** Create a free key at <https://aistudio.google.com/apikey>. In this repository open
   *Settings › Secrets and variables › Actions › New repository secret*, name it `GEMINI_API_KEY` and
   paste the key.
2. **Permissions.** *Settings › Actions › General › Workflow permissions* › **Read and write
   permissions** › *Save*.
3. **First hunt.** *Actions › Auto Hunter › Run workflow*. It then runs by itself every day at
   03:00 UTC. Scheduled runs only work from the `main` branch.
4. **Install the app.** *Actions › Build* › open the latest run › *Artifacts* ›
   `UniversityDZ-debug-apk`. Open the ZIP in your file manager and install the APK. Sign in to GitHub
   in the browser first, or the artifact cannot be downloaded.

If the *Settings* tab is hidden on your phone, turn on "Desktop site" in the browser menu.

## Publish on Google Play

1. Add a secret `KEYSTORE_PASSWORD`: at least 20 random characters. **Keep a copy.**
2. Run *Actions › Create signing key (run once)*, download the `KEYSTORE_BASE64` artifact and open
   the text file inside. Copy all of it into a new secret named `KEYSTORE_BASE64`. **Keep that file.**
3. Replace the four test IDs in
   [`AdConfig.kt`](app/src/main/java/com/universitydz/app/ads/AdConfig.kt) with your AdMob IDs.
4. The next *Build* run produces a signed `UniversityDZ-release-aab` to upload in the Play Console.

## Removing a document

The app has a "report a document" link that opens an issue here. To remove a file, add its `id`,
`sha256`, URL, or a whole website host to `data/blocklist.json`:

```json
{ "blocked": ["eaeef851d0b3d2e6", "www.example.dz"] }
```

The next hunt deletes it from the vault and the catalog, and never adds it again.

## Adjusting the robot

| What | Where |
| --- | --- |
| Modules to look for | `scripts/targets.json` |
| Position in the queue | `cursor` in `scripts/state.json` |
| Modules per run (5 to 8) | *Run workflow* menu, or `DEFAULT_TARGETS` in `scripts/hunter.py` |
| Gemini models | repository **variables** `GEMINI_SEARCH_MODELS` and `GEMINI_CLASSIFY_MODELS`, comma separated |

Each run prints why every link was kept or refused. If Gemini's free quota runs out, the search
continues with DuckDuckGo. If no model can classify, the run stops and resumes at the same module
the next day.

## Good to know

- PDFs belong to their authors. Each catalog entry keeps its `source_url`. Act quickly on removal
  requests.
- Lists of students and marks are refused by fixed rules, then by Gemini. No filter is perfect, so
  look through the catalog now and then.
- `app/debug.keystore` is public on purpose: it only lets a new test APK install over the old one.
