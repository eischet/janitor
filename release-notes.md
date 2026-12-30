# 0.9.84 (in progress)

- tooling: ACE editor modes for templates (`tooling/ace/mode-janitor_template.js`): Janitor code in `<% %>`, `<%= %>` and `${}`
  within plain text, HTML or SQL.
- Build: the JetBrains annotations have the scope `provided` in all modules and are no longer passed on to projects that use
  Janitor. Projects that use `@NotNull` or `@Nullable` themselves need their own dependency on `org.jetbrains:annotations`.

# 0.9.83, 2026-12-29 (internal release only)

- brrr: `brrr.sendWithCredential(credential, message)` takes the webhook URL from the host's credentials (a token that
  holds the whole URL), so scripts never see the secret in it; errors do not show the URL.
- New module `hue`: controls the lights, rooms and scenes of a Philips Hue bridge on the local network. The Java client
  `HueClient` also works without scripts.
- New module `enet`: controls lights, blinds and scenes through an eNet SMART HOME server (Gira, Jung) on the local
  network. The Java client `EnetClient` also works without scripts.
- toolbox: `JsonValues` reads and writes JSON as plain Java maps and lists, whole numbers as `Long`; `DeviceTrustManager` checks the certificates of
  devices on the local network, by fingerprint or by the manufacturer's root certificates.
- API: hosts can debug scripts. A `DebugSession`, set with `process.setDebugger(session)`, pauses scripts at breakpoints
  (with or without a condition), after single steps and at errors; the host sees the call stack and the variables, and
  evaluates expressions in the paused script. `session.pause()` pauses the scripts that are running. The code that a module
  runs when it is imported is debugged as well. `session.setBreakpointsByOrigin(path, ...)` sets the breakpoints of a
  file, where names are not unique. Hosts that run modules themselves call `process.inheritDebugger(parent)`.
  Scripts without a debugger run as before.
- Fixed: inside a block (`if`, loop, `try`) of a function, a variable from outside the function hid the parameter, loop or
  catch variable of the same name, for reading and for assignments: `x = 1; function g(x) { if (true) { return x; } }`
  returned 1 for `g(2)`.
- Fixed: a function or lambda reads the variables around its definition, no matter where it is called from. Variables of
  the same name from the script's top level or from calling functions came first in many cases, or a variable was not
  found at all.
- Fixed: assignments in a function or lambda to a variable around its definition were lost if it was defined inside a block
  (`if`, loop, `try`) or in another lambda.
- Changed: an assignment in a function no longer changes a variable of the code that calls it, unless the function is defined
  there; it creates a variable of its own. Before, `t = 1` in a function overwrote a local variable `t` of its caller, also
  of itself in a recursion. `t++` on a variable of the caller is an error now.
- Changed: a function no longer reads variables of the code that calls it; such a name is an error now, like any other unknown
  name. Functions of modules no longer read the global variables of the script that uses the module, either, including those
  that the host binds for that script; pass them as arguments. Hosts provide names for all modules in the built-in scope.
- Fixed: the error for `++x` and `--x` on an unknown variable names the variable.
- Fixed: `parseJson` changed whole numbers beyond 2^53, e.g. long IDs: `9007199254740993` became `9007199254740992`. Whole
  numbers in the range of `int` are exact now, larger ones become floats instead of the largest `int`.
  `Janitor.numeric(double)` does the same for doubles that are out of range.
- Fixed: a loop over a list notices every change that adds, removes or reorders elements, and fails. Before, removing the
  second to last element silently skipped the last one. `remove(x)` without a match is not a change.
- Fixed: lists inside of lists, maps and sets are equal if their contents are equal: `[[1]] == [[1]]` was false, `count`,
  `toSet` and map keys treated equal lists as different. In Java, `JList` has `equals` and `hashCode` now.
- Fixed: `list.sort()` orders values like the operator `<`. It can sort dates and datetimes now; booleans, which it left in a
  wrong order, are an error.
- Fixed: an endless recursion ends the script with a `JanitorStackOverflowException`, which scripts cannot catch, instead of a
  Java `StackOverflowError` for the host. If it was the first error of all scripts, it could also break the error messages
  of all other scripts until the JVM was restarted.
- Changed: lists and maps cannot be put into themselves (`l.add(l)`, `m.x = m`); that is an error now. If they contain
  themselves in a roundabout way, comparing them, converting them to text or JSON and using them as a key is an error that
  scripts can catch.
- orm-rest: `RestOrm.computed(property, type)` offers a property without a database column in a REST API.
- Changed: a date equals the datetime at its midnight: `@2024-03-05 == @2024-03-05-00:00` is true now, as `<=` and `>=` said.
- Changed: `0.0 == -0.0` is true now, and neither is less than the other. NaN still equals itself and is greater than all numbers.
- Fixed: `list.count(x)` counts what `==` considers equal, like `contains` and `remove`: `[1, 2].count(1.0)` was 0.
- Changed: in lists, maps and sets, and for the keys of maps, values are equal if `==` says so: `[1] == [1.0]` is true, `m[1]` and
  `m[1.0]` are the same entry, which keeps its first key, and `toSet` keeps the first of several equal values. In Java, this is
  what `equals` and `hashCode` of `JInt`, `JFloat`, `JDate` and `JDateTime` do now.
- Changed: ints and floats are compared exactly, also beyond 2^53. `9007199254740993 == 9007199254740992.0` was true, because the int
  was rounded to a float first.
- Fixed: `help(module)` shows the documentation of modules that are registered with `ScriptModuleLazy`.
- Fixed: the limits of a run (instructions, run time, cancellation) also hold for the code that a module runs when it is imported.
  Before, only the environment's defaults did, so an endless loop in a module could not be stopped. For hosts that run
  scripts on behalf of another one: `process.inheritLimits(parent)`.
- Fixed: what a debugger evaluates while a module is being imported does not count towards the limits of the importing run.
- Fixed: the limits of a run (instructions, run time, cancellation) also hold for the code in templates that the script expands
  with `"...".expand(values)`. Before, only the environment's defaults did.
- Fixed: `expand` leaves backslashes in the text of a template alone: `"C:\\temp".expand({})` turned `\t` into a tab, and `\s` was
  an error. This also applies to hosts that use `TemplateParser.plainRenderer`. Templates that doubled their backslashes to
  work around this, or that come from a file or database and use `\n` for a line break, have to be changed. Escape sequences
  in the code of a template (`<%= ... %>`) work as before.
- Fixed: `toJson()` writes sets inside of lists and maps as arrays; it failed.
- Fixed: `l.addAll(l)` doubles the list; it added one element and failed.
- Changed: a loop over a map or set notices every change that adds or removes entries, and fails, like a loop over a list. Before,
  changes in the last round went unnoticed. Storing another value under a key that exists is not a change.
- Changed: sets cannot be put into themselves (`s.add(s)`), like lists and maps; using a set that contains itself in a roundabout
  way is an error that scripts can catch. Before, the script ended with a stack overflow.
- Changed: `apply(map)` reports the kind of error that assigning the property would give, e.g. a `JanitorAssignmentException` if a
  setter fails, instead of a `JanitorNameException` for everything. That is still the error for names that cannot be assigned
  to. For Java code: `JMap.applyTo` and
  `JCallArgs.applyOptionalMap` declare `JanitorRuntimeException` now.
- Changed: `++` and `--` also count floats: `x = 1.5; x++` was an error, `x += 1` was not.
- Changed: `++` and `--` also count list elements, map entries and properties: `l[0]++` and `m.a++` were errors, `l[0] += 1` was not.
- Changed: `"0".removeLeadingZeros()` and `"000".removeLeadingZeros()` are `"0"`; they were empty.
- Changed: dividing a duration by zero is an error, like `1 / 0`; `@1d / 0` was a duration of 292 billion years.
- Fixed: scripts that read `NUMERIC` and `DECIMAL` columns with `SqlTypeJanitorMapper` get whole numbers beyond 2^53 exactly, as
  they do from `BIGINT` columns: `9007199254740993` became `9007199254740992`.
- Fixed: `JDuration.toMinutes()`, `toHours()` and `toDays()` (Java API) convert the whole duration: 90 seconds are 1 minute, not 0.
- Fixed: `datetime.formatAtTimezone(zone)` without a pattern uses the host's default format instead of failing.
- Fixed: source code that is nested too deeply, e.g. in 5000 parentheses, is a `JanitorCompilerException` instead of a
  `StackOverflowError`.
- Reference: the embedding example in `hosting.md` calls `Janitor.setUserProvider`, without which most scripts fail.
- Fixed: an endless recursion that goes on in its `finally` blocks, as in `function f() { try { f(); } finally { f(); } }`,
  ends with a `JanitorStackOverflowException`; it practically never ended without a limit.
- Fixed: a script that ran out of stack right when it was the first to use a class of the interpreter broke that class for all
  scripts until the JVM was restarted; comparisons, for example, failed everywhere. These classes are now loaded before the
  first script, which takes about 50 ms once.
- Changed: months and years stay months and years when durations are added, subtracted, multiplied or divided: `@1mo * 2` is `@2mo`, and
  `@2024-01-31 + @1mo * 2` is `@2024-03-31`; it was 20:58:12 on that day, because a month became its average length in seconds.
  Durations are still compared by their average length.
- Changed: a date can be subtracted from a datetime and the other way round; the date counts as its midnight. This was an error.
- Changed: `x -> {}` has an empty block and returns `null`; it returned an empty map. For that, write `x -> ({})`.
- Changed: `!~` is always the negation of `~`, also for `null`: `null !~ "a"` is true; both were false. **Filters with `!~` now also let
  through values that are `null`**; to keep them out, add `x != null and`. Lambdas that become SQL queries still follow the
  rules of SQL, where a column without a value is not found by `!~`, nor by `!=`.
- Changed: `"%.2f".format(1)` is `1.00`; formats for floats (`%f`, `%e`, `%g`, `%a`) also accept whole numbers. This was an error.
- Changed: for scripts, `parseJson` fails if there is text after the JSON value: `[].parseJson("[1] trash")` was `[1]`. White space and comments
  are allowed there. The Java methods `Janitor.parseJsonToMap` and `parseJsonToList` still ignore such text.
