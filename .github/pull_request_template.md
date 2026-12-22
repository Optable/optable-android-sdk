<!-- Title: `type(scope): summary` (conventional commits), scope optional, `!` after the type or scope for a breaking change. ex: `feat: allow setting the HTTP Origin header`, `feat!: restrict Custom identifiers to c / cN and add OptableVID`. Types: feat|fix|perf|refactor|test|docs|ci|chore -->
## Why

<!-- What problem does this solve? Link Slack/Sentry/issue if relevant -->

## What Changed

<!-- Bullet points: [component]: change + reason if non-obvious.
     Components: android_sdk, DemoAppJava, DemoAppKotlin, CI -->

## How to Test

<!-- How to QA/Test this PR -->

- [ ] `./gradlew test` passes
- [ ] Verified in DemoAppJava / DemoAppKotlin
- [ ] README updated (if public API changed)

<!-- Screenshot or recording from a demo app if behavior is visible -->

## Notes

<!-- Tradeoffs, edge cases, migration steps, follow-ups -->

- [ ] Breaking change
- [ ] Requires release <!-- a vX.Y.Z tag should be published after merge, with optableVersionName (and optableVersionCode) in gradle.properties already bumped to match -->
