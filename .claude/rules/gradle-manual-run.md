# Gradle: ask before running

Do not run `./gradlew` (build, test, compile, bootRun, spotless*, openApiGenerate, or any
other task) without the user's approval. `.claude/settings.json` marks Gradle commands as
"ask", so the permission prompt is the approval step.

When a Gradle step is needed, state the exact command(s) from the repo root and why.
If the user declines, continue without that step and do not re-ask for the same step
unless requirements change. If the user says to run Gradle freely for the conversation,
that holds until they say otherwise.
