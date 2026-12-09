# CricMVP

[![Android CI](https://github.com/devKiNGCRiC/CricMVP/actions/workflows/android.yml/badge.svg)](https://github.com/devKiNGCRiC/CricMVP/actions/workflows/android.yml)

A ball-by-ball cricket scorer for local and gully matches. It names a fair Player of the Match and makes a shareable action card for every player.

CricMVP works fully offline on one phone. Every ball is saved the moment you tap it, so a match is never lost, even if the app is closed in the middle of an over.

No account, no ads, no internet permission: your matches stay on your phone ([privacy policy](docs/privacy-policy.md)).

> **Status:** v1.0 complete and release-ready (signed App Bundle, R8, CI). Google Play listing coming soon.

## Screenshots

| Home (light) | Home (dark) | New match |
|---|---|---|
| <img src="docs/screenshots/home-light.png" width="260" alt="Home screen in light mode"> | <img src="docs/screenshots/home-dark.png" width="260" alt="Home screen in dark mode"> | <img src="docs/screenshots/new-match-light.png" width="260" alt="New match setup screen"> |

| Scoring a chase | After a wicket | Innings break |
|---|---|---|
| <img src="docs/screenshots/scoring-chase.png" width="260" alt="Scoring screen during a run chase, with target and required rate"> | <img src="docs/screenshots/scoring-new-batter.png" width="260" alt="New batter sheet after a wicket"> | <img src="docs/screenshots/scoring-innings-break.png" width="260" alt="Innings break card with the target"> |

| Match history | Result and Player of the Match | Scorecard |
|---|---|---|
| <img src="docs/screenshots/home-history.png" width="260" alt="Home with a Resume banner for the live match and past matches below"> | <img src="docs/screenshots/result-potm.png" width="260" alt="Result screen with the Player of the Match and the points breakdown"> | <img src="docs/screenshots/scorecard.png" width="260" alt="Scorecard tab with batting, extras, fall of wickets and bowling"> |

| Player cards | The shared image (1080 × 1350) |
|---|---|
| <img src="docs/screenshots/player-cards.png" width="260" alt="Player cards screen: swipe through a card for every player, with a Share button"> | <img src="docs/screenshots/player-card.png" width="260" alt="Gold Player of the Match card with the score, name, points breakdown and result"> |

| Pro mode: tap where the shot went | Wagon wheels on the scorecard | Pro card with a mini wagon wheel |
|---|---|---|
| <img src="docs/screenshots/zone-picker.png" width="260" alt="Shot zone sheet: a cricket field split into eight zones, tap where the ball went"> | <img src="docs/screenshots/scorecard-wagon-wheels.png" width="260" alt="Scorecard with a wagon wheel for each batter: yellow fours, saffron sixes, red catches"> | <img src="docs/screenshots/player-card-pro.png" width="260" alt="Player of the Match card with a mini wagon wheel beside the name"> |

| About |
|---|
| <img src="docs/screenshots/about.png" width="260" alt="About screen with the app icon, version, privacy policy, source code and licence links"> |

## Progress

| Milestone | State |
|---|---|
| Project setup, design system, navigation | ✅ Done |
| Scoring engine: runs, extras, overs, strike rotation | ✅ Done, 10 unit tests |
| Scoring engine: wickets, retirements, innings end, target, result, last man stands | ✅ Done, 17 unit tests |
| Undo planner and wicket rules (Laws + house rules) | ✅ Done, 13 unit tests |
| Room database and repository (4 tables, exported schema, cascade deletes) | ✅ Done, 4 instrumented tests |
| New match screen (validation, steppers, house rules, scoring mode) | ✅ Done, 11 unit tests |
| Scoring screen (ball-by-ball pad, sheets, undo, landscape, survives process death) | ✅ Done, 17 unit tests |
| History and scorecard screens (resume banner, delete, tab per innings) | ✅ Done, 14 unit tests |
| Player of the Match and the result screen | ✅ Done, 14 unit tests |
| Shareable player cards (1080 × 1350 image, shared through the system share sheet) | ✅ Done, 7 unit tests |
| Pro mode: shot zones, wagon wheels, which stump was hit | ✅ Done, 23 unit tests + 1 instrumented test |
| Release: adaptive + themed icon, About screen, release signing, R8, privacy policy, GitHub Actions CI | ✅ Done |
| Final end-to-end verification: clean build, lint, process death ("Don't keep activities"), dark mode on every screen, TalkBack labels | ✅ Done |

## Features

- [x] Material 3 design system based on the Indian tricolour, with light and dark mode
- [x] Match setup: team names, overs, players, who bats first, Basic or Pro mode
- [x] Ball-by-ball scoring: runs, wides, no-balls, byes, leg-byes, all wicket types, strike rotation, overs, target, result
- [x] Unlimited undo, including a wicket together with the batter who came in after it
- [x] Crash-safe: every ball is saved the moment it is tapped, and scoring survives rotation and the app being killed; a "Resume" banner on Home takes you straight back
- [x] Match history and a full scorecard (batting with dismissals like "c Ravi b Amit", bowling, extras, fall of wickets)
- [x] **Player of the Match**: a transparent points formula, judged against each match's own scoring rate, with every point shown on the result screen
- [x] **Player action cards**: a shareable card for every player, with a gold card and points breakdown for the Player of the Match. Each card is drawn offscreen at a fixed 1080 × 1350, the 4:5 shape WhatsApp status and Instagram show in full, and shared as a PNG to any app
- [x] **Pro scoring mode**: after each scoring shot or catch, tap where the ball went on a field split into eight zones (or skip). Every batter gets a wagon wheel on the scorecard, and the shareable cards carry a mini one. Bowled and LBW can record which stump was hit. The zone picker works with TalkBack
- [x] **Gully house rules**: last man stands, no LBW, one-tip-one-hand catch
- [x] **Accessible and dark-mode ready**: every scoring button has a spoken TalkBack label, and every screen is designed for both light and dark mode

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | XML layouts, ViewBinding, Material Components (Material 3) |
| Architecture | MVVM: Fragment → ViewModel (StateFlow) → Repository → Room |
| Navigation | Single Activity, Jetpack Navigation with Safe Args |
| Storage | Room (SQLite) with KSP and exported schemas for safe migrations |
| Async | Kotlin Coroutines and Flow |
| Testing | JUnit 4, kotlinx-coroutines-test, Room in-memory tests |
| Release | R8 code + resource shrinking, signed Android App Bundle |
| CI | GitHub Actions: unit tests, debug build and Android Lint on every push and pull request |
| Min / target SDK | 24 / 37 |

## Architecture

```mermaid
flowchart TD
    UI["UI layer<br/>Fragments + XML (ViewBinding)"] -->|user actions| VM["ViewModel<br/>exposes StateFlow&lt;UiState&gt;"]
    VM -->|observes state| UI
    VM -->|suspend calls / Flow| REPO["MatchRepository"]
    VM -->|replay log| ENGINE["ScoringEngine + PotmCalculator<br/>(pure Kotlin, unit-tested)"]
    REPO --> DAO["Room DAO"]
    DAO --> DB[("SQLite<br/>matches, players, balls, events")]
```

**The ball log is the single source of truth.** Every delivery, and every "new batter" or "new bowler" choice, is saved as one row in an ordered log. The score, scorecard, Player of the Match and cards are all calculated by replaying that log through a pure Kotlin `ScoringEngine`. This makes Undo a simple delete, makes crashes harmless, and lets every rule be unit-tested without an emulator.

## Player of the Match formula

Points are judged against the match itself, not against fixed numbers. Gully matches range from 4 overs to 20, on surfaces from concrete to grass.

The match's par rate is: **runs per ball = total runs ÷ total legal balls**.

| Part | Points |
|---|---|
| Runs | +1 per run |
| Boundaries | +1 per four, +2 per six (on top of the runs) |
| Batting tempo | 0.5 × (runs − balls faced × par rate), when at least 6 balls were faced |
| Wickets | +20 each |
| Bowling economy | 1 × (balls bowled × par rate − runs conceded), when at least 6 balls were bowled |
| Fielding | +8 per catch, run out or stumping |

**Worked example.** A 6-over match: 100 runs in 72 legal balls across both innings, so par = 100 ÷ 72 ≈ 1.39 runs a ball.

| | Batter: 30 off 18 (3 fours, 1 six) | Bowler: 2 overs, 2 for 12 |
|---|---|---|
| Runs | +30 | |
| Boundaries | 3 × 1 + 1 × 2 = +5 | |
| Batting tempo | 0.5 × (30 − 18 × 1.39) = +2.5 | |
| Wickets | | 2 × 20 = +40 |
| Bowling economy | | 12 × 1.39 − 12 = +4.7 |
| **Total** | **37.5** | **44.7** |

The bowler is Player of the Match: two wickets for 12 in a high-scoring game did more to decide it than a quick 30. A six on its own is worth 6 + 2 = 8 points. If there's a tie on points, the player from the winning team wins; if that still doesn't split them, the one with more wickets, catches, run outs and stumpings. The code is [`PotmCalculator.kt`](app/src/main/java/com/devking/cricmvp/domain/potm/PotmCalculator.kt).

## Design

- **Colours:** saffron, Ashoka chakra navy and India green, with white surfaces (pure black in dark mode). Red marks wickets, yellow marks fours, and saffron marks sixes.
- **Tricolour stripe:** a thin saffron-white-green stripe sits under the navy app bar, and also appears on the scoreboard and player cards.
- **Fonts:** both are from the Indian Type Foundry and cover Devanagari, so a Hindi version needs no font change.
  - [Teko](https://fonts.google.com/specimen/Teko): a condensed, scoreboard-style face, used for scores and headings.
  - [Hind](https://fonts.google.com/specimen/Hind): used for body text.

## How to run

1. Install Android Studio (latest stable).
2. Clone the repository:
   ```bash
   git clone https://github.com/devKiNGCRiC/CricMVP.git
   ```
3. Open the folder in Android Studio, let Gradle sync, then run the `app` configuration on an emulator or a phone (Android 7.0+).

Run the unit tests (126 so far, on the plain JVM, no emulator needed):

```bash
./gradlew test
```

Run the database tests (5, on a running emulator or a connected phone):

```bash
./gradlew connectedDebugAndroidTest
```

Build a signed release (App Bundle for Google Play):

1. Create an upload keystore in Android Studio (**Build → Generate Signed App Bundle / APK → Create new**).
2. Copy `keystore.properties.example` to `keystore.properties` and fill in its path and passwords. This file and the keystore are git-ignored.
3. Run:
   ```bash
   ./gradlew bundleRelease
   ```
   The bundle is written to `app/build/outputs/bundle/release/`. Without `keystore.properties` the same command still works and makes an unsigned bundle (this is what CI and other clones do).

## Licence

Code: [MIT](LICENSE). Fonts: SIL Open Font License (see `app/src/main/assets/licenses/`).

Built by [Raj Roy](https://rajroy.pages.dev) · [GitHub @devKiNGCRiC](https://github.com/devKiNGCRiC)
