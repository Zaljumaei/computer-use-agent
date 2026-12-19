# Computer Use Agent

DaiL Xmas Hackathon · Java 25 · DeepSeek Responses API

Give the agent a task in natural language. It observes a browser or desktop, asks DeepSeek for the next action, executes one tool call and checks the new state. The Swing interface shows the activity log and final result.

## Quick start

Use JDK 25, Maven 3.9 and an installed Microsoft Edge browser. Google Chrome also works with `-Dbrowser.channel=chrome`. The desktop tools target macOS.

1. Run `mvn -version` and check that Maven uses JDK 25. On macOS, use `export JAVA_HOME=$(/usr/libexec/java_home -v 25)` if needed.
2. Run `mvn test` from the project root. Tests use local HTTP servers, a temporary browser profile and simulated model responses. No API key is needed.
3. For live runs, copy `.env.example` to `.env` and set `DEEPSEEK_API_KEY` locally. Alternatively export it in your shell. The default model is `deepseek-flash`.
4. In IntelliJ, open the Maven project and run `org.example.ui.AgentApp`. Use the project root as the working directory.

**Privacy and control.** Live runs can incur API charges. Use an isolated test account or VM. The model receives screenshots, task text, observations and tool results. Desktop mode captures the entire primary screen and controls the mouse and keyboard without per-action confirmation. Grant Accessibility and Screen Recording permissions only in the test session. Never use private accounts or sensitive data. Prompt instructions cannot guarantee that an action is safe.

## Try it

Select **BROWSER**, enter the following task and click **Run agent**.

> Open https://example.com, read the main heading and save it in heading.txt.

Check the final result and `output/heading.txt`. **Stop** requests cancellation. An active API or browser call may take time to return.

To start Swing from a terminal, run:

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.1:java -Dexec.mainClass=org.example.ui.AgentApp
```

For a single CLI task:

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.1:java \
  -Dexec.mainClass=org.example.Main \
  -Dexec.args="--browser Open https://example.com and report the main heading"
```

Use `--desktop` for macOS or omit the flag for keyword-based selection. Running `Main` without any arguments starts the built-in Düsseldorf–Cologne train task in desktop mode. Use Ctrl+C to stop the CLI.

## Design and limits

- [AgentService](src/main/java/org/example/AgentService.java) provides synchronous and asynchronous entry points for the terminal, Swing and other Java callers.
- [AgentLoop](src/main/java/org/example/AgentLoop.java) coordinates observations, task memory, repetition checks and verification within 50 model calls.
- [Browser tools](src/main/java/org/example/tools/browser) use Playwright with a separate browser profile. [RobotDesktop](src/main/java/org/example/tools/RobotDesktop.java) uses Java Robot. Each run uses one mode.
- [FileTools](src/main/java/org/example/tools/files/FileTools.java) reads, creates and appends explicitly named small TXT files under `output/`. Writes are checked by reading them back. PDF parsing and directory listing are not included.
- Model-based visual verification can miss small changes. The test suite verifies the components locally. A live demonstration requires a working DeepSeek account.

See the [project overview](context/projekt_übersicht.md) and [progress tracker](context/progress_tracker.md) for development notes in German.
