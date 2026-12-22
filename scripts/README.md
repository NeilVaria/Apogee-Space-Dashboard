# Host tooling (not Android production code)

Run from repository root using desktop Python 3.10+ (CI proposes 3.12):
```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r scripts/requirements-fixtures.txt
python scripts/check_fixtures.py
python -m unittest discover -s scripts -p 'test_*.py'
```
Windows PowerShell alternative: `py -m venv .venv`, then use `.venv\Scripts\python.exe` for pip and commands (no activation necessary). Dependency is host-only; installing requires network or existing package cache. No API access required for execution. The gate checks six named V1.0 synthetic scenarios (`test-fixtures/*.json`) plus six V1.2 expanded-feature synthetic scenarios (`test-fixtures/v1.2/*.json`), JSON Schema and additional normalized rules, and reference expectations. It fails nonzero on malformed/missing scenarios or expectation mismatch. Negative unit tests exercise both V1.0 and V1.2 gates. It is NOT the Android implementation, provider schema, cache/refresh test, or physical proof. Future Java tests must independently run against app behavior.

Optional GitHub CI workflow runs the same checks; no remote configured or CI run yet. Pin/verify dependency policies and action versions when enabling remote CI. Android automation comes after B02, scope approved. Future install/screenshot scripts must verify serial and never flash/wipe/uninstall/provision without consent.
