package org.globsframework.commandline.doc;

import org.globsframework.core.metamodel.GlobType;
import org.globsframework.core.metamodel.GlobTypeBuilder;
import org.globsframework.core.metamodel.GlobTypeBuilderFactory;
import org.globsframework.core.metamodel.annotations.DefaultInteger;
import org.globsframework.core.metamodel.fields.*;
import org.globsframework.core.model.Glob;
import org.globsframework.commandline.*;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Executes the snippets and claims of {@code doc/cookbook.md}. When one of them changes, change the
 * other.
 */
public class CookbookTest {

    public static class Opt1 {
        public static final GlobType TYPE;
        public static final StringField NAME;
        public static final StringArrayField VALUE;
        public static final IntegerField VAL;
        public static final BooleanField VERBOSE;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("opt1");
            NAME = builder.declareStringField("name");
            VALUE = builder.declareStringArrayField("value", ArraySeparator.create(','));
            VAL = builder.declareIntegerField("val", DefaultInteger.create(123));
            VERBOSE = builder.declareBooleanField("verbose");
            TYPE = builder.build();
        }
    }

    public static class Arg {
        public static final GlobType TYPE;
        public static final StringField FIRST_ARG;
        public static final StringArrayField OTHER_ARGS;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("arg");
            FIRST_ARG = builder.declareStringField("firstArg", UnNamed.UNIQUE);
            OTHER_ARGS = builder.declareStringArrayField("otherArgs", UnNamed.UNIQUE);
            TYPE = builder.build();
        }
    }

    public static class Cmd1 {
        public static final GlobType TYPE;
        public static final StringField ARG1;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("cmd1");
            ARG1 = builder.declareStringField("arg1");
            TYPE = builder.build();
        }
    }

    public static class Cmd2 {
        public static final GlobType TYPE;
        public static final StringField ARG2;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("cmd2");
            ARG2 = builder.declareStringField("arg2");
            TYPE = builder.build();
        }
    }

    public static class Options {
        public static final GlobType TYPE;
        public static final StringField NAME;
        public static final GlobUnionField CMD;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("options");
            NAME = builder.declareStringField("name");
            CMD = builder.declareGlobUnionField("cmd", List.of(() -> Cmd1.TYPE, () -> Cmd2.TYPE));
            TYPE = builder.build();
        }
    }

    public static class MandatoryOpt {
        public static final GlobType TYPE;
        public static final StringField REQUIRED;

        static {
            GlobTypeBuilder builder = GlobTypeBuilderFactory.create("mandatoryOpt");
            REQUIRED = builder.declareStringField("required", Mandatory.UNIQUE);
            TYPE = builder.build();
        }
    }

    @Test
    public void parseNamedOptions() {
        Glob opt = ParseCommandLine.parse(Opt1.TYPE,
                new ArrayList<>(Arrays.asList("--value", "toto", "titi", "--value", "A,B,C", "--name", "a name", "--verbose")), true);
        assertEquals("a name", opt.get(Opt1.NAME));
        assertArrayEquals(new String[]{"toto", "titi", "A", "B", "C"}, opt.get(Opt1.VALUE));
        assertEquals(123, opt.get(Opt1.VAL).intValue());   // DefaultInteger applied
        assertTrue(opt.get(Opt1.VERBOSE));                  // boolean flag, no value
    }

    @Test
    public void parseKeepsDefaultAndOverrides() {
        Glob opt = ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(List.of("--val", "42")), true);
        assertEquals(42, opt.get(Opt1.VAL).intValue());
        assertFalse(Boolean.TRUE.equals(opt.get(Opt1.VERBOSE)));
    }

    @Test
    public void unknownParameterThrowsUnlessIgnored() {
        try {
            ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(List.of("--nope", "x")), false);
            fail("expected ParseError");
        } catch (ParseError expected) {
        }
        Glob opt = ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(List.of("--nope", "x")), true);
        assertNull(opt.get(Opt1.NAME));
    }

    @Test
    public void mandatoryFieldMustBeSet() {
        try {
            ParseCommandLine.parse(MandatoryOpt.TYPE, new ArrayList<>(), true);
            fail("expected ParseError");
        } catch (ParseError expected) {
        }
        Glob opt = ParseCommandLine.parse(MandatoryOpt.TYPE, new ArrayList<>(List.of("--required", "yes")), true);
        assertEquals("yes", opt.get(MandatoryOpt.REQUIRED));
    }

    @Test
    public void positionalArguments() {
        Glob opt = ParseCommandLine.parse(Arg.TYPE, new String[]{"A1", "A2", "A3"});
        assertEquals("A1", opt.get(Arg.FIRST_ARG));
        assertArrayEquals(new String[]{"A2", "A3"}, opt.get(Arg.OTHER_ARGS));
    }

    @Test
    public void subCommandSelectsTheUnionType() {
        Glob options = ParseCommandLine.parse(Options.TYPE,
                new ArrayList<>(List.of("--name", "ZZZ", "cmd1", "--arg1", "v1")), true);
        assertEquals("ZZZ", options.get(Options.NAME));
        assertEquals(Cmd1.TYPE, options.get(Options.CMD).getType());
        assertEquals("v1", options.get(Options.CMD).get(Cmd1.ARG1));
    }

    @Test
    public void toArgsRendersBack() {
        Glob opt = Opt1.TYPE.instantiate().set(Opt1.NAME, "a name").set(Opt1.VAL, 7).set(Opt1.VERBOSE, true);
        String[] args = ParseCommandLine.toArgs(opt);
        Glob back = ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(Arrays.asList(args)), true);
        assertEquals("a name", back.get(Opt1.NAME));
        assertEquals(7, back.get(Opt1.VAL).intValue());
        assertTrue(back.get(Opt1.VERBOSE));
    }

    @Test
    public void stringArrayOverloads() {
        String[] args = {"--name", "n", "--val", "5"};
        Glob opt = ParseCommandLine.parse(Opt1.TYPE, new ArrayList<>(List.of(args)), true);
        assertEquals("n", opt.get(Opt1.NAME));
        assertEquals(5, ParseCommandLine.parse(Opt1.TYPE, args).get(Opt1.VAL).intValue());
        try {
            ParseCommandLine.parse(Opt1.TYPE, new String[]{"--nope", "x"});
            fail("the String[] overload does not ignore unknown options");
        } catch (ParseError expected) {
        }
        try {
            ParseCommandLine.parse(MandatoryOpt.TYPE, new String[]{});
            fail("a missing mandatory option throws");
        } catch (ParseError expected) {
        }
    }

    @Test
    public void environmentThenCommandLine() throws EnvironmentVariableNotSetException {
        Map<String, String> env = Map.of("APP_NAME", "from env", "APP_VAL", "42");
        Glob fromEnv = ParseEnvironment.parse("APP_", Opt1.TYPE, env);
        Glob opt = ParseCommandLine.parse(fromEnv, new String[]{"--val", "7"});
        assertEquals("from env", opt.get(Opt1.NAME));      // kept
        assertEquals(7, opt.get(Opt1.VAL).intValue());     // overridden
        assertEquals(42, fromEnv.get(Opt1.VAL).intValue()); // the env Glob is not modified
        Glob defaults = ParseCommandLine.parse(ParseEnvironment.parse("APP_", Opt1.TYPE, Map.of()), new String[]{});
        assertEquals(123, defaults.get(Opt1.VAL).intValue());
    }

    @Test
    public void envVariableIsPrefixPlusFieldName() throws EnvironmentVariableNotSetException {
        Map<String, String> env = new HashMap<>();
        env.put("APP_NAME", "a name");
        env.put("APP_VAL", "42");
        env.put("APP_OPT1_VERBOSE", "true");   // the type name is not part of the variable name
        Glob opt = ParseEnvironment.parse("APP_", Opt1.TYPE, env);
        assertEquals("a name", opt.get(Opt1.NAME));
        assertEquals(42, opt.get(Opt1.VAL).intValue());
        assertFalse(opt.isSet(Opt1.VERBOSE));
    }

    @Test
    public void parseEnvReadsPrefixedVariables() throws EnvironmentVariableNotSetException {
        // no COOKBOOK_... variable set: defaults apply
        Glob opt = ParseEnvironment.parseEnv("COOKBOOK_", Opt1.TYPE);
        assertEquals(123, opt.get(Opt1.VAL).intValue());
        // a mandatory variable that is not set raises
        try {
            ParseEnvironment.parseEnv("COOKBOOK_", MandatoryOpt.TYPE);
            fail("expected EnvironmentVariableNotSetException");
        } catch (EnvironmentVariableNotSetException expected) {
        }
    }
}
