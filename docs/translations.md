# Adding a language

PsyFinity has German and English built in. Every further language is one text file.

1. Run the unit tests: `./gradlew :app:testDebugUnitTest`. They write `app/build/psy-i18n/template.tsv` with every English text of the app.
2. Copy it to `app/src/main/assets/psy-i18n/<code>.tsv`, where `<code>` is the two-letter language code (`fr`, `es`, `nl` …).
3. Write the translation behind the tab of each line. `{}` stands for a value the app puts in, such as a number or a title. Keep it, or use `{1}`, `{2}` to change the order.

The language then shows up under Settings → Language. A line without a translation shows in English. After new versions, the tests write `app/build/psy-i18n/<code>-missing.tsv` with the texts the file does not have yet.

Screens taken over from Jellyfin use the Android translations of the Jellyfin project and follow the same choice.
