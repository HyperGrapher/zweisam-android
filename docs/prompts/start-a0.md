# Start prompt for A0

First do "Before A0" in [environment.md](../plan/environment.md). Then paste this into Claude Code with this repository attached.

```
Read CLAUDE.md, docs/plan/README.md, docs/plan/architecture.md, docs/plan/speech.md, docs/plan/ci.md and docs/plan/a0-foundation.md.

Build milestone A0 Foundation and speed check on a new branch a0-foundation, exactly within its scope. Don't start A1.

Before you write code, clone the public repository HyperGrapher/flove next to this one and read its GitHub workflows and Gradle setup, because it builds for the same phone. Take what fits and leave the rest. Then tell me in two or three sentences how you will go about it, and go on without waiting for me.

docs/plan/bridge/ holds the tested connection between TinyASR and Kotlin. Use it and don't write a new one.

The two screens of A0 have to match docs/mockups/android.html, screens a0/speed and a0/crash, within this milestone.

You can't try anything on my phone and I can't use adb. The Android 8 emulator in GitHub Actions is your phone. Don't call the milestone finished until that job is green.

When every point under "Checks" is true, update docs/plan/progress.md and open one pull request. In the description, write what changed, how you checked it, what I have to do, and a short phone test with what I should see. I merge it myself.
```

For the next milestones, use the same prompt with the new milestone's file, branch name, the files it names under "Read", and its mockups. Example for A3: read `docs/plan/a3-write-translate.md`, `docs/plan/architecture.md` and `docs/plan/backend.md`, clone the public repository `HyperGrapher/zweisam-stt` for the logic to carry over, and attach a screenshot of every state beside its mockup.
