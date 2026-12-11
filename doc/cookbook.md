# globs-commandline cookbook

`org.globsframework:globs-commandline` — turn command-line arguments or environment variables into a `Glob`.
The `GlobType` is the whole declaration of the options: one field per option, its Java type gives the
conversion, and a few annotations cover mandatory options, positional arguments and sub-commands. Read the
core cookbook first (declaring a type, set/unset). Every snippet is executed by
`src/test/java/org/globsframework/commandline/doc/CookbookTest.java`: keep the two in sync.

```java
import org.globsframework.commandline.ParseCommandLine;
import org.globsframework.commandline.ParseEnvironment;
import org.globsframework.commandline.Mandatory;        // the annotations are this module's, not core's
import org.globsframework.commandline.UnNamed;
import org.globsframework.commandline.ArraySeparator;
import org.globsframework.commandline.ParseError;
import org.globsframework.commandline.EnvironmentVariableNotSetException;
import org.globsframework.core.metamodel.annotations.DefaultInteger;   // defaults are core's: DefaultString, …
```

## Declaring the options and parsing

One field per option; the field name is the option name (`--<field name>`, or the `FieldName` annotation for
another spelling):

```java
public static class Opt1 {
    public static final GlobType TYPE;
    public static final StringField NAME;
    public static final StringArrayField VALUE;
    public static final IntegerField VAL;

    static {
        GlobTypeBuilder builder = GlobTypeBuilderFactory.create("opt1");
        NAME = builder.declareStringField("name");
        VALUE = builder.declareStringArrayField("value", ArraySeparator.create(','));
        VAL = builder.declareIntegerField("val", DefaultInteger.create(123));   // filled in before parsing
        TYPE = builder.build();
    }
}
```

```java
Glob opt = ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(List.of(args)), true);   // true: ignore unknown parameters
// --value toto titi --value A,B,C --name "a name"  →
opt.get(Opt1.NAME);        // "a name"
opt.get(Opt1.VALUE);       // ["toto", "titi", "A", "B", "C"]
opt.get(Opt1.VAL);         // 123 when --val is absent (DefaultInteger)
```

The overloads — there is **no** `parse(type, String[], boolean)`:

| Call | Unknown `--option` |
| --- | --- |
| `parse(type, String[] args)` | throws `ParseError` |
| `parse(type, List<String> args, boolean ignoreUnknown)` | ignored when `true`; the list is mutated (below) |
| `parse(glob, String[] args)` / `parse(glob, List<String>, boolean)` | start from the values already in `glob` (a copy): the command line only overrides what it names |

Rules:

- A `BooleanField` is a flag: `--verbose` alone sets it to `true`; `toArgs` omits a `false` one.
- An **array field keeps consuming** the following bare arguments, and each token is also split on the
  `ArraySeparator` (`,` by default) — that is why `--value toto titi` and `--value A,B,C` both feed `VALUE`.
- A field annotated `Mandatory` that ends up unset raises a `ParseError`, as does an unknown parameter unless
  `ignoreUnknown` is true: `MODE = builder.declareStringField("mode", Mandatory.UNIQUE);` (the constant is
  `UNIQUE`, for `Mandatory` and `UnNamed` alike; there is no `INSTANCE`).
- The `List<String>` overload **mutates its argument**: on return it holds the unconsumed tokens, so one argv
  can be parsed against several unrelated types in turn (parse type A with `ignoreUnknown=true`, hand the same
  list to type B). The `String[]` overloads copy first.
- String → field conversion lives in core (`StringConverter`), so the supported option types are core's.

## Positional arguments

A field annotated `UnNamed` takes the bare arguments in declaration order; a trailing `StringArrayField`
takes the rest. Positional arguments may appear anywhere — before, between or after `--options`:

```java
FIRST = builder.declareStringField("firstArg", UnNamed.UNIQUE);
REST  = builder.declareStringArrayField("otherArgs", UnNamed.UNIQUE);

Glob opt = ParseCommandLine.parse(Arg.TYPE, new String[]{"A1", "A2", "A3"});
// firstArg = "A1", otherArgs = ["A2", "A3"]
```

## Sub-commands

A `GlobUnionField` makes a bare argument select one of its target types **by name**; the options that follow
are parsed into that sub-Glob (`git commit --amend` shaped command lines):

```java
CMD = builder.declareGlobUnionField("cmd", List.of(() -> Cmd1.TYPE, () -> Cmd2.TYPE));

Glob options = ParseCommandLine.parse(Options.TYPE,
        List.of("--name", "ZZZ", "cmd1", "--arg1", "v1"), true);
options.get(Options.CMD).getType();        // Cmd1.TYPE
options.get(Options.CMD).get(Cmd1.ARG1);   // "v1"
```

## The other direction

`ParseCommandLine.toArgs(glob)` renders a Glob back into a `String[]` — String, Integer, Double, Boolean and
StringArray fields; anything else throws. It is deliberately not a full inverse of `parse`.

## Environment variables

The same type also describes the environment. The variable name is `<PREFIX><FIELD NAME>`: the prefix is
used as given (upper-cased, **no separator added**, so put the `_` in it yourself; `null` means no prefix),
then the field name upper-cased, camelCase → `SNAKE_CASE`, `.` → `_`. The type name is not part of it:

```java
// APP_NAME="a name"  APP_VAL=42
Glob opt = ParseEnvironment.parseEnv("APP_", Opt1.TYPE);
opt.get(Opt1.NAME);        // "a name"
opt.get(Opt1.VAL);         // 42
```

`ParseEnvironment.parse(prefix, type, Map<String, String>)` does the same from a map instead of
`System.getenv()`, which is what tests want.

Defaults and `Mandatory` behave as on the command line; a missing mandatory variable raises
`EnvironmentVariableNotSetException`, a **checked** exception that both `parseEnv` and `parse` declare:
catch it or declare it.

The two sources compose: read the environment into a Glob, then give that Glob (not the type) to the
command-line parser, which keeps its values and overrides only the options present:

```java
Glob fromEnv = ParseEnvironment.parse("APP_", Opt1.TYPE, env);       // Map<String, String>; parseEnv(prefix, type) reads System.getenv()
Glob opt = ParseCommandLine.parse(fromEnv, args);                    // String[]: --val 7 overrides APP_VAL
```

There is no `parseEnv(prefix, type, map)`: with a map, the method is `parse`.

## Pitfalls

- `--point.field` works when the field has `FieldName.create("point.field")`.
- Parsing stops silently when an iteration consumes nothing; unknown tokens with `ignoreUnknown=true` are
  the way to chain several types, not an error.
- The `List<String>` overload mutates the list it is given: pass a mutable copy
  (`new ArrayList<>(List.of(...))`), not `List.of(...)` / `Arrays.asList(...)`.
