# BookAmigo canonical QA defect register

| ID | Screen | Symptom | Confirmed root cause | Regression protection | Evidence | Status | Checkpoint |
|---|---|---|---|---|---|---|---|
| AUTH-001 | All auth | Excessive top blank area / clipped roof | Root `Scaffold` applied authenticated shell padding to auth screens, then auth applied its own safe-area/scroll handling | `tests/unit/mobile-auth-layout.test.mjs`, shared root viewport gate and runtime captures | `auth-root-cause-initial.png`, `auth-root-cause-scrolled.png` | CLOSED | `cb1a6c7` |
| AUTH-002 | Auth footer | Bottom controls hidden or unreachable | Same duplicated root padding plus artificial auth viewport constraints | `tests/unit/mobile-auth-layout.test.mjs`, single-scroll scaffold and keyboard capture | `auth-keyboard-fixed.png` | CLOSED | `cb1a6c7` |
| AUTH-003 | Role selector | Professional icon unclear | Replaced manual glyph with shared HardHat wearer vector | `tests/unit/mobile-auth-layout.test.mjs`, shared icon runtime capture | `helmeted-professional-runtime.png` | CLOSED | `8d1ab6d` |
| AUTH-004 | Login | Raw technical timeout text | Screen exposed API exception text directly | `tests/unit/mobile-auth-layout.test.mjs`, shared customer-friendly error mapping and validation capture | `auth-validation-error-fixed.png` | CLOSED | `cb1a6c7` |

Defects reopen if they reappear in a runtime capture or interaction test.