- Changed: `toInt()` ignores whitespace around the number, as `toFloat()` does: `" 42".toInt()` is 42. This was an error.
- Changed: `datetime.formatAtTimezone(zone, pattern)` converts from the host's time zone to the given one, as the name says. It only attached
  the zone to the same clock time, so the result was wrong for every zone but the host's.
- API: an environment has a locale for the numbers and dates that scripts format or parse with a pattern, e.g. for the decimal separator of
  `"%.2f".format(x)` and the names of months: `JanitorDefaultEnvironment.setLocale(locale)`. By default, it is still that of the
  Java VM.
- Changed: error messages name types as scripts do, and nothing of the Java code behind them: `cannot compare: left=1 [int], right=a [string]`
  instead of `[JInt]` and `[JString]`, `cannot apply ++ to this expression` instead of `PrefixIncrement to StringLiteral@Module`, and
  `a map cannot contain itself` without the Java class of the exception. The kinds of errors are the same. Hosts that look for the old
  texts have to be changed.
- Fixed: `JanitorFormattingLocale` uses the names of months of the given locale; they were in the language of the Java VM in dates with a time.
- Integers have methods for their 64 bits: `bitAnd`, `bitOr`, `bitXor`, `bitNot`, `shiftLeft`, `shiftRight` and `shiftRightUnsigned`.
  Shifting by less than 0 or more than 63 positions is an error.
- `dir()` without a value lists the names of the variables in the current scope, like in Python. This was an error.
- `help()` without a value returns the HELP texts of the built-in functions, including those of the host. This was an error.
- Fixed: `sha256()` of binary values left out leading zeros, so about one in 16 checksums was shorter than 64 digits and
  did not match the checksums of other programs. Checksums stored by scripts before may have to be padded with zeros.
- New: scripts have a time zone. `env.setZoneId(zone)` sets the default of an environment, `process.setZoneId(zone)` that of
  a single run; scripts cannot change it. Without a setting it is the zone of `DateTimeUtils`, as before.
- Changed: `@now` and `@today` are the time and date of the script's time zone. Before, they were those of the Java VM's
  default zone, even if the host had set another one with `DateTimeUtils.setTimeZoneSource`, so `@now.epoch` was off by the
  difference.
- Changed: filters that become SQL (`dao.select(lambda)`, filter expressions, REST filters) find rows without a value with
  "not equal" (`!=`, `not in`, `neq`) and "does not contain" (`!~ "*x*"`, `doesnotcontain`), like the same filter over a list
  in a script. Before, they followed the rules of SQL and skipped these rows. This includes negations like `not (x == 1)`.

# 0.9.82, 2026-12-02 (internal release only)

- orm: allow case sensitive searches
- some dependency updates via depandabot

# 0.9.81, 2026-12-01 (internal release only)

- Fixed: `try`/`catch` caught no Java errors of host methods (e.g. a `NullPointerException` of a method on a host object);
  they ended the script instead. Broken since 0.9.64, when `finally` was made to run on `return`, `break` and `continue`.
- orm: `dao.partialUpdate(conn, entity, fields)` writes only the named fields of an entity, plus the modification date;
  a version column is counted up without being checked, so that a full update from an older copy fails instead of
  undoing the change. Change listeners get the new type `PARTIAL_UPDATE`, which makes a cache drop the entity.
  `GenericDao.applyPartialUpdateArguments` lets hosts offer `entity.partialUpdate(field = value, ...)` or
  `entity.partialUpdate({field: value})` to scripts.
- `JanitorUnitTestLogging.setup()` replaces the console handler of an earlier call instead of adding another one, so
  test logs print each record once instead of once per test class run before.
- clean up a bit of a mess that claude code left behind in 0.9.80

# 0.9.79, 2026-11-30 (internal release only)

- The text of a read-only view of a map (`JMap.readonlyView()`) ends with one `[ro]`; it had two.
- `pdf.BaseFont(source, encoding, embedded)` also takes the content of a TrueType/OpenType file as binary data, as
  `pdf.Image` does, so scripts can embed fonts that are not on disk.
- E-invoices without files: `pdf.concat` takes binary data as well as file paths as sources, and the new
  `pdf.concatBinary(sources, pdfALevel)` returns the result as binary data; `mustang.Exporter().load(source)` takes binary
  data, and `exporter.toBinary()` returns the e-invoice instead of writing it with `export(path)`; `files.parseXml(text)`
  reads XML from a text as `files.readXml(path)` does from a file.
- orm: `dao.select(sql, parameters...)` takes an SQL query of the script's own, as `queryForEach` does: the query returns
  entity IDs, the parameters fill its placeholders, and the result is the list of the entities in the order of the query,
  e.g. `articles.select("select article_id from demo_article where stock > ?", 10)`. It asks `checkScriptSql`. A string
  passed to `select` was refused before ("expecting a lambda"); it is now run as a query.
- The text of a map or set (`print(map)`, `"" + set`) is built from the texts its keys, values and elements have for
  scripts (`janitorToString()`), as for lists; it used their Java `toString()` before. The same holds for
  `VariableScope.janitorToString()`.
- Concatenating a list with a string (`"items: " + list`) gives the same text for the list as `print(list)`; it used
  the elements' Java `toString()` before.
- The text of a list (`print(list)`) is built from the texts its elements have for scripts
  (`janitorToString()`); it used the elements' Java `toString()` before. `JList` overrides `janitorToString()` for that.
- `null` inside a list, set or map is shown as `null`: `print([null])` prints `[null]` instead of `[{null}]`. For host
  code, `JNull.NULL.toString()` returns `"null"`, as `janitorToString()` does.
- `for` loops can have an else block: `for (x in list) { ... } else { ... }` and `for (i from a to b) { ... } else { ... }`.
  The else block runs if, and only if, the loop body did not run a single time; an iteration ended by `break` or
  `continue` counts as an iteration. `while` and `do`-`while` have no else.
- New module `excel` (artifact `com.eischet.janitor.modules:excel`, `ExcelModule.REGISTRATION`): scripts read Excel and CSV
  files row by row with `excel.read(filename)`, `excel.fromBinary(data)` and `excel.fromString(csvText)`, and create Excel
  workbooks with `excel.create()` or open existing ones with `excel.open(source)`, fill sheets row by row
  (`sheet.append(values)`, `sheet.header(values)`) or cell by cell (`sheet.set(row, column, value)`,
  `sheet.formula(row, column, formula)`), and get the file with `wb.toBinary()` or `wb.save(path)`. Cell types follow
  the Janitor values; dates get Excel's date format. `create(streaming = true)` is for sheets with very many rows. Not
  part of `janitor-modules-common`; hosts register it explicitly. The standalone REPL has it. New dependencies: Apache POI
  `poi` and `poi-ooxml` 6.0.0 and Apache Commons CSV 1.14.1 (all Apache License 2.0). POI logs through `log4j-api`; without a Log4j provider on the class
  path, Log4j prints one line about that when the module is first used.
- New module `word` (artifact `com.eischet.janitor.modules:word`, `WordModule.REGISTRATION`): scripts fill in Word
  templates (`word.open(source)`, `doc.replace(placeholder, value)`, `doc.replaceAll(map)`, and `doc.repeatRow(marker,
  items)` for table rows), build simple documents (`word.create()`, `doc.heading`, `doc.paragraph`, `doc.table`,
  `doc.image`, `doc.pageBreak`), read their text (`doc.text`, `doc.paragraphs`, `doc.tables`) and write them with
  `doc.toBinary()` or `doc.save(path)`. Placeholders are found even where Word has split them into several runs. Not part
  of `janitor-modules-common`; hosts register it explicitly. The standalone REPL has it. Uses the same Apache POI as `excel`.
- Numeric properties of dispatch tables take numbers the same way, nullable or not. Double properties accept integers
  (`obj.minutes = 5` failed before). Integer, long and seconds properties accept a whole number written as a float (`5.0`)
  and refuse a float with a fraction; nullable integer and long properties cut the fraction off before (`5.7` became 5).
  Integer properties refuse a number that does not fit into an int instead of wrapping around. BigDecimal properties keep
  the value as written (`5.7` became 5.70000000000000017763… before). `Janitor.requireSeconds` accepts `5.0` as well.
  New helpers: `Conversions.toJavaInt` and `Conversions.toJavaLong`.
- Numeric arguments of native methods follow the same rules as numeric properties. `JCallArgs.getInt`,
  `getRequiredIntValue`, `getSeconds` and `SignatureArguments.integer` accept a whole number written as a float (`5.0`);
  `JCallArgs.getFloat` accepts an integer (`f(5)` failed before). `JCallArgs.getRequiredLongValue` and
  `SignatureArguments.seconds` refuse a float with a fraction instead of cutting it off. The error message of
  `getRequiredIntValue` and `getRequiredLongValue` now asks for a whole number. New helper:
  `Conversions.toWholeNumberOrNull`.
- BigDecimal properties of dispatch tables read and write JSON numbers exactly instead of through a double: `5.7` is read
  as 5.7, and a value is written with all of its digits. The written form changes with that: a whole value is written as
  `5` instead of `5.0`, and large values no longer come in exponent notation with rounded digits.
- Fixed: scripts read only the whole part of a BigDecimal property (19.99 was read as 19). They now read it as a float,
  so a whole value prints as `3.0` instead of `3`. This concerns the amounts, quantities and percentages of the module
  `mustang`, whose reference now lists them as float.
- Fixed: reading JSON with `null` for a date or date-time property of a dispatch table failed with a parser error, so an
  object with an empty date could not read the JSON it had written itself.
- Fixed: every request of the `docusign` module failed with an `AbstractMethodError`, because the DocuSign client brought
  `jersey-hk2` 3.1.11 next to the module's Jersey 4.0.3. The module now depends on `jersey-hk2` 4.0.3 (with HK2 4.0.3).

# 0.9.78, 2026-11-24 (internal release only)

- dbxs: `SimpleDataManager` can be read-only (new constructor argument `readOnly`, `DataManager.isReadOnly()`). Updates
  and inserts then fail with a `DatabaseError` before they reach the database, independent of whether the JDBC driver
  honours `Connection.setReadOnly`. Raw JDBC through `getJdbcConnection()` is not covered. Existing constructors are
  unchanged (not read-only).
