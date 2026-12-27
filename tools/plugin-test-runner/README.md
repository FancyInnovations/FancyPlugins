# Plugin test runner

The runner starts a fresh server, runs the plugin tests with a simulated player, then stops the server.

FancyHolograms runs daily at 03:30 UTC. To start it manually on GitHub, go to **Actions → Test FancyHolograms → Run workflow**.

## Run locally

Use Java 25 and run from the repository root. The default is FancyHolograms on Paper.

```bash
./gradlew :tools:plugin-test-runner:runServer
./gradlew :tools:plugin-test-runner:runServer -PtestProject=:plugins:fancynpcs-v2
```

For Folia, use `runFolia` instead of `runServer`. See the [FancyHolograms workflow](../../.github/workflows/test-fancyholograms.yml) for examples with specific builds, plugins and test profiles.

If a test fails, check `tools/plugin-test-runner/build/server/logs/latest.log` before the next run resets the server.

## Add a plugin

Include the test suite and `:libraries:plugin-tests` in the plugin's `shadowJar`. Add `src/test/plugin-tests.properties` to the plugin with its name and the full class name of its `FPTestSuite`.

```properties
plugin=FancyHolograms
suite=com.fancyinnovations.fancyholograms.tests.FHTests
```
