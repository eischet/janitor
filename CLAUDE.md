# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What This Project Is

Janitor is an embedded scripting and expression language for JVM applications (Java 21). It is designed to be sandboxed by default, easy to embed, and accessible to non-expert users. See `README.md` and `overview.md` for language and embedding examples.

## Build & Test Commands

```bash
# Run all tests
mvn -q test

# Run tests for a single module
mvn -pl janitor-tests test
mvn -pl janitor-lang test

# Run a specific test class
mvn -pl janitor-tests test -Dtest=JStringTestCase

# Run a specific test method
mvn -pl janitor-tests test -Dtest=JStringTestCase#basics

# Build without running tests
mvn -DskipTests package

# Also run the integration tests (*IT.java, via failsafe); does not install anything
mvn verify
mvn -pl janitor-tests -am verify -Dit.test=MsGraphModuleIT
```

Coverage of the whole test suite (JaCoCo, report in `janitor-tests/target/site/jacoco-aggregate`) and mutation tests
(PIT, slow, report in `janitor-tests/target/pit-reports`; narrow down with `-Dpit.targetClasses=com.eischet.janitor.runtime.*`):

```bash
mvn -pl janitor-tests -am -Pcoverage verify
mvn -pl janitor-tests -am -Pmutation test
```

`mvn package` is the normal build; it runs the unit tests but not the integration tests. Integration tests run from `verify` on, so before every install and deploy.

No linter or auto-formatter is enforced. Follow 4-space indentation, braces on the same line, packages under `com.eischet.janitor.*`.

Commit messages are written in English, even when the conversation is in another language.

## Module Structure

| Module | Purpose |
|---|---|
| `janitor-api` | Public API interfaces and type system (`JanitorObject`, dispatch) |
| `janitor-lang` | Core compiler, ANTLR4 grammar, and runtime (`BaseRuntime`, `JanitorScript`) |
| `janitor-toolbox` | Shared utilities |
| `janitor-tests` | Main integration test suite |
| `janitor-demo` | Embedding example — start here to understand host integration |
| `janitor-jsr223` | JSR 223 `ScriptEngine` adapter |
| `janitor-repl` | REPL tooling |
| `janitor-logging` | Logging integration |
| `janitor-dbxs` / `janitor-orm` | Database and ORM support |
| `janitor-modules` | Optional plugin modules (`httpclient`, `files`, `os`, `brrr`, `mustang`, `msgraph`, `mcp`, `hue`, `enet`) |
| `janitor-maven-plugin` | Maven plugin (uses JUnit 4, unlike other modules) |
| `janitor-docs` | The language reference from `docs/reference` as class path resources (`JanitorDocs`) |

## Language Reference

`docs/reference/` is the language reference for people and AI models; `docs/README.md` explains how it is maintained.
Parts of it are generated from the dispatch tables, and all examples run as tests. After changing built-in methods or
modules, regenerate and check it:

```bash
mvn -pl janitor-tests -am test -Dtest=ReferenceDocsTest -Djanitor.docs.regenerate=true -Dsurefire.failIfNoSpecifiedTests=false
```

Every member of a built-in type needs a HELP text that starts with its call form (`"name(arguments): ..."`).

## Architecture: Compilation & Execution Pipeline

```
Source text
  → ANTLR4 (Janitor.g4)  →  JanitorParser / JanitorLexer
  → JanitorAntlrCompiler  →  AST / RunnableScript
  → BaseRuntime subclass  →  JanitorScriptProcess (execution)
```

Key classes:
- `JanitorRuntime` (interface) / `BaseRuntime` (abstract) — host provides a concrete subclass
- `JanitorEnvironment` — sandbox, module registry, host-exposed globals
- `RunnableScript` — compiled artifact; call `script.run(runtime, g -> g.bind("name", value))` to execute; it holds no runtime, so it can be kept and run with another one
- `JanitorObject` — root of the type system; all Janitor values implement this
- `Scope` / `ScriptSource` — variable scoping and module isolation

The grammar lives at `janitor-lang/src/main/antlr4/com/eischet/janitor/lang/Janitor.g4`. Modifying the grammar requires re-running ANTLR (Maven does this automatically on build).

## Testing Infrastructure

Tests extend `JanitorTest` (abstract base in `janitor-tests`) which wires up `OutputCatchingTestRuntime` and `TestEnv`. Test classes use `*TestCase` or `*Test` suffixes. Slow tests, and tests that need more than the JVM (e.g. a local HTTP server, which sandboxes may block), are integration tests named `*IT` and run by failsafe. Use JUnit Jupiter for all new tests except in `janitor-maven-plugin` (JUnit 4).

`sample-scripts/` contains example Janitor scripts used by tests and documentation.

## Security & Dependencies

Changes that touch sandboxing or security behavior should be reviewed against `SECURITY.md`. Avoid new external dependencies without clear justification.
