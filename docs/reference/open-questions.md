# Open questions

This page lists behavior that the reference documents as it is, but that looks unintended, is incomplete, or is not
decided yet. Scripts should not rely on these points; they may change. Each item says what happens today and where in
the code it comes from.

<a id="language"></a>

## Language

<a id="deprecated-operators"></a>

### Deprecated operators `&&`, `||`, `!` and `<>`

`&&`, `||` and `!` exist only so that scripts taken over from JavaScript keep working, and `<>` is a second spelling of
`!=`. They are planned to be removed in Janitor 1.0.0, so that there is one spelling for each operator: `and`, `or`,
`not`, `!=`. `!` is also a trap for JavaScript users, because it binds weaker than `==` (`!a == b` is `!(a == b)`).
`!=` and `!~` are separate operators and stay. The plan:

1. In a 0.9.x version, compiling a script that uses one of them gives a warning.
2. In 1.0.0, they are compile errors whose message names the replacement, e.g. "`&&` is not supported; write `and`",
   so that people and AI models can fix scripts in one step.

Hosts should check their stored scripts with `checkCompile` before upgrading.

<a id="operator-methods"></a>

### Operator methods like `__eq__` and `__lt__`

Today, only two operators look up a method on the value: `x in value` calls `value.__in__(x)`, and `value[i]` calls
`value.__get__(i)` (see [`dir`](builtins.md#global-dir)). All other operators, such as `==`, `<` and `+`, are fixed in
the runtime (`JanitorSemantics`).

The plan, not designed yet: more operators get methods like in Python, e.g. `__eq__` for `==` and `__lt__` for `<`, so
that types that want it can define their own rules for operators. Open design points include which operators get
methods, how related operators (`!=`, `<=`, ...) follow from them, and what happens if only one of the two values has
the method.

<a id="modules"></a>

## Modules

<a id="module-documentation"></a>

### Documentation of the larger modules

`pdf`, `mustang` and `docusign` mirror large Java libraries. Their members are listed in
[module-types.md](module-types.md), but the arguments of their functions are not described, and their dispatch tables
have no HELP texts. The same holds for most members of the other modules. HELP texts in the module code would make the
generated tables useful.

This is left open on purpose for now: the modules are still rather experimental.

<a id="hosting"></a>

## Hosting

<a id="time-zone"></a>

### Time zones outside of a script process

Scripts run in the time zone of their environment, or in the one the host sets for a run. Two points are left:

1. Code without a process (the JSON support in janitor-toolbox, `nativeToScript`, the JSON support of dispatch tables,
   `Janitor.now()`) still uses the JVM-wide zone of `DateTimeUtils`. If a host sets another zone for an environment or a
   run, the values converted there are off by the difference.
2. Instead of a time zone alone, the environment could hold a `java.time.Clock` (zone plus current time), so that tests
   can also fix `@now`.
