Conventions tooling cannot check (layers, ViewModel state, migrations, strings, tests, releases): `CODING_STANDARDS.md`. Read it before writing or reviewing code.

`./gradlew test` rejects `--tests`; filter with `./gradlew testDebugUnitTest --tests "com.weyya.app.domain.*"`.

Verifying a UI or flow change on the emulator (boot, install, snapshot, simulated call, PR evidence): read `docs/agents/emulator.md` before running `adb` or `agent-device`.

## Agent skills

### Issue tracker

Linear (team Trellium, Initiative ¡Wey Ya!, label `repo:wey-ya`). GitHub Issues is the public inbox. See `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` + `docs/adr/` at the repo root. See `docs/agents/domain.md`.
