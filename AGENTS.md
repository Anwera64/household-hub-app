# Agent Guidelines & Workflow Rules

This is the Household Hub app (Kotlin Multiplatform client for Android and iOS).

## Where things live
- The hub backend and the homelab configuration are in other (private) repositories. This app's issues and docs (its wiki) are in the private GitLab project `home/household-hub-app`; GitHub's Issues and wiki are off. Keep home-setup details out of this public repo. The design docs are in the backend's private wiki, and the hub's API contract is read from the private repository `household-hub-contract`.

## Design
- Designs live on a design canvas. Each issue links the frames it builds, and the design docs in the backend's private wiki have the canvas's link.
- Each flow has up to three pages: Live (the latest release), Building (merged or being built, not released yet) and Next (designed, not started).
- Each component on the canvas names the composable that draws it: change or reuse that one rather than writing a new one.
- At a release, the Building frames it carries move to Live.

## Plan first
- Investigate read-only, then present a plan through plan mode (problem, architecture, file-by-file changes, open questions, verification) and wait for explicit approval before writing, deleting, or running anything that modifies state.
- This covers every change, including one-line fixes and follow-ups in the same session. Don't write plan files into the repository.

## Test-driven development
- Work in red-green-refactor cycles: write the test and watch it fail before any implementation code, then the minimal code to pass, then refactor with the full suite green.
- Each plan lists its cycles in order, with the Red tests and their expected failures, the Green change, and the Refactor step.
- Test conventions (names, robots) are in "Tests" below.

## Clean architecture
Dependencies point inward: `presentation -> domain <- data`.
- **domain** is the core: entities, use cases, repository interfaces and domain exceptions. It depends on no framework, database or other layer.
- **presentation** depends only on domain: UI, their models, and mappers to domain.
- **data** depends only on domain: it implements the repository interfaces, with data sources, storage models and mappers to domain.
- Models never cross a layer boundary; each boundary has its own mappers, so a model change doesn't leak.
- Wiring happens only in DI code, and only the app's root assembles the graph.
- Boundary tests enforce these rules on every test run and in the pre-commit hook. A new rule gets a test.
- **Client (Kotlin Multiplatform):** Gradle modules `:core:domain`, `:core:data` and `:core:presentation`, each with its own Koin module, assembled by the app. Boundaries are tested in `shared/src/jvmTest/.../architecture/`.

## Screen actions
- A screen's `Content` takes its state and one `onAction`. What the person does is a sealed `XxxAction` named like the UiState (`ChatSessionAction` beside `ChatSessionUiState`), and the ViewModel handles every case in `onAction(action)`, navigation included.
- Leaving the screen goes through a one-shot `XxxEvent`: the ViewModel sends it, and the Screen collects it with `ObserveEvents` and calls the navigation callback it got from the nav graph.
- Components inside a screen take the screen's `onAction`, not an action type of their own. Slots (`@Composable` lambdas) aren't actions.
- `ScreenActionTest` checks every `*Content` under `screens/`. Its exemption list names the screens that haven't moved yet: each screen's issue takes its own entries out, and nothing is added. Run it with `:shared:jvmTest --rerun-tasks`, since Gradle can skip the source scans after edits made only outside `shared`.

## Sub-Agent Rule: Keep Token Cost Down
- **Delegate what doesn't need the main model's judgement:** **Sonnet** for simple, well-specified tasks, **Haiku** for the most basic ones (lookups, boilerplate, doc checkboxes).
- **The main agent keeps design decisions** and reviews every delegated diff before it is committed.
- **Hand-offs are complete:** a sub-agent starts cold, so give it the tests, specs and file paths it needs.

## Builds
- Build and test client (Kotlin) code before committing; if the environment can't build it, say so clearly in the commit and PR.

## Branches and releases
- Trunk-based: `master` is the trunk. New work branches from `master`, one branch per ticket, named `{type}/{issue number}` after its issue: `feat/281`, `fix/5`, `chore/12`. The type is `feat`, `fix` or `chore`. Renovate's `renovate/…` and the `release/x.y` branches keep their names. A branch reaches `master` through a pull request.
- Every PR carries exactly one of the labels `feature`, `fix`, `dependencies` or `chore` (`labels.yml` checks it, and the release notes are grouped by it).
- Only `release/x.y` releases: merging a bump of `app.version` in `gradle.properties` there releases it, tagged `v<version>`. It is marked latest when its version is the highest tag, and its notes start at the version before it. Master never releases; it carries the latest released version.
- A release is checked against the contract of the highest released hub version, the hub in production, before anything is uploaded: the hub releases and deploys first. Pull requests check against the hub's master.
- A slice ships from `release/x.y`, cut off `master` once the slice is done: the bump to x.y.0 goes there, and `master` moves on to the next slice. After x.y.0 is out, a sync PR sets master's `app.version` and `iosApp/project.yml` to x.y.0, labelled `chore` and `shipped-in-patch` (it brings nothing new, so no release notes list it).
- Patches for the latest minor: fix on `master` first, then cherry-pick into `release/x.y`. No new release branches for older minors. The `patch-release` skill walks through it, labels the `master` PR `shipped-in-patch` afterwards so the next minor's notes leave it out, and ends with the same sync PR.
- The daily `version-sync.yml` workflow fails when master's `app.version` is behind the highest release tag: a sync PR was forgotten.
- Testing a PR on the phone against the dev hub is the `test-pr` skill; a hub change it needs goes to the dev hub first, with the backend repo's `test-mr`.
- Every manual-test step in a PR starts with `[QA]` (a test hub with a fake model and an emulator can run it), `[real model]` (answer quality, tool choice, timings) or `[you]` (a real phone, production, a judgement call). A step that needs two takes the stronger tag: `[you]` over `[real model]` over `[QA]`.

## Tests
- Name every test `` `GIVEN <situation> WHEN <action> THEN <outcome>` ``, in household language rather than class or method names. The name carries the structure: the body has no `// GIVEN`, `// WHEN` or `// THEN` comments.
- No commas in a backticked name: Kotlin/Native rejects them, and `commonTest` compiles for iOS too, so a green `jvmTest` proves nothing. `TestNameCompatibilityTest` catches it.
- Android instrumented tests (`androidTest`, `androidDeviceTest`) use underscores, `GIVEN_x_WHEN_y_THEN_z`: a space isn't legal dex below API 30, and minSdk is 26.
- Unit and ViewModel tests do one action on the subject. A test that needs two actions is two tests.
- Screen and component tests go through a robot: one `<Screen>Robot` per screen or component, reached with `on<Screen> { … }` inside `runScreenTest`, with only the hub faked. Robot methods are what a person does or sees (`removes`, `seesMemory`, `cannotRemove`), and on-screen text comes from the string resources, never from copied literals. A robot script may chain actions and checks.