- Named arguments are bound by name, as in Python. `f(b = 1, a = 2)` binds `a` to 2; before, arguments were bound in
  the order they were written, so `range(to = 10, from = 1)` gave `from` the value 10. A named argument can fill any
  parameter, not only one with a default value. `*rest` gets only the positional arguments that are left (before, also
  the values of named ones), and `**options` only the names that match no parameter (before, all of them). New errors:
  a name that matches no parameter, a parameter given by position and by name, a missing parameter (naming it), and the
  same name twice in one call, which does not compile.
- API: `JCallArgs.size()` and `get(i)` count only the positional arguments; named arguments are read with
  `getByName` and `asKwargs`. Before, a named argument also took a position, so `list.join(sep = "/")` worked like
  `list.join("/")`. A named argument that the called function or method has not read when it returns now fails the
  call ("unexpected named argument"). New: `hasNamed()`, `takeNamed()` and `requireNamesUsed()`.
  `JCallArgs.ofSingleArgument` passes its argument by position, as its callers expect.
- `print` takes a separator: `print(a, b, c, sep = "/")` prints `a/b/c`. The values are joined with `sep` into one
  string, which the host's `JanitorRuntime.print` gets as its only argument, so hosts need no change; a host that
  formats some values in its own way (e.g. exceptions) sees them already as text then. Without `sep`, or with
  `sep = null`, the host gets the values as before.
- API: native methods can be described by a `Signature` (`Signature.method("read").param(...).optional(...).returns(...)
  .help(...)`), registered with `DispatchTable.addMethod(signature, method)` or `addVoidMethod`. The signature writes the
  HELP text with the call form (e.g. `read(path, charset = "UTF-8"): ...`), sets the `PARAMETERS` and `RETURNS` metadata,
  and binds the arguments before the method runs, by the same rules as for script functions (now shared in
  `ParameterLayout`). The method reads them by name from `SignatureArguments`. Unknown, missing and surplus arguments
  fail before the method is called. Existing methods are unchanged.
- Module `files`: all methods use signatures. They take their arguments by name, too (`files.read(path, charset =
  "ISO-8859-1")`), a wrong call fails before anything is read or written, and the HELP texts show the default charset in
  the call form. Error messages for wrong arguments are worded like those of script functions and name the parameter.
  Before, `files.write(path, text, charst = "UTF-8")` wrote the file and only then failed on the unknown name.

- Module `commonmark`: GitHub-flavored tables. `parse` now recognizes pipe tables and returns them as nodes of the new
  types `TableBlock`, `TableHead`, `TableBody`, `TableRow` and `TableCell` (with `header`, `alignment` and `width`), which
  scripts can also create. `toHtml`, `toMarkdown` and `toText` render them. Text that forms a pipe table with a delimiter
  row was a paragraph before and is a table now. New dependency: `commonmark-ext-gfm-tables` 0.30.1, same version and
  license as `commonmark`.

# 0.9.77, 2026-11-18 (internal release only)

- Performance: calling script functions and running blocks is faster, about half the time for loops that call functions
  and lambdas (`ScriptLookupsBenchmark`). Binding a variable no longer interns its name again (the compiler already does),
  functions check their arguments without recounting their parameters on every call, leaving a block no longer builds a
  stream, and looking up a name consults the closure scopes of the running functions once instead of on every level of
  the scope chain. Results are unchanged.
- Strings: only the string literals of a script are interned (by the compiler, through `BuiltinTypes.intern`). Strings a
  script computes at run time, e.g. by concatenation, `format` or templates, are no longer interned: that cost a lookup
  in the JVM's string table for every short string, about a third of the time of calls into a module function that
  returns one. Equal strings still compare equal; only their identity differs.
- API: `janitorEnterScope()` and `janitorLeaveScope()` moved from `JanitorObject` to the new interface
  `JanitorScopeAware`. Objects that count references or release resources when their binding ends must implement it;
  scopes no longer call these methods on other objects, and leaving a block that never held such an object costs
  nothing (about 10 % faster loops and function calls). When and how often the methods are called is unchanged.
- API: a host can restrict what a script sees. `JanitorScriptProcess.setValueGuard(ValueGuard)` sets a guard that is
  shown every value the script obtains from a variable, a member, a method call, a function call or an index, and that
  returns what the script gets instead: the value, a replacement or null. `inheritMetaData` takes the guard over as
  well. Without a guard nothing changes; `ScriptLookupsBenchmark` shows no measurable difference (parameter `guard`
  measures a guard that lets everything pass).
- ORM: a DAO collection can refuse scripts that read. `OrmDaoCollection.checkScriptRead(process)` is asked before every
  script method that fetches records (`findById`, `getById`, `findByIds`, `findByKey`, `getByKey`, `findAll`, `getAll`,
  `select`, `count`, and the lookups of join DAOs), like `checkScriptWrite` before those that write. `checkScriptSql`
  asks both by default, since SQL from a script can read and write. Following a reference from an entity the script
  already has is not a script read, and Java code is not checked. By default every script may read, so nothing changes
  for hosts that do not override it.
- Fix: calling a method on a map that has no such key (`{}.foo()`), or whose value is not callable (`{foo: 1}.foo()`),
  no longer hangs the calling thread in an endless loop, which the instruction limit could not stop. It now fails with a
  `NameException` ("member is not callable"), which scripts can catch (`JanitorObject.janitorUnpackUntil`).

# 0.9.76, 2026-11-16 (internal release only)

- Dispatch tables: `addTransientObjectProperty` and `addTransientListProperty` register read-only properties that
  scripts read like any other, but that are never written to JSON and not listed in the JSON schema. They are meant for
  navigation to related records and other derived values, whose serialization repeats data the object already holds, or
  never ends when two objects point at each other.
- JSON schema: it now lists exactly the properties that are written to and read from JSON. Properties without JSON
  support were never serialized, but the schema used to list them anyway.
- REPL: every result the REPL shows is available as `_` in the next input, as in Python. Results that are not shown
  (null, assignments) leave it unchanged, and a `_` the user assigns shadows it. `VariableScope.createGlobalScope` has a
  new overload that takes the parent scope.

# 0.9.75, 2026-11-16 (internal release only)

- logging: a division by zero, or another arithmetic error of a script, is logged without a Java stack trace. The
  `JanitorArithmeticException` no longer carries the Java `ArithmeticException` as its cause; its message keeps the reason
  ("/ by zero"), and the duplicate line "caused by ArithmeticException: / by zero" is gone from the message, also from
  what a script sees when it prints a caught error. The constructor no longer takes the cause.

# 0.9.74, 2026-11-11 (internal release only)

- Doc comments: a comment that starts with `/**` documents the name defined by the statement after it, i.e. a variable
  of any kind, a function, a member (`config.timeout = 30`), a key of a map literal, or a parameter
  (`function find(/** the customer number */ id)`). `help(name)` and `help(a.b)` return it, with the call form of a
  function in front (`find(id, timeout = 30): ...`), also without a doc comment. Documentation belongs to the name, not to
  the value: it lives in the scope next to the variable (`Scope.getNameDoc`, `NameDoc`), modules made from scripts expose
  it for their exported names, copies do not carry it along, and reassigning without a doc comment keeps it. Editor
  completions show the doc comments of the script's own names. Other comments are no documentation.
- Module documentation: a comment that starts with `/*!` documents the script itself (`RunnableScript.getDocumentation()`).
  For modules made from scripts, `import` stores it as the documentation of the bound name, so `help(module)` returns it,
  also under an alias. `JanitorModule.getDocumentation()` lets other modules provide documentation, too; by default it is
  the HELP text of the module's dispatch table, which the standard modules now set (`help(collections)`).
- Completions use the documentation: the script's own functions and lambdas show their call form
  (`find(id, timeout = 30)`), after a dot the documented map keys and members come first (`config.` offers `timeout`
  with its doc comment), and the members of imported script modules (`ScopeDescription`) carry their doc comments and
  signatures. Multi-line parameter documentation is indented in `help()`.

- orm: `dao.select(condition)` and `dao.count(condition)` take a filter map as well as a lambda, on entity and join DAOs,
  in the JSON form of a filter expression as used by the REST API, e.g.
  `articles.select({field: "shortCode", operator: "eq", valueString: "GAD"})` or `{logic: "and", filters: [...]}`, and a
  `FilterExpression` object, too. Maps and expressions must be complete and may only use fields, or paths through
  references, that the DAO can filter by; anything else is an argument error. `ScriptFilter` does the conversion.
- orm: a lambda filter accepts `"text" in item.f` and `"text" not in item.f`, the script form of `item.f.contains("text")`,
  which was rejected with "the property must be on the left side of 'IN'". `item.f in [a, b]` stays a test against a list.
- orm: a lambda filter accepts `[a, b].contains(item.f)` and `not list.contains(item.f)`, also through references, the
  method form of `item.f in [a, b]`; it was rejected with "expected a method call on a property of the parameter".
- orm: pseudo fields. A `FilterRewrite` turns a condition on a name without a column into a condition on real fields;
  `GenericDao` and `JoinDao` apply it right before they build the SQL, so search masks, filter maps, lambdas and paths
  through references (`link.ticket.open`) all accept them. Properties get one with the meta-data key
  `JanitorOrm.MetaData.FILTER_REWRITE`, other names are registered with `FilterFields.of(dispatch).add(name, rewrite)`.
  Ready-made rewrites: `FilterRewrite.flag(filter)` for boolean shorthands like `t.open` for `status eq "o"` (also
  `not t.open`, `t.open == false`, `{field: "open", operator: "eq", valueBoolean: true}`), `alias(path)` for another name
  of a field or path, and `dateOf(field)` for the date of a date-time field ("createdDate@date"), which lambdas write as
  `t.createdDate.date() == @2026-11-09`. `isFilterField` knows the pseudo fields; `select` and `count` report a pseudo
  field used the wrong way as an argument error before the query runs. `FilterExpression` gains `negated()` (De Morgan for
  groups; "startswith" and "endswith" have no negation), `testsForTrue()` and `withField(path)`.

# 0.9.73, 2026-11-06 (internal release only)

