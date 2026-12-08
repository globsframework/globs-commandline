package org.globsframework.commandline;

import org.globsframework.core.metamodel.GlobType;
import org.globsframework.core.metamodel.GlobTypeBuilder;
import org.globsframework.core.metamodel.GlobTypeBuilderFactory;
import org.globsframework.core.metamodel.fields.BooleanField;
import org.globsframework.core.metamodel.fields.StringArrayField;
import org.globsframework.core.metamodel.fields.StringField;
import org.globsframework.core.model.Glob;
import org.junit.Assert;
import org.junit.Test;

public class UnNamedTest {

    @Test
    public void name() {
        Glob option = ParseCommandLine.parse(Arg.TYPE, new String[]{"A1", "A2", "A3"});
        Assert.assertNotNull(option);
        Assert.assertEquals("A1", option.get(Arg.firstArg));
        Assert.assertArrayEquals(new String[]{"A2", "A3"}, option.get(Arg.otherArgs));
    }

    @Test
    public void unNamedAfterOption() {
        Glob option = ParseCommandLine.parse(Arg.TYPE, new String[]{"--name", "n1", "A1", "A2"});
        Assert.assertEquals("n1", option.get(Arg.name));
        Assert.assertEquals("A1", option.get(Arg.firstArg));
        Assert.assertArrayEquals(new String[]{"A2"}, option.get(Arg.otherArgs));
    }

    @Test
    public void unNamedAroundOption() {
        Glob option = ParseCommandLine.parse(Arg.TYPE, new String[]{"A1", "--name", "n1", "A2", "A3"});
        Assert.assertEquals("n1", option.get(Arg.name));
        Assert.assertEquals("A1", option.get(Arg.firstArg));
        Assert.assertArrayEquals(new String[]{"A2", "A3"}, option.get(Arg.otherArgs));
    }

    @Test
    public void unNamedArrayOnlyAroundOption() {
        Glob option = ParseCommandLine.parse(ArgWithArrayOnly.TYPE, new String[]{"A1", "--name", "n1", "A2", "A3"});
        Assert.assertEquals("n1", option.get(ArgWithArrayOnly.name));
        Assert.assertArrayEquals(new String[]{"A1", "A2", "A3"}, option.get(ArgWithArrayOnly.otherArgs));
    }

    @Test
    public void unNamedAfterBooleanOption() {
        Glob option = ParseCommandLine.parse(Arg.TYPE, new String[]{"--verbose", "A1"});
        Assert.assertTrue(option.get(Arg.verbose));
        Assert.assertEquals("A1", option.get(Arg.firstArg));
    }

    public static class Arg {
        public static GlobType TYPE;

        public static StringField name;

        public static BooleanField verbose;

        public static StringField firstArg;

        public static StringArrayField otherArgs;

        static {
            GlobTypeBuilder typeBuilder = GlobTypeBuilderFactory.create("Arg");
            name = typeBuilder.declareStringField("name");
            verbose = typeBuilder.declareBooleanField("verbose");
            firstArg = typeBuilder.declareStringField("firstArg", UnNamed.UNIQUE);
            otherArgs = typeBuilder.declareStringArrayField("otherArgs", UnNamed.UNIQUE);
            TYPE = typeBuilder.build();
        }
    }

    public static class ArgWithArrayOnly {
        public static GlobType TYPE;

        public static StringField name;

        public static StringArrayField otherArgs;

        static {
            GlobTypeBuilder typeBuilder = GlobTypeBuilderFactory.create("ArgWithArrayOnly");
            name = typeBuilder.declareStringField("name");
            otherArgs = typeBuilder.declareStringArrayField("otherArgs", UnNamed.UNIQUE);
            TYPE = typeBuilder.build();
        }
    }
}
