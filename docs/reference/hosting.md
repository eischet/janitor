# Hosting Janitor

This part is for developers of applications that embed Janitor (hosts). It explains how a host gives scripts modules
and global variables, and how it documents them on top of this reference. The Java API itself is described in its
Javadoc; `janitor-demo` in the Janitor repository is a complete, small host.

<a id="embedding"></a>

## Embedding in a nutshell

A host has an **environment** (a subclass of `JanitorDefaultEnvironment`) that holds the modules and the shared built-in
scope, and a **runtime** (a subclass of `BaseRuntime`) that compiles and runs scripts and receives their output.

```java
JanitorDefaultEnvironment env = new JanitorDefaultEnvironment(new JanitorFormattingLocale(Locale.GERMANY)) {
    @Override
    public void warn(String message) {
        log.warn(message);
    }
};
Janitor.setUserProvider(() -> env);  // once per application, before the first script runs
BaseRuntime runtime = new BaseRuntime(env) {
    @Override
    public JanitorObject print(JanitorScriptProcess process, JCallArgs args) {
        log.info(args.getList().stream().map(JanitorObject::janitorToString).collect(Collectors.joining(" ")));
        return JNull.NULL;
    }

    @Override
    public void warn(String warning) {
        log.warn(warning);
    }
};
RunnableScript script = runtime.compile("discount-rule", source);  // throws JanitorCompilerException
JanitorObject result = script.run(runtime, process -> process.bind("order", orderObject));
```

`Janitor.setUserProvider` tells Janitor which environment creates its values, such as strings and lists; without it, most
scripts fail with "No JanitorEnvironmentProvider was found". Libraries leave this call to the application.

A compiled script belongs to the environment, not to the runtime it was compiled with: every run names the runtime, and a
host can keep compiled scripts as long as it likes, e.g. in a cache, and run them with a different runtime each time, such
as one that logs into the log of the current job. Inside a running script, `process.getRuntime()` is the runtime to use.

The `JanitorFormatting` passed to the environment decides how dates and numbers are formatted where a script does not
give a pattern, e.g. `date.format()`. Where it does, as in `"%.2f".format(x)`, `date.format("MMMM")` or `parseDate`, the locale of the
environment decides about decimal separators and the names of months and weekdays. It is that of the Java VM unless the host
calls `env.setLocale(locale)`.

<a id="script-time-zone"></a>

Dates and datetimes have no time zone. The time zone of a script decides what `@now` and `@today` are and how datetimes are
converted to and from points in time (`epoch`, `toEpoch()`, `formatAtTimezone`). `env.setZoneId(zone)` sets the default for
all scripts of the environment; without it, that is the zone of `DateTimeUtils` (the one of its `TimeZoneSource`, else that of
the Java VM). A host can give a single run another zone in the setup callback, e.g. that of the user it runs for:
`process.setZoneId(zone)`. Scripts cannot change the zone, and datetimes that exist already keep their values. Code that has
no process still uses the zone of `DateTimeUtils`: the conversion of `java.util.Date` and `java.sql.Timestamp` values that a
host passes in, datetimes in JSON, and `Janitor.now()`.

<a id="registering-modules"></a>

## Registering modules

Modules for `import name;` are registered with the environment:

```java
env.addModule(CollectionsModule.REGISTRATION);
env.addModule(PdfModule.REGISTRATION);
env.addModule(new JanitorModuleRegistration("billing", BillingModule::new));
```