- orm: join DAOs can filter, too. `JoinDao.findByFilter` and `countByFilter` take a `FilterExpression` on the fields of the
  join records, including paths through their references like `ticket.status`, which become sub-queries on the referenced
  entity's table as in `GenericDao`; the records come ordered by the primary key. Scripts get `dao.select(lambda)` and
  `dao.count(lambda)` on join DAOs, with the conditions of `LambdaFilter` and the query timeout from the run time limit,
  e.g. `memberships.select(m -> m.role == "lead" and m.team.key == "RED")`. `JoinDao.isFilterField` and
  `filterFromLambda` work like their counterparts in `GenericDao`. The SQL for one column, references to nothing and
  paths is now shared by both kinds of DAO (`FilterSql`); entity DAOs behave as before.
- logging: a `JanitorLogger` no longer writes a Java stack trace for errors that lie in a script. The new interface
  `SelfExplanatory` (package `com.eischet.janitor.logging`) marks exceptions whose message says it all; `JanitorException`
  implements it, `JanitorInternalException` opts out. If all exceptions of a chain are self-explanatory and none has
  suppressed exceptions, the logger appends their messages to the log message, each only once, and passes no exception on
  to SLF4J. Anything else in the chain, e.g. a Java exception below a `JanitorNativeException`, keeps the stack trace. A
  host can implement the interface on its own exceptions, e.g. on one that wraps a script error. The fluent API
  (`atError()` etc.) is not affected. `SelfExplanatory.coversChain` and `describe` make the same decision and text available
  to hosts that report errors in other ways than through a logger.

# 0.9.72, 2026-11-04 (internal release only)

- tooling: `JanitorCompletions` (package `com.eischet.janitor.tooling`) suggests what may be written at a position, for
  editors: keywords, the environment's global functions and the script's own names, and after a dot the members of the
  built-in types with their call form and HELP text (only those of the type, after a literal like `"abc".` or `@today.`).
  `DispatcherMembers` lists the members of a dispatcher with their HELP texts; the reference generator uses it, too.
- tooling: `RunnableScript.getDiagnostics()` lists the syntax and compiler errors of a script compiled with `checkCompile`
  as `ScriptDiagnostic`s with line, column and end, e.g. for marking them in an editor. Compiler errors now know where they
  are (`CompilerError.getLocation()`), also those that had no position in their message before, like invalid literals.
- Date and datetime literals accept one-digit months and days, e.g. `@2026-1-5` for `@2026-01-05`; the grammar always let them
  through, but the compiler rejected them as "no such date". The hour still needs two digits.
- Syntax error messages are written for people who do not know the grammar: "unexpected 'bar' after '2'; is an operator,
  a comma or a line break missing before it?" instead of "no viable alternative at input 'foo(1, 2 bar'", expected tokens
  as "a name" or "a number" (and left out if there are more than six), "string not closed", "invalid escape sequence
  '\x' in a string", "unknown character '#'". Brackets that are not closed or closed by the wrong one are named with
  their position (`'(' is not closed`), even if the parser only stumbles lines later. Only the first problem of each line
  is reported, as the others are mostly consequences of it. The parser's own texts no longer appear, e.g. "rule
  stmtTerminator failed predicate: ...".
- lambdas: script functions and lambdas now also implement `JInspectableFunction`, so a host method that receives one
  can look at its code as a tree (`getExpressionTree()`, package `com.eischet.janitor.api.types.functions.tree`) instead
  of only calling it, and compute the parts that do not depend on the parameters, like captured variables
  (`evaluate(process, node)`). This works for lambdas and for functions that consist of a single `return`. Calling them
  works as before. See "Inspecting lambdas" in `docs/reference/hosting.md`.
- orm: new script methods `dao.select(item -> condition)` and `dao.count(item -> condition)`, which turn the lambda into
  a `FilterExpression` and run it as a query, e.g. `articles.select(a -> a.shortCode == "GAD" and a.stock > min)`. They
  accept comparisons of the entity's fields with values (`==`, `!=`, `<`, `<=`, `>`, `>=`, `~=`, `in`, `not in`, `~`
  with simple globs), `startsWith`, `endsWith`, `contains`, `containsIgnoreCase`, `and`, `or` and `not`; anything else,
  including fields of related entities, is an error instead of a full scan. For Java: `GenericDao.filterFromLambda(...)`
  and `LambdaFilter`.
