# newm's documentation, by language

| Language | Where | How much |
|---|---|---|
| English | [en/](en/README.md) | everything; the original |
| Русский | [ru/](ru/README.md) | everything |
| Deutsch | [de/getting-started.md](de/getting-started.md) | getting started; the notes of the default `config.kts` (machine translation) |
| Español | [es/getting-started.md](es/getting-started.md) | getting started; the notes of the default `config.kts` (machine translation) |

The German and Spanish texts are machine translations. Corrections are very welcome, as a pull request or an issue.

## Adding a language

Three small steps; any of them alone is already useful.

1. **The notes of `config.kts`.** Copy `templates/i18n/config.ru.txt` to `config.<code>.txt` (`fr`, `pt`, ...).
   Each `en:` line stays as it is, the line under it starts with your code and has the same words in your language.
   Add the code to `LANGUAGES` in `api/newm-util/src/main/kotlin/newm/TemplateText.kt`. newm then writes the notes in that
   language when the system's language (`LANGUAGE`, `LC_ALL`, `LC_MESSAGES`, `LANG`) says so, for a new `config.kts`.
   A ready configuration has a table of its own, `<name>.<code>.txt`; one without a table stays in English.
   `./gradlew test --tests 'newm.TemplateTest'` says which notes have no words yet.
2. **This documentation.** Make `docs/<code>/getting-started.md` from `docs/de/getting-started.md`, add a line to the table above.
   Whole pages can follow one at a time, under the same names as in `docs/en/`.
3. **newm's menus.** These are translated apart, in `api/newm-util/src/main/kotlin/newm/bar/`; today English and Russian.