- `JanitorModulesCommon.registerCommonModules(env, includingNonSandboxed)` (artifact `janitor-modules-common`)
  registers the usual standard modules; `files` and `os` only with `includingNonSandboxed = true`. See the table in
  [modules.md](modules.md#standard-modules).
- `env.autoDiscoverModules()` registers all modules that `DiscoverableModules` services on the class path provide
  (`java.util.ServiceLoader`).
- Register a module only for scripts that may use everything it offers: Janitor does not restrict what a registered
  module can do. `files`, `os`, `httpclient`, `msgraph`, `mcp`, `docusign`, `brrr`, `hue` and `enet` reach outside the process.

<a id="writing-modules"></a>

## Writing a module

A module is a `JanitorModule`, usually a `JanitorComposed` with a dispatch table. Every method and property needs a HELP
text that starts with its call form, as the built-in types do: then `help(...)` works in scripts, and the host can
generate tables like those in [builtins.md](builtins.md) from it.

The simplest way is a `Signature` for each method. It names the parameters, their types and default values, what the
method returns, and what it does. The dispatch table takes the HELP text (with the call form), the parameter metadata
for editors and the binding of the arguments from it, so the three cannot drift apart:

```java
public class BillingModule extends JanitorComposed<BillingModule> implements JanitorModule {
    private static final DispatchTable<BillingModule> DISPATCH = new DispatchTable<>(BillingModule::new, false);

    private static final Signature INVOICE_TOTAL = Signature.method("invoiceTotal")
            .param("invoiceNumber", ScriptType.STRING)
            .optional("currency", ScriptType.STRING, "EUR")
            .returns(ScriptType.FLOAT)
            .help("Returns the total of the invoice, as a float.");

    static {
        DISPATCH.addMethod(INVOICE_TOTAL, (self, process, args) ->
                process.getBuiltins().floatingPoint(lookUpTotal(args.requiredString("invoiceNumber"), args.string("currency"))));
    }

    public BillingModule() {
        super(DISPATCH);
    }
}
```

The HELP text becomes `invoiceTotal(invoiceNumber, currency = "EUR"): Returns the total of the invoice, as a float.`
Scripts may call `invoiceTotal("R-1")`, `invoiceTotal("R-1", "USD")` or `invoiceTotal("R-1", currency = "USD")`. The
arguments are bound by the same rules as for script functions, before the method runs: missing, surplus and unknown
arguments fail the call without the method being called. `SignatureArguments` reads them by name: `string`,
`requiredString`, `integer`, `bool`, `seconds` (a duration or a number), `object`/`required` for a given class, `get`,
`has`, and `rest`/`options` for `*rest` and `**options` parameters, which the builder adds with `rest(...)` and
`options(...)`. Default values are null, strings, integers, floats or booleans.

Methods registered with `addMethod(name, ...)` get the raw `JCallArgs` instead and set the HELP text themselves.
`args.size()` and `args.get(i)` see only the positional arguments; named arguments are read with
`args.getByName("currency")`, or all of them with `args.asKwargs(...)`. A named argument that such a method has not read
when it returns fails the call with "unexpected named argument", so a misspelled name is not ignored, but only after the
method has run.

Methods registered with `addBuilderMethod(name, ...)` return the object they are called on, for chains like
`mail.setTitle("Hello").send()`. Their `RETURNS` metadata is `ScriptType.SELF`, so editors know the type of the result: the
object's own type, also where the method comes from a parent table. The same holds for `apply(map)`, which a table adds with
its first writable property, so that modules and read-only objects do not offer it; `addApplyMethod()` adds it to a table
whose objects take assignments of their own, like maps.

<a id="module-resolvers"></a>

## Resolving modules by name

`import "NAME" as alias;` asks the environment's module resolvers, which the host adds with
`env.addModuleResolver(resolver)`. A resolver returns a module for a name, or `null` if it does not know the name; the
resolver added last is asked first. Use this form for modules whose names are not Java identifiers, that are looked up in
a database, or that are themselves Janitor scripts:

```java
env.addModuleResolver((process, name) -> {
    String source = scriptRepository.findModuleSource(name);   // e.g. scripts that users maintain in the host
    return source == null ? null : ScriptModule.moduleFromScript(process, name, source, null);
});
```

A module made from a script exposes the variables and functions defined at the top level of that script, except names that
start with an underscore (`ScriptModule.isExported`). Hosts that build such modules themselves read their attributes with
`Scope.get`, which only answers the names a scope defines itself, and the same rule, so that neither the environment's
globals nor private names show through.

To resolve names relative to the importing script, e.g. `import "./helpers" as h;`, a resolver needs to know where that
script came from. The host records it when compiling: `runtime.compile(name, source, origin)` stores `origin` (any string,
e.g. the absolute path of a file or a key in a database) in the script's `ScriptSource`. While an import runs,
`process.getCurrentLocation().getModule()` is the `ScriptSource` of the script that contains the import statement, so
`getOrigin()` tells the resolver where the importer lives. A resolver that loads modules from scripts compiles them with
their own origin, so that their imports are relative to them in turn. Without an origin, `getOrigin()` returns `null`.

<a id="binding-globals"></a>

## Binding global variables

There are three places for globals:

- **Per run**: `script.run(runtime, process -> process.bind("name", value))`. The run methods (`run`, `runAndKeepGlobals`,
  `runInScope`), `filterScript` and the `ScriptModule` classes take a callback that receives the script process after it
  has been created and before the script starts. Use it for the data a script works on, such as the current record.
  `bind` accepts Janitor objects and plain strings, numbers and booleans, `bindF` binds a function, and both return the
  process, so calls can be chained: `process.bind("order", order).bind("user", user)`. The callback can also configure
  the process, e.g. its [limits](#limits).
- **An object the script runs for**: `script.runInScope(runtime, setup, ObjectScope.of(context, env.getBuiltinScope()))`. The
  attributes of the object become names in the script, below its own variables and above the built-in scope; they are
  computed when the script reads them, so an expensive attribute costs nothing in scripts that do not use it. A map
  offers its keys. Assigning to one of the names, e.g. `ticket = other;`, shadows it for the rest of the script and does
  not change the object; `ticket.status = 2` changes the object as usual. Parameters, loop variables and imports of the
  same name shadow it, too. `ObjectScope.withTemplateGlobals(env, context, parent)` adds the environment's template
  globals (`env.setTemplateGlobals(object)`) below the object; templates (`"...".expand(values)`) and filter scripts
  look names up the same way, e.g. text macros of the host.
- **Shared by all scripts**: `env.setupBuiltinScope(scope -> scope.bind("name", value))`. Use this only for values that
  never change, such as constants or stateless functions. The built-in scope is shared between all scripts of the
  environment, so mutable values would leak from one run into the next. Scripts cannot change it: assigning to one of
  its names, e.g. `print = 1;`, shadows the name in the script.

Host objects become usable in scripts when they are `JanitorObject`s, typically `JanitorComposed` subclasses with a
dispatch table, or wrapped with `JanitorWrapper`. Give their members HELP texts, too.

<a id="inspecting-lambdas"></a>

## Inspecting lambdas

A host method that receives a function can call it, as a `JCallable`. Script functions and lambdas are also
`JInspectableFunction`s (package `com.eischet.janitor.api.types.functions.tree`), so the host can look at their code
instead, e.g. to run `items.select(item -> item.code == "FOO")` as a database query rather than calling the lambda for
every item:

- `getExpressionTree()` returns the expression the function returns as a tree of `ExpressionNode` records, such as
  `ComparisonNode`, `MemberNode`, `ParameterNode`, `ConstantNode` or `LogicNode`. It is available for lambdas like
  `x -> x * 2` and for functions whose body is a single `return` statement, and empty for all others. Expressions the
  tree does not describe in detail are `OpaqueNode`s.
- `node.usesParameters()` tells whether a part of the tree depends on the parameters. A part that does not, such as a
  captured variable in `item -> item.code == code` or `limit + 1`, can be computed with `evaluate(process, node)`, in
  the scope the function captured.

Calling such a function works as before; the tree is an addition. The ORM's `dao.select(lambda)` and
`dao.count(lambda)` use it, see `LambdaFilter` for the conditions they accept, including fields of referenced
entities like `item.product.shortCode`. Join DAOs offer the same two methods for the records of a join table, whose
lambda gets the join record: `memberships.select(m -> m.role == "lead" and m.team.key == "RED")`.
Instead of a lambda, both methods also take a filter map in the JSON form of a filter expression, e.g.
`items.select({field: "code", operator: "eq", valueString: "FOO"})` or `{logic: "and", filters: [...]}`, or a
`FilterExpression` object; it must be complete and use only fields that the DAO can filter by (see `ScriptFilter`).
Filters may also use pseudo fields, names without a column of their own that a `FilterRewrite` turns into a condition
on real fields. The DAO rewrites them right before it builds the SQL, so search masks, filter maps, lambdas and paths
like `link.ticket.open` all accept them. A property gets one with the meta-data `JanitorOrm.MetaData.FILTER_REWRITE`,
other names are registered with `FilterFields`:

```java
DISPATCH.addBooleanProperty("open", (Ticket self) -> self.status == Status.OPEN)
        .setMetaData(JanitorOrm.MetaData.FILTER_REWRITE, FilterRewrite.flag(FilterExpression.from("status", FilterOperator.EQ, "o")));

FilterFields.of(DISPATCH)
        .add("createdDate@date", FilterRewrite.dateOf("createdDate"))
        .add("section", FilterRewrite.alias("department.section"));
```

`flag` makes a boolean shorthand (`t.open`, `not t.open`, `{field: "open", operator: "eq", valueBoolean: true}`), whose
getter must compute the same condition in memory; `alias` another name for a field or path; `dateOf` compares the date
of a date-time field, which a lambda writes as `t.createdDate.date() == @2026-11-09`.
`FilterExpressionCode` goes the other way and writes a filter expression as such a lambda.

<a id="limits"></a>

## Limiting scripts

A host can abort a script in three ways, so that an endless loop or a slow script does not block it:

| Limit | Default for the environment | Per run, in the setup callback | Error |
| --- | --- | --- | --- |
| number of instructions | `env.setMaxInstructionCount(n)` | `process.setMaxInstructionCount(n)` | `JanitorInstructionLimitExceededException` |
| run time | `env.setMaxRunTime(duration)` | `process.setMaxRunTime(duration)` | `JanitorTimeLimitExceededException` |
| cancellation from outside | | `process.setCancellation(token)`, `process.cancel()` | `JanitorCancelledException` |

- The defaults are set on `JanitorDefaultEnvironment` and apply to every script process of the environment, including
  filter scripts, templates and callbacks. 0 and null mean no limit, which is the default.
- The run time is counted from the start of the script, so the setup callback does not count.
- The cancellation token is an `AtomicBoolean`: when the host sets it to true, from any thread, the script ends. One
  token can cancel several runs. Without a token of its own, every process has one that `process.cancel()` sets.

```java
env.setMaxInstructionCount(100_000);                                  // all scripts
script.run(runtime, process -> process.bind("order", order).setMaxInstructionCount(1_000_000)); // this run

AtomicBoolean cancelled = new AtomicBoolean();                       // e.g. set by a "Cancel" button
script.run(runtime, process -> {
    process.setMaxRunTime(Duration.ofSeconds(5));
    process.setCancellation(cancelled);
});
```

The instruction limit is checked on every instruction, the run time and the token every 1024 instructions, because
reading the clock costs more. A built-in or host method that runs for a long time is not interrupted; it can call
`process.checkAbort()` in between to end early.

The limits of a run also hold for the code that a module runs when the script imports it: its instructions and its run time count
for the importing run. This applies to modules made with the `ScriptModule` classes. The same is true for templates that a
script expands with `"...".expand(values)`. A host that runs a script on behalf of
another one, e.g. in a module resolver of its own, calls `process.inheritLimits(parent)` in the setup callback for the same effect.

A script cannot escape these limits: `catch` does not see the error, and every further instruction, also in a `finally`
block, fails again. All three errors extend `JanitorAbortException`, so a host can catch them together. So does
`JanitorStackOverflowException`, which ends a script that nests its function calls more deeply than the Java stack of its
thread allows, usually in an endless recursion; the `finally` blocks of the script still run after it, unless they
keep running out of stack, too. A function that
the host calls later as a callback runs in a new process, which gets the environment's defaults, not the limits of the
run that created the function.

<a id="value-guard"></a>

## Restricting what a script sees

Some scripts may reach more data than they are allowed to see: a script gets a record it may see, and navigates from
there to other records, which the current user may not see. For such scripts the host sets a `ValueGuard` on the
process. The interpreter then passes every value through the guard that the script obtains from a variable (which
includes loop variables and the parameters of functions and lambdas), a member, a method call, a function call or an
index. The script only gets what the guard returns: the value itself, a replacement, or `Janitor.NULL`. The guard can
also throw, e.g. a `JanitorPermissionException`.

```java
script.run(runtime, process -> {
    process.bind("order", order);
    process.setValueGuard((p, value) -> value.janitorUnpack() instanceof Customer customer && !mayBeSeen(customer) ? Janitor.NULL : value);
});
```

- Without a guard, which is the default, nothing is checked.
- Literals and the results of operators do not pass the guard, because the script made them itself.
- The value can be a wrapper such as a property or a map entry; `janitorUnpack()` returns what is inside.
- The guard is called very often. It should return values it does not care about right away, and remember what it has
  already decided.
- The guard sees lists and maps as one value, not their elements; these pass it one by one when the script takes them
  out. A host method that returns a collection is responsible for what it puts in.
- A new process does not have the guard of the script that caused it. Whoever starts it calls
  `process.inheritMetaData(parent)`, which takes over the guard as well; template expansion does this. A function that
  the host calls later as a callback runs in a new process without a guard, unless the host sets one.

<a id="debugger"></a>

## Debugging scripts

A `DebugSession` pauses scripts at breakpoints, after single steps and at errors. The host sets it on every run it wants to
debug; scripts that run without one are not affected. It has no user interface of its own: the host shows the paused
script and passes on what the user does.

```java
DebugSession session = new DebugSession(paused -> ui.show(paused));   // called on the thread of the script
session.setBreakpoints("order-check", List.of(new Breakpoint(12), new Breakpoint(20, "order.total > 100")));
session.setPauseOnErrors(true);
script.run(runtime, process -> process.setDebugger(session));         // the script was compiled as "order-check"

// later, on any thread:
paused.getStack();                                     // the functions, the current one first, each with its location
paused.getVariables(paused.getStack().getFirst());     // its LOCAL, CLOSURE, MODULE and GLOBAL variables
paused.evaluate("order.total * 2").getResult();
paused.stepOver();                                     // or stepInto, stepOut, resume, terminate
session.pause();                                       // pauses the scripts that are running, wherever they are
session.close();                                       // all paused scripts continue
```

- `script.getStatementLines()` returns the lines on which a breakpoint is possible. One on any other line moves down to the
  next of them. If several statements start on a line, the script pauses before the first one. It pauses at the head of
  a loop once, not on every iteration.
- `setBreakpoints` takes the name of the script or module. `setBreakpointsByOrigin` takes the origin it was compiled with, e.g.
  the path of its file, and tells files of the same name in different directories apart. If a module has both, both apply.
- A condition pauses the script if it is true, and also if it fails; `paused.getError()` then tells why. It is evaluated
  every time the line is reached.
- `evaluate` takes any expression, including function calls, but no statements. It runs with the rights of the script, and
  what it changes stays changed. `evaluation.cancel()` ends one that takes too long.
- The thread of the script waits while it is paused, and keeps its transactions and locks. The time does not count
  towards its run time limit, and evaluations do not count towards any limit. Cancelling the script still works.
- Whoever uses the session can see and change everything the script can. A value guard applies to the debugger as well.
- `session.pause()` pauses every running script of the session before its next statement, e.g. to see what an endless loop
  is doing. A script that waits for native code pauses when that returns. A loop with an empty body has no statement to
  pause at; cancel the script instead.
- The top-level code of an imported module is debugged, too: `stepInto` on the import enters it, and stepping past its end
  returns to the importing script. It runs in a process of its own, so the call stack does not show the importing script.
- Another process started on behalf of a script is only debugged if the host calls `process.inheritMetaData(parent)`, as for
  the value guard, or just `process.inheritDebugger(parent)`. Template expansion does this. `stepInto` follows the script there
  if it runs on the same thread. Module suppliers of the host that run scripts call `inheritDebugger` as well.

## Credentials

Modules that log in somewhere accept credentials by name, so that passwords and tokens stay out of script code, output
and logs: `client.credential("API")` and `client.clientCertificate("CERT")` in `httpclient`, the option `credential` of `mcp.connect`,
`hue.connect` and `enet.connect`,
`msgraph.connectWithCredential` and `loginWithCredential` of a `docusign` client. The host resolves the names with a
`JanitorCredentialProvider`:

```java
env.setCredentialProvider((process, name) -> mayUseCredentials(process) ? store.find(name) : null);
```

- The provider returns an object of one of the kinds in `com.eischet.janitor.api.credentials`: `UsernamePasswordCredential`,
  `TokenCredential`, `ClientSecretCredential`, `PrivateKeyCredential` or `CertificateCredential`. Each module names the kinds it accepts and
  rejects the others with an error that names the credentials.
- It returns null for unknown names, and throws, e.g. a `JanitorArgumentException`, if the script must not use them.
- These are Java objects; scripts never get them, only the module that asked.
- Without a provider, which is the default, every attempt to use credentials is an error.
- A module of the host uses `JanitorCredentials.require(process, name, use, kind)` to do the same.

<a id="json-options"></a>

## JSON written by scripts

JSON that a script creates, e.g. with `toJson()` on lists and maps, as an HTTP request body or as MCP tool arguments,
follows the process's `JsonWriteOptions`. Like the limits, the default comes from the environment
(`env.setJsonWriteOptions(options)`, by default `JsonWriteOptions.COMPACT`), and a host can override it per run with
`process.setJsonWriteOptions(options)`. Native code writes JSON for the script with `process.writeJson(writer)`.

Host objects can mark properties like passwords or tokens with `Janitor.MetaData.CONFIDENTIAL`. They are written like
any other property, unless the options say `withOmitConfidential(true)`:

```java
env.setJsonWriteOptions(JsonWriteOptions.COMPACT.withOmitConfidential(true));   // scripts never export them
String backup = Janitor.writeJson(out -> Login.DISPATCH.writeToJson(out, login)); // host code: COMPACT, writes them
```

Scripts can still read a confidential property directly, so this keeps such values out of exports by accident; it is
not a sandbox boundary. Scripts cannot choose the options themselves.

<a id="extension-points"></a>

## Extension points for host documentation

This reference describes Janitor as every host gets it. A host describes **what it adds** in documents of its own, and
refers to the following sections. Their anchors are stable, so host documents can link to them, e.g.
`hosting.md#host-provided-modules`. The reference itself never names a particular host.

<a id="host-provided"></a>

### Provided by the host

A host document should cover these points, in this order, each under a heading of its own. Leave out what does not apply.

<a id="host-provided-context"></a>

#### Script contexts

Where scripts are used in the host (rules, filters, buttons, scheduled jobs, ...), and for each context:

- what the result of the script means (see [the result of a script](index.md#script-result)), e.g. "a filter keeps a
  record if the result is truthy";
- which globals are bound;
- which modules are registered;
- whether there is an instruction or time limit, and whether scripts can be cancelled;
- where `print` output goes, and how it separates several arguments.

<a id="host-provided-globals"></a>

#### Globals

Every global variable and function that the host binds, with its type and meaning. Built-in globals (`print`,
`assert`, `help`, `dir`) need not be repeated; describe only what the host changes, e.g. where `print` writes and how it
separates several arguments.

<a id="host-provided-modules"></a>

#### Modules

Which [standard modules](modules.md#standard-modules) the host registers, in which contexts, and the host's own modules:
the name and import form (`import name;` or `import "NAME" as alias;`), and for each function its parameters, result,
errors and an example.

<a id="host-provided-types"></a>

#### Types

The host's object types (business objects, records, ...) with their methods and properties, as in
[builtins.md](builtins.md). If the host gives its members HELP texts, it can generate these tables, like Janitor does.

<a id="host-provided-conventions"></a>

#### Conventions and examples

Naming conventions, typical scripts, and pitfalls that are specific to the host.

<a id="host-document-template"></a>

### A template for host documents

```markdown
# Scripting in Example App

Scripts in Example App are written in Janitor. This document describes only what Example App adds; for the language
itself, see the Janitor language reference (janitor-docs, version 0.9.70), especially pitfalls.md.

## Script contexts
<!-- extends: hosting.md#host-provided-context -->

## Globals
<!-- extends: hosting.md#host-provided-globals -->

## Modules
<!-- extends: hosting.md#host-provided-modules -->

## Types
<!-- extends: hosting.md#host-provided-types -->

## Conventions and examples
<!-- extends: hosting.md#host-provided-conventions -->
```

When a host passes documentation to an AI model, it should give the model this reference first, then its own document,
and say which context a script is for.

<a id="shipping-the-reference"></a>

## Shipping the reference

The Markdown files of this reference are published in the artifact `com.eischet.janitor:janitor-docs`, with the same
version as Janitor, under `META-INF/janitor/docs/` on the class path. The artifact has no dependencies.

```xml
<dependency>
    <groupId>com.eischet.janitor</groupId>
    <artifactId>janitor-docs</artifactId>
    <version>${janitor.version}</version>
</dependency>
```

`com.eischet.janitor.docs.JanitorDocs` reads them:

| Method | Returns |
| --- | --- |
| `JanitorDocs.version()` | the Janitor version that the reference describes |
| `JanitorDocs.files()` | the file names, in reading order |
| `JanitorDocs.read(name)` | the content of one file, as an `Optional<String>` |
| `JanitorDocs.readAll()` | all files in one text, e.g. for the context of an AI model |

Without the class, read `META-INF/janitor/docs/janitor-docs.properties`: `version` is the version, and `files` lists
the files in reading order, separated by commas. Links between the files are relative (`modules.md#import`), so they
keep working when a host serves the files from one directory.