- orm: filter expressions can use paths through references, e.g. the field `product.shortCode` or `product.vendor.name`.
  `GenericDao` turns them into sub-queries on the referenced entity's table (`product_id in (select product_id from ...
  where ...)`), built by that entity's DAO. Entities without a referenced entity never match such a condition, not even
  "is null". New `GenericDao.isFilterField(path)`. The REST API (janitor-orm-rest) refuses paths in client filters for now.
- orm: `dao.select`/`dao.count` also accept paths (`i -> i.product.shortCode == "BAZ"`), references compared with an
  entity or an ID (`i.product == p`, `i.product == 42`), `startsWithIgnoreCase`/`endsWithIgnoreCase`, and
  `f == null or f == ""` / `f != null and f != ""` as "is (not) empty".
- orm: new `FilterExpressionCode.toLambda(expression, "item")` writes a filter expression as Janitor code, which
  `LambdaFilter` reads back into an equivalent expression (`FilterExpressionCode.normalize` shows which). So filters can
  go from code to a filter UI and back.
- strings: new methods `startsWithIgnoreCase(text)` and `endsWithIgnoreCase(text)`.
- lambdas: a negated value like `-5` or `-limit` in a lambda can now be evaluated by the host (`OpaqueNode` that does
  not use the parameters).

# 0.9.71, 2026-10-29 (internal release only)

- orm: `JoinedList.lazyLoad()` and `load(connection)` are now safe to call from several threads at once. Before, threads that
  loaded the join records of the same parent entity at the same time (e.g. one held in a DAO cache) each appended them, so the
  list contained every record several times, until the entity left the cache.
- orm: the script method `add` on a `JoinedList` now adds the saved join record to an already loaded list. Before, it marked the
  list as not loaded, and the next load appended all records from the database to those already there, so every earlier entry
  was in the list twice.
- orm: `AssociatedList.lazyLoad()` is now safe to call from several threads at once, like `JoinedList`; before, concurrent loads
  could list the entities several times or fail. With a sorter, it no longer sorts the DAO's unmodifiable result in place, which
  threw an `UnsupportedOperationException`.
- orm: a reference (`ForeignKeyInteger`, `ForeignKeyString`) to an entity whose DAO keeps a cache no longer holds on to the
  entity it loaded first, but asks the DAO each time (a cache hit, no transaction). Before, an entity in a cache that referred to
  another one kept showing it as it was when first resolved, even after it was saved, until the referring entity left the cache.
  `preResolve(conn)` then only fills the cache. New `Dao.cachesEntities()`; references to entities of a DAO without a cache keep
  what they loaded, as before.
- orm: `LazyLoadedString` is now safe to read from several threads at once: the column is fetched once, and no thread sees it as
  loaded before its value (which could return `null` for an entity in a cache).
- i18n: `TranslationService` looks texts up for an explicit locale, without thread-local state: `setBundleBaseName(...)`, then
  `translate(locale, key, default)` and `translateOrNull(locale, key)`; bundles are loaded once per locale. Fixes: overrides per
  language now use the language code ("de.foo"; they used the country code, so "de.foo" never matched), and `translate(key, default)`
  returns the default instead of throwing a `NullPointerException` when no bundle is configured. `UTF8ResourceBundle` no longer
  falls back to the JVM's default locale, only to the bundle without a language suffix. New `reset()` for tests.
- metadata: new class-level key `Janitor.MetaData.TEXT_KEY`, e.g. "entity.Tool", and `DispatcherTexts.title(...)`/`help(...)`,
  which look up "<key>.title" and "<key>.help" in the host's bundles via the `TranslationService`, falling back to `CLASS` and `HELP`.
- json: new meta-data key `Janitor.MetaData.CONFIDENTIAL` marks properties like passwords or tokens. Dispatch tables still
  write them to JSON by default; with `JsonWriteOptions.withOmitConfidential(true)` they are left out of the JSON and the
  JSON schema. Scripts can still read such properties, so this guards exports, not the sandbox.
- json: JSON that scripts create (`toJson()` on lists and maps, httpclient request bodies, MCP tool arguments) now
  follows `JanitorScriptProcess.getJsonWriteOptions()`. The default comes from the environment
  (`JanitorDefaultEnvironment.setJsonWriteOptions`, by default `JsonWriteOptions.COMPACT` as before); hosts can override
  it per run with `process.setJsonWriteOptions(...)`. httpclient's pretty-printing keeps the other options and only
  changes the indentation. `JanitorScriptProcess` has new abstract methods `getJsonWriteOptions()` and
  `setJsonWriteOptions(...)`.
- httpclient: all request methods now report failed requests the same way, so scripts can read `e.code` (status, 0 for
  network errors), `e.body`, `e.headers`, `e.method` and `e.url` from the caught exception. getString, getBinary and fetch
  now include the response body (getBinary as UTF-8 text); delete now checks the status and throws for 4xx/5xx, where it
  used to ignore the status, and keeps the cause of network errors. Every method treats status 200-399 as success; getString,
  getBinary and fetch used to fail on a 3xx status (redirects are followed, so this only affects a 3xx without a usable Location).
  Header names in `e.headers` are lowercase, as delivered by the JDK HTTP client.
- maven plugin: scripts in a Maven build now also get the modules mcp and pdf, in addition to the common modules and
  commonmark. So a build can e.g. call a tool on an MCP server after a release.
- new language reference in `docs/reference` (Markdown, English), for people and AI models: language, built-in types,
  standard modules, pitfalls for JavaScript and Python users, hosting, and open questions. The tables of built-in members
  and module members are generated from the dispatch tables, and every example is run as a test (`ReferenceDocsTest`,
  `ReferenceExamplesTest`; see `docs/README.md`).
- new artifact `com.eischet.janitor:janitor-docs` with the reference under `META-INF/janitor/docs/`, so hosts can read it
  from the class path with `JanitorDocs` and pass it on to users or AI clients.
- string literals now support unicode escapes (backslash, u, four hex digits), as in Java and JSON; they used to be a
  compile error. Escapes are now processed by Janitor itself instead of String.translateEscapes().
- integer literals in hexadecimal (0x1F) and binary (0b101), and `_` as a digit separator (1_000_000, also in floats),
  now work; they were accepted by the grammar but failed to compile. Hex and binary literals are 64-bit patterns as in
  Java, so 0xFFFF_FFFF_FFFF_FFFF is -1. Octal literals with a leading zero (017) are a compile error with a clear message,
  and the Java suffix L is no longer part of the grammar (it never compiled).
- **behavior change:** syntax errors after a statement are no longer muted. The parser used to hide errors around the
  optional semicolon, and ANTLR's error recovery then silently dropped tokens, sometimes whole statements: in
  `print(1) } print(2);`, `print(1)` disappeared, and `import a.b;` ran as `import a` followed by `b;`. Such scripts now
  fail to compile with a syntax error. Statements without a semicolon before a closing brace (`{ print(1) }`) or at the
  end of a line still work. Check existing scripts with `checkCompile` before upgrading.
- **behavior change:** inside a block, a statement must now do something: a call, an assignment or ++/--. Index and
  slice expressions like `list[0];` used to be accepted there by accident (they are compiled as calls); now they are
  rejected like `x;` or `x == 1;`, with the message "this expression has no effect" and the line, instead of "invalid
  block statement: Identifier=...". At the top level, every expression is still allowed and is the script's result.
- **behavior change:** too many arguments are now an error, as in Python and Java. Script functions and lambdas used to
  ignore additional positional arguments silently, unless they declared `*rest` or `**options` (which still collect
  them). 21 methods of the built-in types ignored them, too, e.g. `"banana".indexOf("a", 2)` returned 1; they now fail
  with an argument error, like the other built-in methods and `apply(map)`. A test checks that every built-in method
  rejects too many arguments. Hosts that call script functions as callbacks with more arguments than the script declares
  (JavaScript style) have to pass the right number, or the scripts have to declare `*rest`.
- **behavior change:** the wildcard operators `~` and `!~` now use real wildcard patterns: `*` for any characters, `?` for
  exactly one character, and every other character literally. Before, only `*` was translated and the rest of the pattern
  was used as a regular expression, so `.` matched any character, `?` was not a wildcard, and characters like `(`, `[`
  or `+` changed the meaning; the patterns `"*"` and `""` failed with a NullPointerException. Case is still ignored, now
  also for non-ASCII letters. For regular expressions, use `text ~ re/.../`. This changes `SingleWildCardMatcher` and
  `MultiWildCardMatcher`, which host code may use directly, too.
- the compiled wildcard pattern is now cached with the pattern; it used to be stored with the matched text, where it was
  never found again, or could be found for the wrong pattern when short strings are shared.
- **behavior change:** date and datetime literals are now read strictly: dates and times that do not exist, like
  `@2024-02-30`, `@2023-02-29` or `@2024-01-01-24:00`, are compile errors with a clear message. They used to be moved
  silently to the last day of the month, or to midnight of the next day (Java's ResolverStyle.SMART). The year must be
  at least 1, and the grammar no longer has an optional minus sign before the year (negative years never worked).
  `parseDate` and `parseDateTime` stay lenient, because scripts give their own patterns there.
- **API change for hosts:** the run methods of `RunnableScript` (`run`, `runAndKeepGlobals`, `runInScope`),
  `JanitorEnvironment.filterScript(name, code, setup)` and the `ScriptModule`, `ScriptModuleLazy` and
  `ScriptModulePrecompiled` classes now take a `Consumer<JanitorScriptProcess>` instead of a `Consumer<Scope>`. The
  callback receives the process after it has been created and before the script starts, so it can also configure it.
  `JanitorScriptProcess` has `bind(...)` (with the same overloads as `Scope`) and `bindF(...)`, which return the process
  for chaining, so lambdas like `g -> g.bind("x", value).bind("y", other)` compile unchanged. Code that declares
  `Consumer<Scope>` variables or parameters for these methods has to change the type; other scope methods are available
  through `process.getMainScope()`. `run` now creates the global scope with the runtime's environment instead of
  `Janitor.current()`, like the other run methods.
- instruction limit: `JanitorDefaultEnvironment.setMaxInstructionCount(n)` sets a default limit for every script process
  of the environment, including filter scripts, templates and callbacks; a run can override it with
  `process.setMaxInstructionCount(n)` in its setup callback. It used to be settable only on processes that a host created
  itself.
- httpclient: the client no longer has the method `_test_throwNativeException()`, which existed for tests, was visible to
  scripts, and was not used anywhere.
- files: `Zip.addText(text, entryName, encoding)` now uses the encoding; it was read from a fourth argument, so the given
  encoding was ignored and UTF-8 was always used. It also checks the number of arguments now.
- `files.lastmod(path)` now returns the right time: it used to read the milliseconds of `File.lastModified()` as
  seconds, which gave dates tens of thousands of years in the future. For a file that does not exist, it returns `null`
  instead of a date in 1970.
- the modules collections and httpclient now use dispatch tables like the other modules, so `dir(...)` and `help(...)`
  work for them. collections offers `Set`, `List` and `Map`, capitalized like classes, with `set`, `list` and `map` as
  aliases. `httpclient.fetch(url)` now reports a failed request like the client's methods: the error has the HTTP
  message instead of "fetch: error calling native code", and still `e.code`, `e.body` and so on. Both modules now check
  the number of arguments.
- **behavior change:** `string.cutFilename(maxLength)` is removed; it served a single application. A host that needs it
  can add it to the string type itself, through `getBuiltinTypes().internals().getStringDispatcher()`.
- `dir(value)` now lists the members of numbers, maps, sets, binary values, regular expressions and matchers, too; it
  used to return an empty list for them, because `JanitorWrapper` did not implement `HasDispatcher`. It does now.
- `list.removeAll(other)` now works: it removes every element that is equal to an element of the other list. It used to
  fail on every call, because it required zero arguments.
- `regex.matcher(text)` now works: `find()` steps through the matches (for `while (m.find()) { ... }`), `matches()` tests
  the whole text, `groupCount()` counts the groups, and `group`, `start` and `end` read the current match or a group by
  number or name. The matcher used to have no `find()` or `matches()`, so it never had a match, and the group argument
  was read from the wrong position. Reading without a current match or an unknown group is now a clear error.
- `assert(condition, message)` now works; it used to fail with an argument error, whether the condition held or not,
  because assert accepted at most one argument. `assert()` without a condition is now an argument error.
- unary plus (`+x`) now works as the counterpart of unary minus: it returns a number unchanged. As in Java and Python,
  and unlike JavaScript, it does not convert other values: `+"3"` is an error. It used to be a compile error.
- imports: dotted module names (`import a.b;`) are no longer part of the grammar; they never worked. Hosts that want
  hierarchical names can offer them with the string form, `import "acme.crm" as crm;`.
- catch: the value of `throw value` is now available as `e.value`, and properties that errors do not have themselves are
  read from it, so `throw {code: 404};` can be caught and read as `e.code`.
- catch: `e.message` is now the error text without the traceback (e.g. "name 'x' is not defined", or "boom" for
  `throw "boom"`); the whole text, which `e.message` used to return, is now `e.traceback`. Scripts that searched
  `e.message` for text keep working, unless they looked for the traceback itself. The Java message (`getMessage()`) is
  unchanged; the text alone is available as `JanitorRuntimeException.getText()`.
- compile errors from `runtime.compile(...)` now include the compiler's message, e.g. "Compiler Error: integer literal out
  of range: ...", instead of only "Compiler Error".
- string literals now accept the JSON escape for a slash (backslash, slash), as written e.g. by PHP's json_encode, so
  every JSON text is a valid Janitor literal.
- scripting-intro.md is removed; the language reference in docs/reference replaces it. It described semicolons as
  required and a C-style for loop, which Janitor does not have.
- REPL: `print` separates several arguments with a space, as the test runtime does; it used to print them without a
  separator.
- REPL: backslashes in the input are no longer removed by JLine, so escape sequences like "\t" work in the REPL, too
  (JLine option DISABLE_EVENT_EXPANSION).
- every method and property of the built-in types now has a HELP text, so `help(...)` works for all of them. The HELP
  texts of `string.length` and `string.trim` no longer start with "String.".
- skipped 0.9.70 for technical reasons


# 0.9.69, 2026-10-20 (internal release only)

- new module "mcp" (com.eischet.janitor.modules:mcp): a client for MCP (Model Context Protocol) servers, so that scripts can
  list and call the tools of any MCP server: `srv = mcp.connect(url, {"headers": {"Authorization": "Bearer ..."}});`,
  `srv.tools()`, `res = srv.call("name", {...})` with `res.isError`, `res.text`, `res.content` and `res.structured`.
  Options: headers, timeoutSeconds, clientName/clientVersion, transport ("streamable" or the older "sse") and throwOnError;
  hosts can set defaults with McpModule.registration(...). Connections are closed when the script ends. Built on the
  official MCP Java SDK (mcp-core and mcp-json-jackson2 2.1.0, which bring reactor-core and jackson-databind); these
  dependencies stay in the module. Like all modules with network access, only available where the host registers it.
  Included in the REPL.
- language: new operators "in" and "not in", like in Python: `17 in [16, 17, 18] == true`. They bind tighter than `==`
  and looser than `<`. "in" calls the method `__in__` of the right operand with the left one, and that method must return
  true or false; other results and values without `__in__` are errors. Lists and sets check for an equal element, maps
  check the keys, strings look for a substring (`"bar" in "foobar"`). Host types support "in" by adding `__in__`
  (`Janitor.IN_OPERATOR_METHOD`) to their dispatch table. "in" can still be used as a name.
- logging: BasicFormatter (console and file log) prints each exception message only once. Wrapping exceptions usually repeat
  the messages of their causes, e.g. new RuntimeException(e) or a script error listing all of its causes; such a message is
  now left out, only the class name and the stack frames of that cause are printed. The new BasicFormatter.formatStackTrace
  does the formatting.
- logging: when a registered ExceptionFormattingHandler formats an exception, the stack trace is no longer appended as well.
  Handlers are only called for records that carry an exception.
- json: reading JSON into objects with dispatch tables, a field that is null is now read like a missing field: the property keeps
  its value. Before, null failed for string, integer, long, double and boolean properties ("expected a string but was NULL"),
  including the nullable variants, and set BigDecimal properties to 0.
- orm: ForeignKey.matches/matchesWithUnknownType/isPointingTo compare a ForeignKeySearchResult (e.g. a combo value) by its ID, like
  a ForeignKeyInteger; before, it matched nothing but itself, not even the entity it points to. An empty search result matches
  nothing, like ForeignKeyNull. ForeignKeySearchResult.hashCode is now the same as ForeignKeyInteger's.
- language: assigning to a property of a host object, with `obj.prop = value` or `obj.apply({prop: value})`, no longer
  reads the property first. Before, the getter always ran, so an assignment failed when the getter could not work yet,
  e.g. one that lazily loads binary data from the database for an object that has not been stored. Properties from dispatch
  tables now come as lazy TemporaryAssignables (`TemporaryAssignable.lazy`), which read their value only when needed; reading
  a property still calls the getter right away and reports its errors as before. New for hosts: `Dispatcher.dispatchForAssignment`
  and `JanitorObject.janitorGetAttributeForAssignment` (both default to the old lookup). apply() no longer hides errors from
  looking up a property behind "property value ... [JNull] cannot be assigned to", but names the actual error.
- language: compound assignments (`+=`, `-=`, `*=`, `/=`, `%=`) work on members and indexed elements. Before, `m.n += 1`
  or `list[0] += 1` behaved like `=` and assigned just the right-hand side, so `m = {n: 5}; m.n += 1` left `m.n == 1`.
  The object on the left (e.g. `f()` in `f().n += 1`) is evaluated only once.
- deps: commonmark 0.30.1, jansi/jline 4.4.8 (both documented in 0.9.68, but forgotten?), maven-exec-plugin 3.6.4
- orm: cache metrics. A host can install a DaoMetricsProvider with OrmMetrics.install(...); every GenericDao with a cache then reports
  hits, misses, the load time after a miss and evictions (EvictionReason LRU or TTL) to the DaoMetrics it gets for itself. Without a
  provider nothing is reported, and DAOs without a cache never ask. EntityCache has new default methods setEvictionListener, size, maxSize
  and ttl; SimpleEntityCache implements them (TTL is reported when a lookup finds an expired entry). New: GenericDao.getCacheState() and
  GenericDao.getDaoCollection().

# 0.9.68, 2026-10-16 (internal release only)

- experimental new module "msgraph" (com.eischet.janitor.modules:msgraph): a small Microsoft Graph client for mail folders and
  messages (application permissions via azure-identity), built on java.net.http instead of the Microsoft Graph SDK;
  results are Janitor objects (MailFolder, MailMessage, ...), usable from Java and scripts. Included in the REPL.
- json: removed the deprecated JsonExportControls; use JsonWriteOptions.COMPACT / PRETTY instead.
- json: Janitor no longer depends on Gson. JSON is read and written by "native", a hand-written parser and writer in
  janitor-toolbox (com.eischet.janitor.toolbox.json.impl) without any library; it writes the same JSON as Gson did, and is faster at writing. When reading, LENIENT
  now follows the JsonReadMode Javadoc exactly: trailing commas are accepted in objects, too, and no longer read as an
  extra null in arrays; Gson's other oddities ("=" or "=>" between names and values, ";" between values, unquoted
  values, "#" comments, several top-level values, the ")]}'" prefix) are errors. A leading byte order mark is only
  accepted in LENIENT. Nesting is limited to 1000 levels (Gson: 255), numbers to 1000 and strings to 20 million characters.
  The Gson classes (GsonInputStream, GsonOutputStream, GsonJsonStreams) and FlexiDateParser have been removed; use
  Janitor.readJson / Janitor.writeJson or JsonStreamFactory instead, and add Gson to your own project if you use it directly.
  Other implementations can still be plugged in with the ServiceLoader and selected with -Djanitor.json=NAME.
- time: DateTimeUtils moved from com.eischet.janitor.json.impl (janitor-lang) to com.eischet.janitor.toolbox.time
  (janitor-toolbox). DateTimeUtilities has been removed; use DateTimeUtils.convert(...) and the new
  DateTimeUtils.fromEpochSeconds(...) instead. These always use the configured TimeZoneSource, where DateTimeUtilities used
  the JVM's default time zone; this affects dates converted from java.util.Date and java.sql.Timestamp, int.epoch in
  scripts and file modification times in the files module.
- maps: new script method map.remove(key), returning the removed value or null; map.clear() did not actually clear the map.
  Map methods now check their argument count, e.g. map.size(1) or map.put(key) is an error instead of being accepted.
- JMap: janitorGetHostValue() returns the wrapped map itself instead of a copy; values() returns an unmodifiable copy;
  new containsKey/containsValue/remove.
- json: map and list parsing has a single implementation, JMap/JList.readJson and the new Janitor.readJsonValue, each with
  an optional JanitorEnvironment; JSON null values no longer break JMap.readJson. The scripts' parseJson methods create
  all values in the script's environment. JCollection has been removed; use Janitor.readJsonValue instead.
- orm: new JanitorOrm.MetaData.NULL_REFERENCE_ID (per column) and OrmDaoCollection.getNullReferenceId() (default for all
  DAOs) for schemas that point "nowhere" to a system row instead of NULL, e.g. Assyst's id 0: references to nothing are
  written as that id, the id is read back as a null reference, and ISNULL/ISNOTNULL filters include it.
- orm: references are written as their id without being resolved first. Before, a reference that could not be resolved
  (e.g. an unknown short code, or one inserted in the same transaction) was silently written as NULL; an unknown short
  code is now an error. ColumnMapping has a new component nullReferenceId; CommonDao.readColumn/writeColumn work on mappings.
- dbxs: shorter messages for failed statements: what the database said comes first, then the statement in a shortened form
  (inserts/updates as table and number of columns), then the arguments in one line, labeled with their columns where the
  statement tells them, with NULLs listed apart and long values cut off. The full statement and the arguments are available
  from the new DatabaseError.getSql() / getArguments().
- script errors: "caused by" no longer repeats a cause's message when its first line has been said already (only its class
  is listed), e.g. the driver's exceptions below a database error.
- docusign module: remove statusDateTime field because it disappeared in the new version of the library
- build: parent POM lib-public 1.0.14; GPG signing can now be skipped for local installs with -Dgpg.skip
- deps: slf4j 2.0.19 (via parent); azure-identity 1.18.7 and azure-core-http-jdk-httpclient 1.2.0 (msgraph),
  java-jwt 4.6.2, docusign-esign-java 6.9.0, commonmark 0.30.1, jansi/jline 4.4.8

# 0.9.67, 2026-10-15 (internal release only)

- json: new JsonWriteOptions (indent, NaN/Infinity handling, leaving out null/empty values) replace JsonExportControls,
  which is deprecated; JsonOutputStream.isOmitting has been removed.
- json: JSON streams now come from a JsonStreamFactory (found via ServiceLoader, selectable with -Djanitor.json=<name>
  or by overriding JanitorDefaultEnvironment.createJsonStreamFactory()); new helpers Janitor.writeJson/readJson;
  JsonExportable now extends JsonWriter. Gson is still the only implementation.
- Janitor.parseJsonToMap/parseJsonToList are now public static; they were package-private instance methods before.
- improve handling of nullable object properties


# 0.9.66, 2026-10-13 (internal release only)

- make JanitorEnvironment::adModule and addModuleResolver fluent, add some missing nullability annotations
- make handling List<Long> properties more convenient
- mustang: add method exportXmlEn16931() to invoice objects, which returns an XML string of the invoice in EN 16931 format
- orm: Extend PropertyHandle to OrmPropertyHandle for type-safe Java access to ORM-specific properties; improve filter
  searching by handling UPPER and lower case searches better.
- dbxs: dialects support paging/limiting for H2, MySQL, Postgres now, too.
- janitor-orm-rest: experimental support for RESTful access to ORM objects, auto-generated from your entity mappings.
- deps: h2 2.5.252, install4j 13.1.1, templating-maven-plugin 3.1.1, jansi/jline 4.4.6, jersey (via docusign) 4.0.3,
  maven-resolver 2.0.24


# 0.9.65, 2026-09-30 (internal release only)

- applying maps to objects now produces better error messages
- orm: rearrange/simplify the 'wranglers' to be more specific dispatch tables
- initialization of build-in types' dispatch tables has been moved into the implementation classes, e.g. JStringClass
- deps: jansi, jline 4.4.5; java-jwt 4.6.1; maven-resolver 2.0.23; maven-plugin-plugin 3.15.2; maven-plugin-annotations 3.16.0;
  maven-deploy-plugin 3.2.0; maven-install-plugin 3.2.0; jackson 2.22.3 (unit tests)


# 0.9.64, 2026-09-03 (internal release only)

- Janitor now provides a number of ScriptModule classes which simplify the creation of custom modules from script code.
- standard module 'janitor' added, with janitor.revision giving the current revision, e.g. janitor.revision == "0.9.64-SNAPSHOT",
  and janitor.host giving the hosting app name, if the app sets it.
- janitor.args allows accessing command line arguments, when applicable. The standard REPL sets them to the main args,
  other cases depend on the hosting app.
- Bugfix: LogicOr did not short-circuit from the left side, but instead evaluated both sides. Fixed.
- Bugfix: try/catch/finally missed some cases, e.g. when the try block throws a control flow "exception".
- Bugfix: closures were not properly implemented.
- Bugfix: Janitor.current() ignored automatic providers.
- Bugfix: GenericDispatchTable.addBigDecimalProperty added a setter that always threw an exception.
- Bugfix: os.exec stability improved
- Bugfix: files module; don't leave zip files dangling open when user fails to call close()
- Bugfix: various small bugfixes in dbxs, and some unit tests added
- Bugfix/clarification: SimpleResultSet::getInt returns int, getIntegerInstance returns Integer.
- Dispatch tables can now be told to include/omit the "apply" method, so we can suppress it where not needed, e.g. when 
  implementing modules.
- janitor-orm: added an overview doc (by Claude) and some small bugfixes (also by Claude)
- mustang module: is more complete now
- pdf module added
- Grammar: allow script code to start with a '#shebang', which is ignored
- Deps: Install4j 13.1, docusign-esign-java 6.8.0, maven-resolver 2.0.22, jansi/jline 4.4.0
- Deps, build time: Bouncy Castle pinned down to 1.85 to help with offline builds
- stop shading jars (common modules, standalone repl) because it seems to cause more problems than in solves


# 0.9.63, 2026-08-25 (internal release only)

- Maps: stuffing a function into a map and then calling it as map.foo() broke after enabling shorthand assignment. Fixed.


# 0.9.62, 2026-08-19 (internal release only)

- Lists and Maps now come with a `copy` method that creates a shallow copy.
- Maps now support shorthand assignment, e.g. `m1["foo"] = "bar"` can be replaced with m1.foo = "bar".
  Exception: you cannot assign to pre-defined attributes. E.g. `m.isEmpty = 17` will fail because it will try to assign
  to the bound method.
- JavaDocs and nullability annotations have been improved in the dbxs module.
- improved nullability annotations for dispatch table addXXX methods
- removed deprecated FilterScript constructor
- rewrote how templates get default values, so callers can now extend the default set of template vars automatically.
  Instead of one fixed object, we now allow one per-process implicit object and one per environment. Configuration is
  easier because, instead of one fixed object, you can now supply a function String → JanitorObject for lookups.
- updated deps: mustang, commonmark, junit 


# 0.9.61, 2026-08-10 (internal release only)

- operator precedence mistake fixed: "not" was too high up in the precedence hierarchy, causing "not foo ~ 'bar*'" to be
  evaluated as "(not foo) ~ 'bar*'" instead of "not (foo ~ 'bar*')", which was intended.
- deps: commonmark 0.29.0, mustangproject 2.24.0, jline/jansi 4.2.1
- janitor-repl can now be built as a Windows installer, via the `install4j` profile. This requires a license for
  install4j, so it's disabled by default.
- added module "docusign", which wraps the docusign-java-client library


 # 0.9.60, 2026-06-29 (internal release only)

- orm: make toString methods for ForeignKey instances more compact and readable
- orm: do not fall through to throwing an illegal arg exception in JoinDao::deleteForScript
- deps: jansi 4.1.3, mustangproject 2.23.1


# 0.9.59, 2026-06-12 (internal release only)

- logging: added some facilities to configure logs via scripting


# 0.9.58, 2026-06-11 (internal release only)

- orm: the DAOs now have listeners that can notify you about inserts, updates, and deletes.
- orm: the DAOs now have a `jsonSchema` property that returns a JSON representation of the schema.


# 0.9.57, 2026-05-28 (internal release only)

- new module "commonmark", wraps the commonmark-java library.
- Bugfix: GenericDispatchTable::addConstructor apply the optional map arg to itself instead of the created instance


# 0.9.56, 2026-05-20 (internal release only)

- revised the structure of the `janitor-modules` subproject, removed the predecessor, "janitor-commons", and added a convenience "kitchen sink" jar, `janitor-modules-common`.
  The "common" dependency will always strive to include all modules, except for those that come with huge external dependencies.
- New module: "mustang". These are some (minimal) wrappers around the Mustang E-Invoicing library. This module comes with a load of dependencies.
- All objects based on a GenericDispatchTable now come with an `apply` method that takes a map and automatically copies the map values into the object.
  This pattern has proven very popular with users in my "upstream project". Applying properties that do not exist or do not fit will throw an exception.
- janitor-orm: add utility methods for Java-Stream-friendly nullness checking to `ForeignKey`.
- date objects can now be turned into strings via the string or format method (still need to settle on one name instead of having two alias names),
  just like datetime objects already can.
- JsonException is now a RuntimeException to make using the various JSON-related methods less cumbersome
- added a simple XML parser, accessible via the default files module: files.readXml(filename, encoding); files.parseXml(string).
- janitor-logging: this module is an SLF4J provider and should never be a dependency of library projects, only of apps.
  All "library-facing" parts have been moved to the `janitor-toolbox` module, because it is included by all other modules.
- dependency updates: jline, jansi, shade plugin, maven invoker


# 0.9.55, 2026-04-23 (internal release only)

- orm: remove old findByFilter implementations; allow clients to look at the SQL generated by findByFilter without executing it.
- logging: add "entity" to the logging context, add a logger that adds a "verbose" mode to Loggers


# 0.9.54, 2026-04-22 (released to maven central)

- add `exportToJson()` to the Java side of JList, JMap which automatically uses the default Janitor env, making calls more compact.
- add `clear()` to JList and JMap, both Java and Janitor sides.
- add JetBrains @Contract annotations, starting with JMap, so IDEs better understand the code.
- orm: allow rewriting filter queries for testing purposes


# 0.9.53, 2026-04-15 (released to maven central)

- Starting with this release, Janitor is now uploaded to Maven Central as com.eischet.janitor:janitor-lang:0.9.53 etc.
- toolbox: the TranslationService allows override values for translation keys to be programmatically set
- dbxs: add setQueryTimeout and setMaxRows to SimplePreparedStatement, add isTimeout to DatabaseError.
- orm: the Dao interface gets new "findByFilter" variant that, instead of accumulating more and more special arguments, encapsulates them all into one single object.
- dependency updates: jline, jansi 4.0.12


# 0.9.52, 2026-04-07

- improved equality checks by unpacking left and right and reapplying the operator (Janitor.java, areEquals)
- improved the brrr module
- orm: allow ordering to be applied to filter searches 
- introduce a handy "shift" method for call arguments (java side)
- the SLFLoggingRuntime can now display a custom "context", e.g. the name of a script file
- dependency updates: jline, jansi, maven stuff


# 0.9.51, 2026-03-30

- new operator: `~=` performs case-insensitive string comparisons, e.g. ("j" ~= "J") == true.
- new maven module: janitor-modules will collect a number of "builtin" modules, which users can include in their projects as needed
- new Janitor module "httpclient" brings a simple HTTP client, e.g. for accessing REST APIs
- new Janitor module "brrr" brings a wrapper class around "brrr.now"'s Message format.
- both these new modules are by default included in the Maven plugin, meaning I can now send myself a brrr when my build is done...
- orm: when resolving a foreign key, "" now means NULL instead of throwing an exception.
- dependency updates: jansi/jline, jackson
- upgrade Java 17 to 21 because httpclient uses Java 21 feature


# 0.9.50, 2026-03-23

- orm: relax the field name check pattern (for an internal app)
- dependency updates (jansi/jline 4.x, maven resources plugin 3.x)


# 0.9.49, 2026-03-13

- orm: enable subclasses to access more parts of the filter logic, for implementing 'fake column searches' in an internal project
- simplify SLFLoggingRuntime construction
- some dependabot updates


# 0.9.48, 2026-03-04

- orm: Filter isComplete() check did not look at the date value
- orm: improved filter expression handling
- dbxs: improved date / datetime handling


# 0.9.47, 2026-02-24

- ORM: allow automatically sorting the lazy-loaded entries for AssociatedList objects
- some dependabot updates


# 0.9.46, 2026-02-20

- Dependency Upgrades: JB Annotations 26.1.0, Parent POM 1.0.10.
- Centralized all unit tests in new janitor-tests module, which will not be deployed, to simplify and share the required setup code for the interpreter.
- ORM: Improve Filter Expressions, making them less error-prone to use. (There's an internal UI tool using those to query a DB...)


# 0.9.45, 2026-02-12

- ORM: Further DispatchTable related improvements when mapping foreign keys in the janitor-orm module, Filter Expression bug fixes


# 0.9.44, 2026-01-30

- When converting JMap (Hashmaps) to JSON, default values are now serialized. Before, `{foo: false}.toJson()` omitted the field "foo". This applies to
  all types of value that are "primitive" in Java, which means they have a natural default.
- DispatchTable is now more precise, because the Function interfaces wrapping getters and setters were replaced by custom ones that make it clear when
  a field is nullable and when not, and that explicitly show us when (Java) primitive field types are used (which would throw NPE when assigned null).
- DispatchTable is now more forgiving, because it allows all getters/setters to throw Exception now, making it easier for users to map their classes.


# 0.9.43, 2026-01-26

- Scope.java: rebinding of a variable in a sealed scope is now rejected. There was an error message already, but the rebind did take place.
- improve access to map values by properly unpacking them from TemporaryAssignable to the real value where needed.
- small QOL improvements in the toolbox and the ORM module.
- In the maven plugin, getDependencies is fixed to take into account the actual versions of dependencies with transitive updates.


# 0.9.42, 2026-01-19

- just cleaned up some old stuff (semicolon removal, grammarkit experiment)
- there's now a simple IDEA plugin at: https://github.com/eischet/janitor-idea


# 0.9.41, 2025-12-23

- JList: set(index, value) method added, which grows the list when needed
- ORM: some ORM tweaks for an upstream project
- skipping v.0.9.40 because of a build issue


# 0.9.39, 2025-12-08

- Fixed a template parser bug: templates that end in "'" produced invalid script code.
- Added missing containsValue method to Maps
- A bunch of convoluted calls like "runtime.getEnvironment().getBuiltinTypes().<type>(...)" where shortened to "Janitor.<type>(...)"


# 0.9.38, 2025-11-21

- Improve and simplify the ORM module.
- Fix the logging dependency for the REPL.
- Shade the REPL jar so it can be run with java -jar.
- The REPL now uses JLine for improved prompting by default.
- added "janitor-generator", an experimental generator for Java code that includes Janitor mappings
- Add a meaningful toString() method to EvaluatedArgument in the Call Args; error messages are so much more useful with readable contents.


# 0.9.37, 2025-11-12

- Improve toString() for TemporaryAssignable to aid debugging.
- Improve a lot of nullability annotations.
- Catch RuntimeExceptions in Script and Statement, making the runtime more robust in the face of errors.
  Runtime exceptions that occur in Java Code can now be caught by script code, where the script used to be terminated instead.
  JanitorError extends RuntimeException is provided as a base class for your own hierarchiy of runtime exceptions,
  but at the moment it is not processed differently from other runtime exceptions.
- Keep parameter names (via maven compiler plugin, via company root POM 1.0.6)
- Basic support for BigDecimal properties in dispatch tables.
- added the standalone project "dbxs" as module "janitor-dbxs", which will first be updated gently and then be enhanced with Janitor bindings
- added the standalone project "janitor-orm", a *very experimental* (but working) simple ORM for Janitor objects.
- In janitor-logging, the required @AutoService annotation was placed correctly, but no annotation processor was configured, so it did not do anything.


# 0.9.36, 2025-10-27

Just a few cosmetic changes:
- fix snapshot repo for automatic builds on GitHub Actions
- remove a number of leftover debug statements that wrote to stderr/stdout

# 0.9.35, 2025-10-21

Updated grammar:
- Syntax is prepared for *args and **kwargs, but they are not fully implemented yet.
  Notably, these are currently only available on functions, not on lambdas.
- Semicolons are now optional at the end of a statement, similar to JavaScript
- Unused lexer symbols were removed: "|", "#".
- Function calls were simplified in the AST compiler.
- The syntax has been updated to see assignments as statements, not expressions, which
  was intended from the start, but I somehow never got around to fixing. As a side effect,
  the language is now stricter with unbalanced parentheses, which I have no real explanation
  for, but which is a good thing.
- The throw statement has been implemented.


# 0.9.30-33, 2025-09-18

0.9.30: Packaging changes only. Janitor is now deployed to a small public maven repo; see pom.xml if interested.
0.9.31: moved the project under a new common parent POM for simpler dependency management.
0.9.32: release with updated POM, no changes.
0.9.33: the Maven plugin interfered with the class path; fixed by setting all dependencies to "provided".


# 0.9.29, 2025-09-15

Defend against null pointer exceptions coming from unset locations, as reported by an upstream project customer.

Lists without a specified element type can now be read from JSON. Objects within the list will be returned as Maps.

Generic Maps can now be read from JSON.

Add factory methods for nullable ints and longs to the Janitor interface.

JDateTime was missing equals/hashCode.

JDateTime and JDate can now be properly written to JSON, and basic support for reading from JSON has been added.


# 0.9.28, 2025-08-25

Add missing list methods "remove" and "removeAll" that remove elements (by equality) from the list.

Add a "value expander" that allows you to auto-translate values assigned to object properties.
E.g. your client code can detect "a.foo = 'bar'" and turn the string 'bar' into an object instance that can actually be assigned to the property.
This works great with database lookups (in the not-yet-public janitor-orm sister project) and will be useful for enums, too, where you could
turn the 'bar' string into an actual enum instance without much ado.

The wildcard matching operator now handles null values more consistently. Instead of failing, a "null" string will make the operators return false.

(0.9.27 was skipped because of a premature internal package deployment.)


# 0.9.26, 2025-08-21

Add a value converter to object properties in the GenericDispatchTable, so you can chose to convert script values in app object.
This is used in a project to enable assignments like `foo.bar = 'frobnicate'` to automatically look up a database object by the string value and assign *that*
to the property instead of the string value. This is very useful in classes that have "foreign key" properties. Value conversion is handled by the client,
so you can make it work however you want. The default implementation simply casts to the expected type.


# 0.9.25, 2025-08-20

Wildcard matching operator: if either side of the operator is null, return false. This applies to both the "~" and "!~" operators in the same way, as SQL does it with "LIKE" and "NOT LIKE". 

List: the 'remove' method was not added to the default dispatch table, and it was actually "removeAll". Fixed both.

Skipped 0.9.24 because I deployed a broken version internally by mistake.


# 0.9.23, 2025-08-14

`"foo"[:8]` now returns `"foo"` instead of failing with an exception, like it was always meant to.

Script processes now always have a name, which an upstream project uses for auditing data access.
The name is filled with the module name, which was always mandatory, and should not influence existing client code.

A number of @Nullable/@NotNull annotations were added to clarify the API auf the JanitorScriptProcess.


# 0.9.22, 2025-08-05

JanitorEnvironment: enable auto-discovery of modules via the Service Loader mechanism; this is an opt-in feature.

Maven Plugin: opt in to this new auto-discovery. Use case: I'm auto-generating TypeScript definitions for Java Code in a web project.

Relax some parts of the GenericDispatchTable, which were rejecting valid values since 0.9.21, e.g. null for a nullable string property.

General toolbox thing: Add a very simple i18n tool that handles a single resource bundle for translations.

JList is now JanitorComposed, not wrapped, to hide the inner list object. This enables us to more easily implement list properties that, when changed,
"write back" to the original object. E.g. you can now "foo.entries.add('bar')", which would've manipulated a temporary list and had no visible effect
before when a simple addListProperty(getter) call was used to define "entries".

Dispatch tables now take an optional, but recommended, java default constructor. Having this enables reading objects from JSON lists, for example.


# 0.9.21, 2025-07-18

Many helper functions, e.g. for creating script objects like integers and floats, have been centralized in the new "Janitor" class.
The plan is to move most client-facing code into that class. Instead of getting the builtins from somewhere, you can now simply write
`Janitor.string(...)` to create a string instance, for example. That's both nicer to read and easier to remember.

Behind the scenes, it is still possible to provide a custom Environment, either discovered via the service loader mechanism or manually, but your code
doesn't have to reference it all over the place.

Made the REPL work and added a standalone REPL jar. Some logging issues remain, where SLF4J bindings are not picked up; still figuring that one out.

New MetaData Key TYPE_HINT is automatically populated by the DispatchTable where possible. This means that Java code can now more easily introspect an unknown object.

We now have distinct "glue" and "runtime" exceptions, where the new glue exception can be converted to runtime in order to get a proper script stack trace.
This makes code working with Janitor types much simpler, mainly because it's now unnecessary to carry around references to a running script process or to
the runtime. 


# 0.9.20, 2025-07-02

The runtime now supports arbitrary callbacks to be executed; those are JCallable (and usually JanitorObject) instances that are retrieved from another script
and then can be called by the Java side when needed.


# 0.9.19, 2025-06-25

Add a regex matcher class, in Java style, e.g. `m = re/(foo)/.matcher(text);`
Add arbitrary meta data to dispatch tables.
Add rudimentary support for Pythonic "dir" and "help" functions as default builtins.


# 0.9.18, 2025-04-24

Add os.getenv(string): string to the os module.
When serializing objects to JSON, using the DispatchTable, omit empty strings by default.
Skipped 0.9.17 because of build settings mistake.

# 0.9.16, 2025-04-23

Improve JSON output in the "GenericDispatchTable" implementation: ignore defaults like 0, "", 0.0d instead of writing them; automatically output lists.

JanitorDefaultEnvironment now provides a static "create" method that allows creating envs as one-liners, for use in unit tests, like this:

```java
    @BeforeAll
    public static void setUp() {
        SomeSingleton.setJanitorEnvironment(JanitorDefaultEnvironment.create(new JanitorFormattingGerman(), System.err::println));
    }
```

# 0.9.15, 2025-03-28

Update the maven plugin to add os.exec, for another project that uses this plugin.


# 0.9.14, 2025-03-19

New string method `split` splits a string into a list of substrings by the given separator.
Usually, a separator is taken as a string: `'1,2,3'.split(',')` returns `['1', '2', '3']`.
This string can be empty, splitting by each character: `'abc'.split('')` returns `['a', 'b', 'c']`.
If the separator is a regular expression, it is used to split the string: `'1,2,3'.split(/,/)`. This is very similar to how split works in Java.

''.encode(charset) encodes a string to a binary representation using the given charset, which defaults to UTF-8 when omitted.



# 0.9.13, 2025-02-20

Tweak JSON parsing to return integers for numbers that are integers, and doubles only for numbers that are not.
This improves interoperability with many JSON APIs, which seem to have issues with e.g. an ID value of 5.0 where 5 is 
expected, even though there are actually no integers in the JSON specification.


# 0.9.12, 2024-11-28

Fix maps throwing a null pointer exception when non-existent keys are accessed as d.foo instead of d["foo"].
This makes map.foo behave like map?.foo in call cases now, which is probably more readable, especially when working with JSON-like data.


# 0.9.11, 2024-10-29

Add some properties to the maven plugin.


# 0.9.10, 2024-10-07

Provide automatic conversion to/from JSON in classes that extends JanitorComposed<T>, base on the existing dispatch tables.  Basic cases work, but overall the feature needs some more thought.


# 0.9.9, 2024-09-11

New 'md5' and 'sha256' methods on binary values to calculate checksums.
Provide easier access to the dispatch tables for builtin types, though I'm not happy with having those implementation details in the API.


# 0.9.8, 2024-09-05

0.9.7 broke filter scripts with implicit objects in an app; restoring old behaviour.


# 0.9.7, 2024-09-05

Added basic syntax highlighters for ACE, TextMate and VS Code. Added a logo.
Added several example scripts, some implementing challenges from sampleprograms.io.
Remove the "CompilerSettings", which allowed to automatically turn "." into "?.", which
was a bad idea from the start and caused subtle concurrency bugs in unit tests.
Lots of test improvements, some refactorings.


# 0.9.6, 2024-08-13

Added a number of unit tests.
Converted JString into a composite instead of a wrapper.
Durations can now be added and subtracted.
The AST can now be written to JSON.
Lots of names, signatures, comments cleaned up.


# 0.9.5, 2024-08-07

Merged addModule/registerModule in the Environment interface, of which one was only an empty stub.
Small fixes for Scopes.


# 0.9.4, 2024-08-02

Fixed some design mistakes with JsonOutputStream; a number of helper methods for writing optional values have
had their signature changes to key, value instead of the surprising value, key, and all have been renamed to "optional".

Enable mapping true|false|null for Java Boolean fields in dispatch tables.

Added some tests.


# 0.9.3, 2024-07-30

New JSR223 implementation. See Jsr223TestCase for a simple example.
Contexts are not implemented yet, but bindings should work reasonably well.
Note that this is currently just a by-product, "because we can", not our main artifact.

The "baseDispatch" in the builtin types interface can now be used to add properties/methods to all builtin
objects; all dispatch tables now support simple inheritance.


# 0.9.2, 2024-07-27

An older "class" implementation  is removed and replace by a new "dispatch table" approach, which is easier to extend.
Most built-in classes have been updated to use dispatch tables instead of classes or even hand-written dispatch logic.
A number of implementation details have been moved out of the "api" into the "lang" implementation package.


# Initial Release 0.9.1, 2024-07-17

This is the first public release, after the language grew within a custom application for a couple of years.
